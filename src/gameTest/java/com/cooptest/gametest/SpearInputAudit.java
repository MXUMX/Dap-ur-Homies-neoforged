package com.cooptest.gametest;

import com.cooptest.*;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.GrabClientState;
import com.cooptest.client.PlayerPoseSnapshot;
import com.cooptest.client.SpearStrikeClientHandler;
import com.cooptest.platform.*;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Real grab/throw/held-item input and world-managed target; prepared Creative actors, not physical input or balance certification. */
public final class SpearInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MISSILE = Boolean.getBoolean("coopmoves.spearMissileAudit");
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, observedTicks, groundedTicks, damageRequests, acksSent, holdsSent, steerSamples;
    private static boolean listening, sentReady, pulsed, rightDown, aiming;
    private static long releaseAt;
    private static Zombie target;
    private static String failure;
    private static boolean serverAckSeen, impactSpent;
    private static int impactChain = -1, capturedDamageRequests;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.spearInputAudit"); }
    public static void selected(net.minecraft.world.entity.LivingEntity victim) {
        if (!enabled() || target == null || victim == null) return;
        System.out.println("[Spear Input] Selected: " + JSON.toJson(Map.of("id", victim.getId(), "name", victim.getName().getString(),
            "position", victim.position(), "fixture", victim == target, "health", victim.getHealth(), "client", victim.level().isClientSide(),
            "uuid", victim.getUUID().toString(), "fixtureUuid", target.getUUID().toString())));
    }
    public static void targetSearch(ServerPlayer player, Object state, net.minecraft.world.entity.LivingEntity selected) {
        if (!enabled() || target == null || !player.getName().getString().equals("AuditGuest")) return;
        var center = player.getBoundingBox().getCenter(); var goal = target.getBoundingBox().getCenter();
        var motion = (net.minecraft.world.phys.Vec3)instance(state, "motion"); var previous = center.subtract(motion);
        var segment = center.subtract(previous); double length = segment.lengthSqr();
        double t = length < 1e-8 ? 0 : Math.max(0, Math.min(1, goal.subtract(previous).dot(segment) / length));
        var eyeTo = goal.subtract(player.getEyePosition());
        System.out.println("[Spear Input] Target search: " + JSON.toJson(Map.of("position", player.position(), "centerDistance", center.distanceTo(goal),
            "sweptDistance", previous.add(segment.scale(t)).distanceTo(goal), "eyeDistance", eyeTo.length(),
            "lookDot", eyeTo.normalize().dot(player.getLookAngle()), "locked", instance(state, "lockedId"),
            "selected", selected == null ? -1 : selected.getId(), "fixtureId", target.getId(), "ground", player.onGround())));
    }
    public static void beforeSpearTick(MinecraftServer server) {
        if (!enabled()) return;
        var player = server.getPlayerList().getPlayerByName("AuditGuest");
        if (player == null) return;
        Object state = ((Map<?, ?>)field(SpearStrikeHandler.class, "states")).get(player.getUUID());
        if (state != null && (long)instance(state, "clientSteerAckMs") > 0) serverAckSeen = true;
    }
    public static void afterStrike(ServerPlayer player, Object state) {
        if (!enabled() || !player.getName().getString().equals("AuditGuest") || damageRequests <= capturedDamageRequests) return;
        capturedDamageRequests = damageRequests;
        impactChain = (int)instance(state, "chain"); impactSpent = (boolean)instance(state, "missileSpent");
        if ((long)instance(state, "clientSteerAckMs") > 0) serverAckSeen = true;
        System.out.println("[Spear Input] Impact state: " + JSON.toJson(Map.of("chain", impactChain, "spent", impactSpent,
            "acknowledged", serverAckSeen, "ground", player.onGround(), "targetHealth", target.getHealth())));
    }
    public static void hurtBoundary(net.minecraft.world.entity.LivingEntity entity, net.minecraft.server.level.ServerLevel level,
                                    net.minecraft.world.damagesource.DamageSource source, float amount, Boolean result) {
        if (!enabled() || target == null || entity != target && (source.getEntity() == null || !source.getEntity().getName().getString().equals("AuditGuest"))) return;
        System.out.println("[Spear Input] Hurt boundary: " + JSON.toJson(Map.of("edge", result == null ? "before" : "after",
            "amount", amount, "health", entity.getHealth(), "invulnerable", entity.isInvulnerable(), "immune", entity.isInvulnerableTo(level, source),
            "removed", entity.isRemoved(), "result", result == null ? "pending" : result.toString(), "victim", entity.getName().getString() + "/" + entity.getId(), "fixtureId", target.getId())));
    }
    public static Boolean mouseOverride(int button) { return !enabled() ? null : button == InputConstants.MOUSE_BUTTON_RIGHT && rightDown; }
    public static void sent(CustomPacketPayload packet) {
        if (!enabled()) return;
        if (packet instanceof SpearStrikeHandler.SpearHoldPayload p) { holdsSent++; System.out.println("[Spear Input] Hold: " + p.holding()); }
        if (packet instanceof SpearStrikeHandler.SpearAckPayload p) { acksSent++; System.out.println("[Spear Input] Ack: " + p.steering()); }
    }
    public static void steered(Minecraft client) {
        if (!enabled() || client.player == null || !SpearStrikeClientHandler.isSteering()) return;
        steerSamples++;
        System.out.println("[Spear Input] Client steering: " + JSON.toJson(Map.of("sample", steerSamples, "motion", client.player.getDeltaMovement(), "y", client.player.getY())));
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC); PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            var c = context.client();
            if (p.phase == 8) { rightDown = false; grabKey().setDown(false); System.out.println("[Spear Input] COMPLETE on " + (HOST ? "host" : "guest")); c.stop(); }
            else {
                pending = p.phase; pendingTicks = observedTicks = 0; pulsed = false;
                if (HOST && pending == 4) rightDown = false;
                if (!HOST && pending == 5) { rightDown = true; aiming = true; }
                if (!HOST && pending == 6) { rightDown = false; aiming = false; c.player.setXRot(60); }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Spear client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) { ack.add(context.player().getUUID()); System.out.println("[Spear Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail); }
        });
        ClientTickEvents.END_CLIENT_TICK.register(SpearInputAudit::client);
        if (HOST) {
            ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
                if (target != null && entity.getUUID().equals(target.getUUID()) && source.getEntity() instanceof ServerPlayer player && player.getName().getString().equals("AuditGuest")) {
                    if (entity instanceof Zombie live) target = live;
                    if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
                        System.out.println("[Spear Input] Blast damage: " + JSON.toJson(Map.of("amount", amount, "beforeHealth", target.getHealth(), "phase", phase)));
                        return true;
                    }
                    Object state = ((Map<?, ?>)field(SpearStrikeHandler.class, "states")).get(player.getUUID());
                    var motion = (net.minecraft.world.phys.Vec3)instance(state, "motion"); var cfg = CoopMovesConfig.get();
                    float expected = MISSILE ? cfg.spearMissileDamage : (float)Math.min(cfg.spearMaxDamage, cfg.spearBaseDamage + motion.length() * cfg.spearSpeedDamage);
                    if (Math.abs(amount - expected) > .0001) {
                        failure = "Wrong native spear damage " + amount + "/" + expected;
                        return true;
                    }
                    damageRequests++;
                    System.out.println("[Spear Input] Damage: " + JSON.toJson(Map.of("amount", amount, "expected", expected, "beforeHealth", target.getHealth(), "phase", phase, "motion", motion)));
                }
                return true;
            });
            ServerLifecycleEvents.SERVER_STARTED.register(server -> ServerTickEvents.END_SERVER_TICK.register(SpearInputAudit::server));
        }
    }
    private static void client(Minecraft c) {
        c.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Spear client timed out");
        if (c.player == null || c.level == null) return;
        if (HOST && !listening && c.getSingleplayerServer() != null) {
            listening = true; c.getSingleplayerServer().execute(() -> {
                try { var s = c.getSingleplayerServer(); s.setUsesAuthentication(false); s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579)); System.out.println("[Spear Input] Listening on loopback"); }
                catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) { grabKey().setDown(false); releaseAt = 0; }
        if (aiming) aim(c);
        if (pending == 0) return;
        pendingTicks++;
        var h = c.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var r = c.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (h == null || r == null) return;
        if (!pulsed) {
            if (HOST && pending == 1 && !(boolean)field(GrabInputHandler.class, "wasGrabKeyPressed")) { grabKey().setDown(true); pulsed = true; releaseAt = System.currentTimeMillis() + 240; }
            if (!HOST && pending == 2) { NormalFacingNetworkAudit.interact(c, h); pulsed = true; }
            if (HOST && pending == 3) { rightDown = true; pulsed = true; }
        }
        boolean maps = GrabClientState.isHolding(h.getUUID()) || GrabClientState.isBeingHeld(r.getUUID());
        String hc = StrongSlapInputNetworkAudit.animation(c, h.getUUID()), rc = StrongSlapInputNetworkAudit.animation(c, r.getUUID());
        boolean fp = FirstPersonAnimationTest.isActive(), flying = SpearStrikeClientHandler.isFlying(r.getId());
        var snapshot = PlayerPoseSnapshot.capture(r);
        boolean matched = switch (pending) {
            case -2 -> c.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> h.onGround() && r.onGround() && Math.abs(h.getY() - 81) < .1 && Math.abs(r.getY() - 81) < .1 && !maps && !fp && r.getMainHandItem().is(Items.TRIDENT);
            case 1 -> PoseNetworking.poseStates.get(h.getUUID()) == PoseState.GRAB_READY && hc.startsWith("grab_ready") && fp == HOST && releaseAt == 0;
            case 2 -> maps && r.getVehicle() == h && hc.equals("grab_holding") && fp == HOST;
            case 3 -> maps && GrabInputHandler.getChargeProgressFor(h.getUUID()) >= (HOST ? 1 : .9);
            case 4 -> !maps && !r.isPassenger() && !r.onGround() && r.getY() > 83;
            case 5 -> flying && snapshot.spearFlying() && !maps && !r.onGround() && r.getMainHandItem().is(Items.TRIDENT) && (HOST || acksSent > 0 && steerSamples > 0);
            case 6 -> !flying && !snapshot.spearFlying() && !SpearStrikeClientHandler.isSteering() && !maps && !rightDown && !fp;
            case 7 -> !flying && !snapshot.spearFlying() && !maps && r.onGround() && hc.isEmpty() && rc.isEmpty() && !fp
                && PoseNetworking.poseStates.getOrDefault(r.getUUID(), PoseState.NONE) == PoseState.NONE;
            default -> throw new AssertionError(pending);
        };
        matched &= !c.player.getAbilities().flying;
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        observedTicks = matched ? observedTicks + 1 : 0;
        if (observedTicks >= 4 || pendingTicks > 400) {
            boolean inputChecked = matched && pending >= 6;
            if (inputChecked) { c.options.keyUp.setDown(true); c.player.input.tick(); boolean moving = c.player.input.keyPresses.forward(); c.options.keyUp.setDown(false); c.player.input.tick(); if (!moving) throw new AssertionError("Spear recovery froze movement"); }
            String detail = "flying=" + flying + ", snapshot=" + snapshot.spearFlying() + ", steering=" + SpearStrikeClientHandler.isSteering()
                + ", maps=" + maps + ", pal=[" + hc + ", " + rc + "], firstPerson=" + fp + ", observedTicks=" + observedTicks + ", groundedTicks=" + groundedTicks
                + ", ground=" + r.onGround() + ", position=" + r.position() + ", inputChecked=" + inputChecked + ", acks=" + acksSent + ", samples=" + steerSamples;
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer s) {
        if (failure != null) throw new AssertionError(failure);
        if (++ticks > 2400) throw new AssertionError("Spear server timed out at " + phase);
        var h = s.getPlayerList().getPlayerByName("AuditHost"); var r = s.getPlayerList().getPlayerByName("AuditGuest");
        if (h == null || r == null || !ready.containsAll(List.of(h.getUUID(), r.getUUID()))) return;
        if (target != null && h.level().getEntity(target.getUUID()) instanceof Zombie live && live != target) {
            System.out.println("[Spear Input] Target instance changed: uuid=" + target.getUUID() + ", old=" + target.getId() + ", live=" + live.getId()
                + ", oldRemoval=" + target.getRemovalReason());
            target = live;
        }
        if (phase == 0) {
            s.setDifficulty(Difficulty.NORMAL, true);
            for (int x = -16; x <= 160; x++) for (int z = -32; z <= 32; z++) h.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var p : List.of(h, r)) { PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = false; p.onUpdateAbilities(); p.getInventory().clearContent(); p.removeAllEffects(); p.setDeltaMovement(0, 0, 0); }
            r.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
            target = new Zombie(h.level()); target.setNoAi(true); target.setPersistenceRequired(); target.setSilent(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); target.setHealth(100);
            target.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            target.setCustomName(net.minecraft.network.chat.Component.literal("SpearAuditTarget")); target.setPos(36.5, 81, .5);
            if (!h.level().addFreshEntity(target)) throw new AssertionError("Spear NPC is not world-managed");
            System.out.println("[Spear Input] World targets: " + h.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, target.getBoundingBox().inflate(40)).stream()
                .map(e -> e.getId() + ":" + e.getName().getString() + ":" + e.position()).toList());
            try { s.getCommands().getDispatcher().execute("spearmissile " + (MISSILE ? "on" : "off"), s.createCommandSourceStack()); }
            catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException(e); }
            position(h, r); expect(s, -2);
        } else if (ack.size() == 2) {
            switch (phase) {
                case -2 -> { position(h, r); expect(s, -1); }
                case -1 -> expect(s, 1);
                case 1 -> expect(s, 2);
                case 2 -> expect(s, 3);
                case 3 -> expect(s, 4);
                case 4 -> { if (!GrabMechanic.isPlayerThrown(r.getUUID())) throw new AssertionError("No native spear throw"); expect(s, 5); }
                case 5 -> {
                    if (damageRequests == 0) {
                        if (ticks % 5 == 0) {
                            Object state = ((Map<?, ?>)field(SpearStrikeHandler.class, "states")).get(r.getUUID());
                            System.out.println("[Spear Input] Impact wait: " + JSON.toJson(Map.of("rider", r.position(), "target", target.position(),
                                "targetHealth", target.getHealth(), "ground", r.onGround(), "chain", state == null ? -1 : instance(state, "chain"),
                                "hits", state == null ? "retired" : instance(state, "hitThisThrow").toString(), "fixtureId", target.getId())));
                        }
                        if (r.onGround()) throw new AssertionError("No damage observation before landing; targetHealth=" + target.getHealth());
                        return;
                    }
                    if (damageRequests != 1 || target.getHealth() >= 100) throw new AssertionError("Wrong native spear impact count/health");
                    if (!serverAckSeen || impactChain != (MISSILE ? 0 : 1) || impactSpent != MISSILE)
                        throw new AssertionError("Native spear impact/acknowledgement state differs");
                    System.out.println("[Spear Input] Impact verified: " + JSON.toJson(Map.of("missile", MISSILE, "chain", impactChain,
                        "acknowledged", serverAckSeen, "spent", impactSpent, "targetHealth", target.getHealth())));
                    expect(s, 6);
                }
                case 6 -> expect(s, 7);
                case 7 -> {
                    if (GrabMechanic.isPlayerThrown(r.getUUID()) || GrabMechanic.holding.containsKey(h.getUUID()) || r.isPassenger() || !r.onGround()) throw new AssertionError("Spear landing retained ownership");
                    if (((Map<?, ?>)field(SpearStrikeHandler.class, "states")).containsKey(r.getUUID())) throw new AssertionError("Landing retained spear state");
                    for (var p : List.of(h, r)) {
                        var below = p.blockPosition().below();
                        if (!p.onGround() || p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty()) throw new AssertionError("Spear recovery is not on supported ground");
                    }
                    target.discard();
                    System.out.println("[Spear Input] PASS: mode=" + (MISSILE ? "missile" : "normal") + ", native grab/charge/throw, held trident, observer pose, acknowledged steering, impact/release/landing recovery; damageRequests=" + damageRequests);
                    expect(s, 8);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void position(ServerPlayer h, ServerPlayer r) { h.connection.teleport(.5, 81, .5, -90, 0); r.connection.teleport(1.9, 81, .5, 90, 0); }
    private static void aim(Minecraft c) {
        var victim = c.level.getEntitiesOfClass(Zombie.class, c.player.getBoundingBox().inflate(80), z -> z.getName().getString().equals("SpearAuditTarget")).stream().findFirst().orElse(null);
        if (victim == null) return;
        var direction = victim.getBoundingBox().getCenter().subtract(c.player.getEyePosition());
        c.player.setYRot((float)(Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90));
        c.player.setXRot((float)-Math.toDegrees(Math.atan2(direction.y, Math.hypot(direction.x, direction.z))));
    }
    private static KeyMapping grabKey() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static Object field(Class<?> type, String name) { try { var f = type.getDeclaredField(name); f.setAccessible(true); return f.get(null); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }
    private static Object instance(Object object, String name) { try { var f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }
    private static void expect(MinecraftServer s, int next) { phase = next; ack.clear(); for (var p : s.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next)); }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "spear_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "spear_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        public Type<Reply> type() { return TYPE; }
    }
    private SpearInputAudit() {}
}
