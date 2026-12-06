package com.cooptest.gametest;

import com.cooptest.GrabInputHandler;
import com.cooptest.GrabMechanic;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.GrabClientState;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Bound R/Shift, native partner interaction and real mouse polling; no action clocks or motion seeded. */
public final class GrabInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean PUSH_FOLLOWUP = Boolean.getBoolean("coopmoves.grabPushFollowup");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, trackingLosses;
    private static boolean listening, sentReady, pulsed, started, leftDown, rightDown, shiftDown, sawThrowClip;
    private static long releaseAt, phaseStarted;
    private static long pushArmingStarted;
    private static double maxFlightY, maxFlightX;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.grabInputAudit"); }
    public static void recordTrackingLoss() { if (enabled() && started) trackingLosses++; }
    public static Boolean rawKeyOverride(int key) {
        if (!enabled() || !PUSH_FOLLOWUP) return null;
        return key == com.cooptest.platform.KeyBindingHelper.getBoundKeyOf(Minecraft.getInstance().options.keyShift).getValue() ? shiftDown : null;
    }
    public static Boolean rawMouseOverride(int button) {
        if (!enabled()) return null;
        if (button == InputConstants.MOUSE_BUTTON_LEFT) return leftDown;
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) return rightDown;
        return null;
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == (PUSH_FOLLOWUP ? 21 : 14)) {
                grabKey().setDown(false); leftDown = rightDown = shiftDown = started = false;
                context.client().options.keyShift.setDown(false);
                System.out.println("[Grab Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; pulsed = false; phaseStarted = System.currentTimeMillis();
                if (pending == 1) started = true;
                if (pending == 12) rightDown = false;
                if (pending == 17) rightDown = false;
                if (pending == 19) { shiftDown = false; context.client().options.keyShift.setDown(false); }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Grab client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Grab Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(GrabInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(GrabInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 3600) throw new AssertionError("Grab input client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Grab Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) {
            grabKey().setDown(false); client.options.keyShift.setDown(false); leftDown = false; releaseAt = 0;
        }
        if (pending == 0) return;
        pendingTicks++;
        var holder = client.level.players().stream().filter(player -> player.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var rider = client.level.players().stream().filter(player -> player.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (holder == null || rider == null) return;
        if (!pulsed) {
            if (HOST && Set.of(1, 4, 6, 7, 15, 20).contains(pending) && releaseAt == 0
                    && !(boolean)field(GrabInputHandler.class, "wasGrabKeyPressed")) { grabKey().setDown(true); pulse(); }
            if (!HOST && Set.of(2, 5, 8).contains(pending)) {
                NormalFacingNetworkAudit.interact(client, holder); pulsed = true;
            }
            if (!HOST && pending == 3) { client.options.keyShift.setDown(true); pulse(); }
            if (HOST && (pending == 9 || pending == 10 && System.currentTimeMillis() - phaseStarted >= 1100)) {
                leftDown = true; pulse();
            }
            if (HOST && pending == 11) { rightDown = true; pulsed = true; }
            if (HOST && pending == 16) {
                shiftDown = rightDown = true; client.options.keyShift.setDown(true); pulsed = true;
            }
            if (!HOST && pending == 17) { NormalFacingNetworkAudit.interact(client, holder); pulsed = true; }
        }
        UUID h = holder.getUUID(), r = rider.getUUID();
        boolean maps = GrabClientState.isHolding(h) && GrabClientState.isBeingHeld(r);
        boolean detached = rider.getVehicle() == null && !holder.hasPassenger(rider)
            && !GrabClientState.isHolding(h) && !GrabClientState.isBeingHeld(r);
        boolean mounted = maps && rider.getVehicle() == holder && holder.hasPassenger(rider)
            && PoseNetworking.poseStates.get(h) == PoseState.GRAB_HOLDING && PoseNetworking.poseStates.get(r) == PoseState.GRABBED;
        String holderClip = StrongSlapInputNetworkAudit.animation(client, h), riderClip = StrongSlapInputNetworkAudit.animation(client, r);
        if (pending >= 12 && holderClip.equals("grab_throw")) sawThrowClip = true;
        float charge = GrabInputHandler.getChargeProgressFor(h);
        boolean firstPerson = FirstPersonAnimationTest.isActive();
        boolean idle = detached && PoseNetworking.poseStates.getOrDefault(h, PoseState.NONE) == PoseState.NONE
            && PoseNetworking.poseStates.getOrDefault(r, PoseState.NONE) == PoseState.NONE
            && holderClip.isEmpty() && riderClip.isEmpty() && !firstPerson;
        boolean matched = switch (pending) {
            case -4 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK)
                && client.level.getBlockState(new BlockPos(48, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> client.player.onGround() && holder.distanceTo(rider) < 3
                && Math.abs(holder.getY() - 81) < .1 && Math.abs(rider.getY() - 81) < .1 && holderClip.isEmpty() && riderClip.isEmpty();
            case 1, 4, 7 -> PoseNetworking.poseStates.get(h) == PoseState.GRAB_READY
                && (holderClip.equals("grab_ready") || holderClip.equals("grab_ready_idle")) && firstPerson == HOST;
            case 2, 5, 8 -> mounted && holderClip.equals("grab_holding") && firstPerson == HOST;
            case 3, 6 -> idle && releaseAt == 0 && rider.onGround();
            case 9 -> maps && GrabInputHandler.clientShieldMode.getOrDefault(h, false) && rider.getVehicle() instanceof ArmorStand;
            case 10 -> mounted && !GrabInputHandler.clientShieldMode.getOrDefault(h, false) && releaseAt == 0
                && riderClip.isEmpty() && firstPerson == HOST;
            case 11 -> mounted && charge >= (HOST ? 1 : .9F)
                && (holderClip.equals("grab_holding_charge") || holderClip.equals("grab_holding_charge_idle")) && firstPerson == HOST;
            case 12 -> detached && rider.getY() > 81.8 && rider.getX() > holder.getX() + 2
                && PoseNetworking.poseStates.get(r) == PoseState.GRABBED && sawThrowClip;
            case 13 -> idle && rider.onGround() && rider.getX() > 5 && charge <= 0 && releaseAt == 0 && !rightDown;
            case 14 -> client.player.onGround() && holder.distanceTo(rider) < 3
                && Math.abs(holder.getY() - 81) < .1 && Math.abs(rider.getY() - 81) < .1 && idle;
            case 15 -> PoseNetworking.poseStates.get(h) == PoseState.GRAB_READY
                && (holderClip.equals("grab_ready") || holderClip.equals("grab_ready_idle")) && firstPerson == HOST;
            case 16 -> PoseNetworking.poseStates.get(h) == PoseState.PUSH_IDLE && holderClip.equals("push_idle") && firstPerson == HOST;
            case 17 -> detached && rider.getY() > 82.5 && holderClip.equals("push")
                && com.cooptest.client.PushClientHandler.getPushAnimProgress(h) >= 0 && firstPerson == HOST;
            case 18 -> detached && rider.onGround() && holderClip.equals("push_idle") && firstPerson == HOST;
            case 19 -> detached && PoseNetworking.poseStates.get(h) == PoseState.GRAB_READY
                && holderClip.equals("grab_ready_idle") && firstPerson == HOST;
            case 20 -> idle && releaseAt == 0;
            default -> throw new AssertionError(pending);
        };
        if (pending == -1 || pending == 14) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched && pendingTicks >= 2 || pendingTicks > 300) {
            if (matched && trackingLosses != 0) throw new AssertionError("Native player tracking was lost at " + pending);
            if (matched && Set.of(3, 6, 13, 20).contains(pending)) {
                client.options.keyUp.setDown(true); client.player.input.tick();
                boolean moving = client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (!moving) throw new AssertionError("Grab recovery retained native movement freeze");
            }
            String detail = "mounted=" + mounted + ", detached=" + detached + ", maps=" + maps + ", charge=" + charge
                + ", holderClip=" + holderClip + ", riderClip=" + riderClip + ", firstPerson=" + firstPerson + ", sawThrowClip=" + sawThrowClip
                + ", poses=" + PoseNetworking.poseStates.get(h) + "/" + PoseNetworking.poseStates.get(r)
                + ", trackingLosses=" + trackingLosses + ", phaseElapsedMs=" + (System.currentTimeMillis() - phaseStarted)
                + ", riderGround=" + rider.onGround() + ", riderPos=" + rider.position();
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void pulse() { pulsed = true; releaseAt = System.currentTimeMillis() + 120; }
    private static void server(MinecraftServer server) {
        if (++ticks > 3600) throw new AssertionError("Grab input server timed out at " + phase);
        var holder = server.getPlayerList().getPlayerByName("AuditHost");
        var rider = server.getPlayerList().getPlayerByName("AuditGuest");
        if (holder == null || rider == null || !ready.containsAll(List.of(holder.getUUID(), rider.getUUID()))) return;
        if (phase >= 12) { maxFlightY = Math.max(maxFlightY, rider.getY()); maxFlightX = Math.max(maxFlightX, rider.getX()); }
        if (phase == 0) {
            for (int x = -8; x <= 96; x++) for (int z = -8; z <= 8; z++) {
                holder.level().setBlock(new BlockPos(x, 79, z), Blocks.BEDROCK.defaultBlockState(), 3);
                holder.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            }
            for (var player : List.of(holder, rider)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.CREATIVE); player.removeAllEffects();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(0, 0, 0);
                player.connection.teleport(player == holder ? .5 : 1.9, 81, .5, -90, 0);
            }
            expect(server, -4);
        } else if (acknowledged.size() == 2) {
            if (phase == -4) {
                for (var player : List.of(holder, rider)) player.connection.teleport(player == holder ? .5 : 1.9, 81, .5, -90, 0);
                expect(server, -1);
            } else if (phase == -1) expect(server, 1);
            else {
                UUID h = holder.getUUID(), r = rider.getUUID();
                if (Set.of(2, 5, 8, 10, 11).contains(phase)
                        && (!r.equals(GrabMechanic.holding.get(h)) || !h.equals(GrabMechanic.heldBy.get(r)) || rider.getVehicle() != holder))
                    throw new AssertionError("Natural input did not create native server mount at " + phase);
                if (Set.of(3, 6, 13).contains(phase) && (GrabMechanic.holding.containsKey(h) || GrabMechanic.heldBy.containsKey(r)
                        || rider.isPassenger() || !((Map<?, ?>)field(GrabMechanic.class, "pendingThrows")).isEmpty()
                        || !((Map<?, ?>)field(GrabMechanic.class, "thrownPlayers")).isEmpty())) throw new AssertionError("Server grab state survived recovery");
                if (phase == 9 && (!GrabMechanic.isInShieldMode(h) || !(rider.getVehicle() instanceof ArmorStand)))
                    throw new AssertionError("Actual left-click did not create shield mode");
                if (phase == 11 && PoseNetworking.chargeProgress.getOrDefault(h, -1F) < .9F) throw new AssertionError("Actual throw charge was not relayed");
                if (phase == 12 && !GrabMechanic.isPlayerThrown(r)) throw new AssertionError("Natural release did not create server flight tracking");
                if (phase == 13) {
                    if (!rider.onGround() || maxFlightY < 82 || maxFlightX <= 5) throw new AssertionError("Throw did not complete actual flight and landing");
                    System.out.println("[Grab Input] PASS: actual R/vanilla interaction, Shift escape, R drop, left-click shield/return, default-clock charged mouse throw and natural landing; peakY=" + maxFlightY + ", maxX=" + maxFlightX);
                    if (PUSH_FOLLOWUP) {
                        for (int x = -2; x <= 4; x++) for (int z = -2; z <= 2; z++) holder.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                        holder.connection.teleport(.5, 81, .5, -90, 0); rider.connection.teleport(1.9, 81, .5, 90, 0);
                        maxFlightY = 81; maxFlightX = 0;
                    }
                }
                if (PUSH_FOLLOWUP && phase == 15) {
                    if (com.cooptest.CoopMovesConfig.get().pushArmHoldMs != 1500) throw new AssertionError("Push control requires the default arming hold");
                    pushArmingStarted = System.currentTimeMillis();
                }
                if (PUSH_FOLLOWUP && phase == 16 && (!com.cooptest.highfive.ReadyPushHandler.isArmed(h)
                        || System.currentTimeMillis() - pushArmingStarted < 1500)) throw new AssertionError("Push armed without the actual default hold");
                if (PUSH_FOLLOWUP && phase == 17 && com.cooptest.PushInteractionHandler.pushImmunity.getOrDefault(r, 0L) < pushArmingStarted)
                    throw new AssertionError("Native interaction did not reach an actual server push launch");
                if (PUSH_FOLLOWUP && phase == 18 && (!rider.onGround() || maxFlightY < 85)) throw new AssertionError("Push did not complete actual flight and landing");
                if (PUSH_FOLLOWUP && phase == 19 && com.cooptest.highfive.ReadyPushHandler.isArmed(h)) throw new AssertionError("Shift release retained push readiness");
                if (PUSH_FOLLOWUP && phase == 20) {
                    if (PoseNetworking.poseStates.getOrDefault(h, PoseState.NONE) != PoseState.NONE) throw new AssertionError("Final R retained readiness");
                    System.out.println("[Grab Push] PASS: actual R/Shift/right-click default arming, native medium launch, paired PAL playback, natural landing, Shift disarm and R recovery; peakY=" + maxFlightY);
                }
                expect(server, phase + 1);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static KeyMapping grabKey() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "grab_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "grab_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private GrabInputAudit() {}
}
