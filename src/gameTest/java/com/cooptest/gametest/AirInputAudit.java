package com.cooptest.gametest;

import com.cooptest.GrabInputHandler;
import com.cooptest.GrabMechanic;
import com.cooptest.GrabNetworking;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.GrabClientState;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.ServerLifecycleEvents;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Native throw and bound airborne keys; non-flying Creative fixtures isolate controls from fall-damage balance. */
public final class AirInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean ELYTRA = "elytra".equals(System.getProperty("coopmoves.airInputMode", "steering"));
    private static final boolean START_JUMP = !Boolean.getBoolean("coopmoves.airEndTickJump");
    private static final boolean TRACE_RANGE = Boolean.getBoolean("coopmoves.airTrackingTrace");
    private static final int VIEW_DISTANCE = Integer.getInteger("coopmoves.airViewDistance", ELYTRA ? 16 : 4);
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, observedTicks, heldSamples, neutralSamples, boosts, boostRequests;
    private static int steeringTicks, sentDirections, appliedDirections;
    private static boolean listening, sentReady, pulsed, rightDown, beforeBoost;
    private static long releaseAt, boostAt, phaseAt;
    private static Vec3 before;
    private static float[] beforeInput;
    private static boolean lostPeer, started;
    private static double removalHorizontalDistance;
    public static void removedPeer(net.minecraft.world.entity.player.Player peer) {
        if (!enabled() || !started) return;
        var c = Minecraft.getInstance();
        if (c.player == null || !Set.of("AuditHost", "AuditGuest").contains(peer.getName().getString())) return;
        lostPeer = true;
        removalHorizontalDistance = Math.hypot(peer.getX() - c.player.getX(), peer.getZ() - c.player.getZ());
        System.out.println("[Air Input] Peer removed: " + JSON.toJson(Map.of("viewer", HOST ? "host" : "guest", "phase", pending,
            "peer", peer.getName().getString(), "peerPosition", peer.position(), "viewerPosition", c.player.position(), "distance", c.player.distanceTo(peer))));
    }
    private record GlideView(String viewer, int ticks, boolean localRawJump, boolean localAcceptedJump, boolean gliding,
                             boolean glider, boolean passenger, boolean grounded, boolean creativeFlight, PoseState pose, double y) {}

    public static void vanillaCommand(ServerPlayer player, String edge) {
        if (!enabled() || !ELYTRA || !player.level().getServer().isSameThread() || !player.getName().getString().equals("AuditGuest")) return;
        System.out.println("[Air Input] Vanilla glide command: " + JSON.toJson(Map.of("edge", edge, "phase", phase, "boosts", boosts,
            "flying", player.isFallFlying(), "ground", player.onGround(), "passenger", player.isPassenger(),
            "glider", player.getItemBySlot(EquipmentSlot.CHEST).has(net.minecraft.core.component.DataComponents.GLIDER),
            "creativeFlight", player.getAbilities().flying)));
    }

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.airInputAudit"); }
    public static Boolean mouseOverride(int button) { return !enabled() ? null : button == InputConstants.MOUSE_BUTTON_RIGHT && rightDown; }
    public static void sent(CustomPacketPayload payload) {
        if (!enabled()) return;
        if (payload instanceof GrabNetworking.AirMovementPayload p) {
            sentDirections |= directionBit(p.forward(), p.strafe());
            System.out.println("[Air Input] Sent steering: " + p.forward() + "," + p.strafe());
        }
        if (payload instanceof GrabNetworking.ElytraBoostRequestPayload) System.out.println("[Air Input] Sent boost");
    }
    public static void boostRequest(UUID id) {
        if (!enabled()) return;
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null && server.getPlayerList().getPlayer(id) != null && server.getPlayerList().getPlayer(id).getName().getString().equals("AuditGuest")) {
            boostRequests++; System.out.println("[Air Input] Server boost request: " + boostRequests);
        }
    }
    @SuppressWarnings("unchecked")
    public static void beforeTick(MinecraftServer server) {
        before = null;
        if (!enabled() || phase < 5 || phase > 6) return;
        var r = server.getPlayerList().getPlayerByName("AuditGuest");
        if (r == null || !GrabMechanic.isPlayerThrown(r.getUUID()) || r.getY() < 83) return;
        before = r.getDeltaMovement();
        float[] input = ((Map<UUID, float[]>)field(GrabMechanic.class, "airMovementInput")).get(r.getUUID());
        beforeInput = input == null ? new float[]{0, 0} : input.clone();
        beforeBoost = ((Map<?, ?>)field(GrabMechanic.class, "elytraBoostRequests")).containsKey(r.getUUID());
    }
    public static void afterTick(MinecraftServer server) {
        if (!enabled() || before == null) return;
        var r = server.getPlayerList().getPlayerByName("AuditGuest");
        if (r == null) return;
        Vec3 delta = r.getDeltaMovement().subtract(before);
        if (ELYTRA && beforeBoost && !GrabMechanic.isPlayerThrown(r.getUUID()) && r.isFallFlying()) {
            Vec3 expected = r.getViewVector(1).scale(1.5).add(0, .5, 0);
            if (delta.distanceTo(expected) > .000001) throw new AssertionError("Native elytra impulse differs: " + delta + " expected=" + expected);
            boosts++; boostAt = System.currentTimeMillis();
            System.out.println("[Air Input] Boost: " + JSON.toJson(Map.of("phase", phase, "delta", delta, "expected", expected, "flying", r.isFallFlying(), "thrown", false)));
        } else if (!ELYTRA && GrabMechanic.isPlayerThrown(r.getUUID())) {
            double yaw = Math.toRadians(r.getYRot()), f = beforeInput[0], s = beforeInput[1];
            Vec3 expected = new Vec3((-s * Math.cos(yaw) - f * Math.sin(yaw)) * .025, 0, (-s * Math.sin(yaw) + f * Math.cos(yaw)) * .025);
            if (delta.distanceTo(expected) > .000001) throw new AssertionError("Native steering impulse differs: " + delta + " expected=" + expected);
            if (phase == 5 && directionBit(f, s) != 0) { heldSamples++; appliedDirections |= directionBit(f, s); }
            if (phase == 6 && f == 0 && s == 0) neutralSamples++;
            System.out.println("[Air Input] Motion: " + JSON.toJson(Map.of("phase", phase, "forward", f, "strafe", s, "delta", delta, "expected", expected, "y", r.getY())));
        }
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC); PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            var c = context.client();
            if (p.phase == 8) { clear(c); System.out.println("[Air Input] COMPLETE on " + (HOST ? "host" : "guest")); c.stop(); }
            else {
                pending = p.phase; pendingTicks = observedTicks = 0; pulsed = false;
                if (pending < 0) { started = false; lostPeer = false; }
                if (pending == 1) started = true;
                if (HOST && pending == 4) rightDown = false;
                if (!HOST && pending == 4) c.player.setYRot(-90);
                if (!HOST && pending == 6) steeringKeysUp(c);
                if (!HOST && ELYTRA && pending == 7) {
                    c.player.setYRot(90); c.player.setXRot(60);
                    System.out.println("[Air Input] Landing aim: yaw=90, pitch=60");
                }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Air client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) { ack.add(context.player().getUUID()); System.out.println("[Air Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail); }
        });
        ClientTickEvents.END_CLIENT_TICK.register(AirInputAudit::client);
        ClientTickEvents.START_CLIENT_TICK.register(c -> { if (START_JUMP) jumpInput(c); steeringInput(c); });
        if (HOST) ServerLifecycleEvents.SERVER_STARTED.register(server -> ServerTickEvents.END_SERVER_TICK.register(AirInputAudit::server));
    }
    private static void client(Minecraft c) {
        c.options.pauseOnLostFocus = false;
        if (++clientTicks > 3000) throw new AssertionError("Air client timed out");
        if (c.player == null || c.level == null) return;
        if (HOST && !listening && c.getSingleplayerServer() != null) {
            listening = true; c.getSingleplayerServer().execute(() -> {
                try { var s = c.getSingleplayerServer(); s.setUsesAuthentication(false); s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579)); System.out.println("[Air Input] Listening on loopback"); }
                catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) { grabKey().setDown(false); c.options.keyJump.setDown(false); releaseAt = 0; }
        if (pending == 0) return;
        pendingTicks++;
        if (ELYTRA && pending == 7) { localRecovery(c); return; }
        var h = c.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var r = c.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (h == null || r == null) {
            if (started && lostPeer) throw new AssertionError("Air native peer missing after removal; phase=" + pending);
            return;
        }
        if (!pulsed) {
            if (HOST && pending == 1 && !(boolean)field(GrabInputHandler.class, "wasGrabKeyPressed")) { grabKey().setDown(true); pulse(); }
            if (!HOST && pending == 2) { NormalFacingNetworkAudit.interact(c, h); pulsed = true; }
            if (HOST && pending == 3) { rightDown = true; pulsed = true; }
            if (!START_JUMP) jumpInput(c);
        }
        if (ELYTRA && pending == 5 && pendingTicks <= 12) System.out.println("[Air Input] Glide view: " + JSON.toJson(new GlideView(
            HOST ? "host" : "guest", pendingTicks, c.options.keyJump.isDown(), c.player.input.keyPresses.jump(), r.isFallFlying(),
            r.getItemBySlot(EquipmentSlot.CHEST).has(net.minecraft.core.component.DataComponents.GLIDER), r.isPassenger(), r.onGround(),
            c.player.getAbilities().flying, PoseNetworking.poseStates.getOrDefault(r.getUUID(), PoseState.NONE), r.getY())));
        boolean maps = GrabClientState.isHolding(h.getUUID()) || GrabClientState.isBeingHeld(r.getUUID());
        String hc = StrongSlapInputNetworkAudit.animation(c, h.getUUID()), rc = StrongSlapInputNetworkAudit.animation(c, r.getUUID());
        boolean fp = FirstPersonAnimationTest.isActive();
        boolean matched = switch (pending) {
            case -2 -> c.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> h.onGround() && r.onGround() && Math.abs(h.getY() - 81) < .1 && Math.abs(r.getY() - 81) < .1 && !maps && !fp;
            case 1 -> PoseNetworking.poseStates.get(h.getUUID()) == PoseState.GRAB_READY && (hc.equals("grab_ready") || hc.equals("grab_ready_idle")) && fp == HOST && releaseAt == 0;
            case 2 -> maps && r.getVehicle() == h && hc.equals("grab_holding") && fp == HOST;
            case 3 -> maps && GrabInputHandler.getChargeProgressFor(h.getUUID()) >= (HOST ? 1 : .9);
            case 4 -> !maps && !r.isPassenger() && !r.onGround() && r.getY() > 83 && PoseNetworking.poseStates.get(r.getUUID()) == PoseState.GRABBED;
            case 5, 6 -> ELYTRA ? !maps && r.isFallFlying() && PoseNetworking.poseStates.getOrDefault(r.getUUID(), PoseState.NONE) == PoseState.NONE && releaseAt == 0
                : !maps && !r.onGround() && PoseNetworking.poseStates.get(r.getUUID()) == PoseState.GRABBED
                    && (HOST || (pending == 5 ? sentDirections == 15 && steeringTicks >= 8
                        : !c.options.keyUp.isDown() && !c.options.keyDown.isDown() && !c.options.keyLeft.isDown() && !c.options.keyRight.isDown()));
            case 7 -> !maps && r.onGround() && !r.isFallFlying() && Math.abs(r.getY() - 81) < .1 && hc.isEmpty() && rc.isEmpty()
                && PoseNetworking.poseStates.getOrDefault(r.getUUID(), PoseState.NONE) == PoseState.NONE && !fp;
            default -> throw new AssertionError(pending);
        };
        matched &= !c.player.getAbilities().flying;
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        observedTicks = matched ? observedTicks + 1 : 0;
        if (matched && observedTicks >= 4 || pendingTicks > 400) {
            boolean inputChecked = matched && pending == 7;
            if (inputChecked) { c.options.keyUp.setDown(true); c.player.input.tick(); boolean moving = c.player.input.keyPresses.forward(); c.options.keyUp.setDown(false); c.player.input.tick(); if (!moving) throw new AssertionError("Air recovery froze movement"); }
            String detail = "elytra=" + ELYTRA + ", maps=" + maps + ", pal=[" + hc + ", " + rc + "], firstPerson=" + fp + ", observedTicks=" + observedTicks
                + ", groundedTicks=" + groundedTicks + ", left=" + c.options.keyLeft.isDown() + ", flight=" + r.isFallFlying() + ", ground=" + r.onGround()
                + ", position=" + r.position() + ", inputChecked=" + inputChecked + ", sentDirections=" + sentDirections;
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0; if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer s) {
        if (++ticks > 3000) throw new AssertionError("Air server timed out at " + phase);
        var h = s.getPlayerList().getPlayerByName("AuditHost"); var r = s.getPlayerList().getPlayerByName("AuditGuest");
        if (h == null || r == null || !ready.containsAll(List.of(h.getUUID(), r.getUUID()))) return;
        if (TRACE_RANGE && ELYTRA && boosts > 0 && phase >= 5 && phase <= 6)
            System.out.println("[Air Input] Server range: " + JSON.toJson(Map.of("phase", phase, "distance", h.distanceTo(r),
                "viewDistance", s.getPlayerList().getViewDistance(), "host", h.position(), "rider", r.position(), "gliding", r.isFallFlying())));
        if (phase == 0) {
            for (int x = -16; x <= 256; x++) for (int z = -64; z <= 64; z++) h.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var p : List.of(h, r)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = false; p.onUpdateAbilities(); p.getInventory().clearContent(); p.removeAllEffects();
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) p.setItemSlot(slot, ItemStack.EMPTY);
                p.setDeltaMovement(0, 0, 0);
            }
            if (ELYTRA) r.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            position(h, r); expect(s, -2);
        } else if (ack.size() == 2) {
            switch (phase) {
                case -2 -> { position(h, r); expect(s, -1); }
                case -1 -> expect(s, 1);
                case 1 -> expect(s, 2);
                case 2 -> expect(s, 3);
                case 3 -> expect(s, 4);
                case 4 -> { if (!GrabMechanic.isPlayerThrown(r.getUUID())) throw new AssertionError("No native throw flight"); expect(s, 5); }
                case 5 -> {
                    if (ELYTRA) { if (boosts != 1 || boostRequests != 1 || GrabMechanic.isPlayerThrown(r.getUUID())) throw new AssertionError("Elytra boost did not retire throw ownership"); if (System.currentTimeMillis() - boostAt < 1300) return; }
                    else if (appliedDirections != 15 || heldSamples < 4) return;
                    expect(s, 6);
                }
                case 6 -> {
                    if (ELYTRA) { if (boosts != 1 || boostRequests != 1) throw new AssertionError("Repeated Space retriggered boost"); }
                    else {
                        if (!GrabMechanic.isPlayerThrown(r.getUUID())) throw new AssertionError("Throw ended before neutral-input check");
                        if (neutralSamples < 4 && System.currentTimeMillis() - phaseAt < 900) return;
                        float[] input = (float[])((Map<?, ?>)field(GrabMechanic.class, "airMovementInput")).get(r.getUUID());
                        if (input != null && (input[0] != 0 || input[1] != 0) || neutralSamples < 4) throw new AssertionError("Released steering retained server input: " + java.util.Arrays.toString(input) + ", neutralSamples=" + neutralSamples);
                    }
                    expect(s, 7);
                }
                case 7 -> {
                    if (GrabMechanic.isPlayerThrown(r.getUUID()) || ((Map<?, ?>)field(GrabMechanic.class, "airMovementInput")).containsKey(r.getUUID())
                        || ((Map<?, ?>)field(GrabMechanic.class, "elytraBoostRequests")).containsKey(r.getUUID())) throw new AssertionError("Landing retained air ownership");
                    for (var p : List.of(h, r)) {
                        var below = p.blockPosition().below();
                        if (!p.onGround() || p.isFallFlying() || p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty())
                            throw new AssertionError("Air recovery is not on supported ground: " + p.getName().getString());
                    }
                    System.out.println("[Air Input] PASS: mode=" + (ELYTRA ? "elytra" : "steering") + ", native R/interaction/default mouse charge/throw, bound airborne keys, motion and landing/input recovery; heldSamples=" + heldSamples + ", neutralSamples=" + neutralSamples + ", boosts=" + boosts + ", requests=" + boostRequests + ", appliedDirections=" + appliedDirections); expect(s, 8);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void clear(Minecraft c) { grabKey().setDown(false); steeringKeysUp(c); c.options.keyJump.setDown(false); rightDown = started = false; }
    private static int directionBit(double forward, double strafe) {
        return forward == 0 && strafe == 1 ? 1 : forward == 1 && strafe == 0 ? 2 : forward == -1 && strafe == 0 ? 4 : forward == 0 && strafe == -1 ? 8 : 0;
    }
    private static void steeringKeysUp(Minecraft c) {
        c.options.keyUp.setDown(false); c.options.keyDown.setDown(false); c.options.keyLeft.setDown(false); c.options.keyRight.setDown(false);
    }
    private static void steeringInput(Minecraft c) {
        if (HOST || ELYTRA || c.player == null || pending != 5) return;
        steeringKeysUp(c);
        switch (Math.min(steeringTicks++ / 2, 3)) {
            case 0 -> c.options.keyLeft.setDown(true);
            case 1 -> c.options.keyUp.setDown(true);
            case 2 -> c.options.keyDown.setDown(true);
            case 3 -> c.options.keyRight.setDown(true);
        }
    }
    private static void localRecovery(Minecraft c) {
        var own = c.player; var id = own.getUUID();
        boolean peerTracked = c.level.players().stream().anyMatch(p -> !p.getUUID().equals(id) && Set.of("AuditHost", "AuditGuest").contains(p.getName().getString()));
        if (!peerTracked && (!lostPeer || removalHorizontalDistance < (VIEW_DISTANCE - 2) * 16))
            throw new AssertionError("Peer disappeared without a native distant-removal observation");
        var below = own.blockPosition().below();
        boolean supported = !c.level.getBlockState(below).getCollisionShape(c.level, below).isEmpty();
        String clip = StrongSlapInputNetworkAudit.animation(c, id);
        boolean fp = FirstPersonAnimationTest.isActive();
        boolean matched = own.onGround() && supported && !own.isFallFlying() && !own.getAbilities().flying && !own.isPassenger()
            && !GrabClientState.isHolding(id) && !GrabClientState.isBeingHeld(id)
            && PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE) == PoseState.NONE && clip.isEmpty() && !fp;
        observedTicks = matched ? observedTicks + 1 : 0;
        if (observedTicks >= 4 || pendingTicks > 400) {
            if (matched) { c.options.keyUp.setDown(true); own.input.tick(); boolean moving = own.input.keyPresses.forward(); c.options.keyUp.setDown(false); own.input.tick(); if (!moving) throw new AssertionError("Elytra recovery froze movement"); }
            String detail = "elytra=true, scope=local-recovery, peerTracked=" + peerTracked + ", removalHorizontal=" + removalHorizontalDistance
                + ", ownPal=" + clip + ", firstPerson=" + fp + ", flight=" + own.isFallFlying() + ", ground=" + own.onGround()
                + ", supported=" + supported + ", observedTicks=" + observedTicks + ", position=" + own.position() + ", inputChecked=" + matched;
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void jumpInput(Minecraft c) {
        if (!HOST && ELYTRA && c.player != null && !pulsed && (pending == 5 || pending == 6)) {
            c.options.keyJump.setDown(true); pulse();
            System.out.println("[Air Input] Space down at phase " + pending + "; startTick=" + START_JUMP);
        }
    }
    private static void position(ServerPlayer h, ServerPlayer r) { h.connection.teleport(.5, 81, .5, -90, -35); r.connection.teleport(1.9, 81, .5, 90, 0); }
    private static void pulse() { pulsed = true; releaseAt = System.currentTimeMillis() + 240; }
    private static KeyMapping grabKey() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static Object field(Class<?> owner, String name) { try { var f = owner.getDeclaredField(name); f.setAccessible(true); return f.get(null); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }
    private static void expect(MinecraftServer s, int next) { phase = next; phaseAt = System.currentTimeMillis(); ack.clear(); for (var p : s.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next)); }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "air_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "air_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private AirInputAudit() {}
}
