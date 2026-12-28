package com.cooptest.gametest;

import com.cooptest.GrabInputHandler;
import com.cooptest.GrabMechanic;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Native R/interaction/LMB shield entry; triggered native mob attack and world-ticked arrow, not AI/physical-input certification. */
public final class ShieldInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, observedTicks;
    private static boolean listening, sentReady, pulsed, leftDown;
    private static long releaseAt, lastAttackAt;
    private static Zombie attacker;
    private static Arrow arrow;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.shieldInputAudit"); }
    public static Boolean mouseOverride(int button) {
        if (!enabled()) return null;
        return button == InputConstants.MOUSE_BUTTON_LEFT ? leftDown : button == InputConstants.MOUSE_BUTTON_RIGHT ? false : null;
    }
    private record Damage(int phase, String target, boolean melee, boolean projectile, float amount, float beforeHealth,
                          boolean shieldMode, boolean worldProjectile) {}
    public static void damage(ServerPlayer player, DamageSource source, float amount) {
        if (!enabled() || !Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())) return;
        boolean worldProjectile = source.getDirectEntity() instanceof Arrow a && a.level().getEntity(a.getUUID()) == a;
        System.out.println("[Shield Input] Damage: " + JSON.toJson(new Damage(phase, player.getName().getString(),
            source.is(DamageTypes.MOB_ATTACK), source.is(DamageTypes.ARROW), amount, player.getHealth(),
            GrabMechanic.isInShieldMode(player.getUUID()), worldProjectile)));
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            if (p.phase == 9) {
                grabKey().setDown(false); leftDown = false;
                System.out.println("[Shield Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else { pending = p.phase; pendingTicks = observedTicks = 0; pulsed = false; }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Shield client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Shield Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(ShieldInputAudit::client);
        if (HOST) ServerLifecycleEvents.SERVER_STARTED.register(server -> ServerTickEvents.END_SERVER_TICK.register(ShieldInputAudit::server));
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Shield client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true; client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Shield Input] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) { grabKey().setDown(false); leftDown = false; releaseAt = 0; }
        if (pending == 0) return;
        pendingTicks++;
        var holder = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var rider = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (holder == null || rider == null) return;
        if (!pulsed) {
            if (HOST && (pending == 1 || pending == 8) && releaseAt == 0 && !wasGrabPressed()) {
                grabKey().setDown(true); pulse();
            }
            if (!HOST && pending == 2) { NormalFacingNetworkAudit.interact(client, holder); pulsed = true; }
            if (HOST && (pending == 3 || pending == 6) && releaseAt == 0) { leftDown = true; pulse(); }
        }
        UUID h = holder.getUUID(), r = rider.getUUID();
        boolean maps = GrabClientState.isHolding(h) && GrabClientState.isBeingHeld(r);
        boolean shield = maps && GrabInputHandler.clientShieldMode.getOrDefault(h, false) && rider.getVehicle() instanceof ArmorStand;
        boolean carried = maps && !GrabInputHandler.clientShieldMode.getOrDefault(h, false) && rider.getVehicle() == holder && holder.hasPassenger(rider);
        String hc = StrongSlapInputNetworkAudit.animation(client, h), rc = StrongSlapInputNetworkAudit.animation(client, r);
        boolean fp = FirstPersonAnimationTest.isActive(), frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        boolean idle = !maps && rider.getVehicle() == null && hc.isEmpty() && rc.isEmpty() && !fp;
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> holder.onGround() && rider.onGround() && Math.abs(holder.getY() - 81) < .1 && Math.abs(rider.getY() - 81) < .1 && idle;
            case 1 -> PoseNetworking.poseStates.get(h) == PoseState.GRAB_READY && (hc.equals("grab_ready") || hc.equals("grab_ready_idle"))
                && fp == HOST && releaseAt == 0;
            case 2, 6, 7 -> carried && hc.equals("grab_holding") && rc.isEmpty() && fp == HOST && releaseAt == 0;
            case 3, 4, 5 -> shield && hc.equals("hold_shield") && rc.equals("shield") && fp && releaseAt == 0;
            case 8 -> idle && holder.onGround() && rider.onGround() && releaseAt == 0;
            default -> throw new AssertionError(pending);
        };
        float expected = HOST ? pending >= 7 ? 16 : 20 : pending >= 5 ? 12 : pending >= 4 ? 16 : 20;
        matched &= client.player.getHealth() == expected && !frozen;
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        observedTicks = matched ? observedTicks + 1 : 0;
        if (matched && observedTicks >= 4 || pendingTicks > 300) {
            boolean inputChecked = matched && pending == 8;
            if (inputChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean moving = client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (!moving) throw new AssertionError("Shield recovery retained movement freeze");
            }
            String detail = "shield=" + shield + ", carried=" + carried + ", pal=[" + hc + ", " + rc + "], firstPerson=" + fp
                + ", frozen=" + frozen + ", health=" + client.player.getHealth() + ", expectedHealth=" + expected
                + ", observedTicks=" + observedTicks + ", groundedTicks=" + groundedTicks + ", inputChecked=" + inputChecked
                + ", states=[" + CoopAnimationHandler.getAnimState(h) + ", " + CoopAnimationHandler.getAnimState(r) + "]";
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Shield server timed out at " + phase);
        var h = server.getPlayerList().getPlayerByName("AuditHost"); var r = server.getPlayerList().getPlayerByName("AuditGuest");
        if (h == null || r == null || !ready.containsAll(List.of(h.getUUID(), r.getUUID()))) return;
        if (phase == 0) {
            server.setDifficulty(Difficulty.NORMAL, true);
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) h.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var p : List.of(h, r)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(p, false); p.removeAllEffects();
                p.getAbilities().flying = false; p.onUpdateAbilities(); p.getInventory().clearContent();
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) p.setItemSlot(slot, ItemStack.EMPTY);
                p.setHealth(20); p.setAbsorptionAmount(0); p.getFoodData().setFoodLevel(6); p.getFoodData().setSaturation(0); p.setDeltaMovement(0, 0, 0);
            }
            position(h, r); expect(server, -2);
        } else if (ack.size() == 2) {
            switch (phase) {
                case -2 -> { position(h, r); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> expect(server, 2);
                case 2 -> expect(server, 3);
                case 3 -> {
                    if (!GrabMechanic.isInShieldMode(h.getUUID()) || r.getVehicle() != GrabMechanic.shieldArmorStands.get(h.getUUID())) throw new AssertionError("No native shield mount");
                    attacker = new Zombie(h.level());
                    attacker.setNoAi(true); attacker.setPersistenceRequired(); attacker.setSilent(true);
                    attacker.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    attacker.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4);
                    attacker.setPos(h.getX(), h.getY(), h.getZ() + 1.5);
                    if (!h.level().addFreshEntity(attacker)) throw new AssertionError("Combat fixture was not world-managed");
                    melee(h); checkHealth(h, r, 20, 16); expect(server, 4);
                }
                case 4 -> {
                    if (System.currentTimeMillis() - lastAttackAt < 1300) return;
                    arrow = new Arrow(h.level(), h.getX() - 4, h.getY() + 1.1, h.getZ(), new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
                    arrow.setOwner(attacker); arrow.setBaseDamage(2); arrow.setDeltaMovement(2, 0, 0);
                    if (!h.level().addFreshEntity(arrow)) throw new AssertionError("Projectile fixture was not world-managed");
                    System.out.println("[Shield Input] Spawned native arrow: " + arrow.getUUID()); lastAttackAt = System.currentTimeMillis(); expect(server, 5);
                }
                case 5 -> { checkHealth(h, r, 20, 12); expect(server, 6); }
                case 6 -> {
                    if (System.currentTimeMillis() - lastAttackAt < 1300) return;
                    if (GrabMechanic.isInShieldMode(h.getUUID()) || r.getVehicle() != h) throw new AssertionError("Shield exit did not restore carrying");
                    melee(h); checkHealth(h, r, 16, 12); expect(server, 7);
                }
                case 7 -> expect(server, 8);
                case 8 -> {
                    checkHealth(h, r, 16, 12);
                    if (GrabMechanic.holding.containsKey(h.getUUID()) || GrabMechanic.heldBy.containsKey(r.getUUID())
                        || GrabMechanic.isInShieldMode(h.getUUID()) || GrabMechanic.shieldArmorStands.containsKey(h.getUUID()) || r.isPassenger()) throw new AssertionError("Shield/drop retained ownership");
                    attacker.discard(); if (arrow != null) arrow.discard();
                    System.out.println("[Shield Input] PASS: native R/interaction/LMB shield, native melee and moving-arrow redirection, unprotected exit control, paired PAL/first-person/input recovery; health=16/12");
                    expect(server, 9);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void melee(ServerPlayer holder) {
        System.out.println("[Shield Input] Native zombie attack at phase " + phase + ": " + attacker.doHurtTarget(holder.level(), holder));
        lastAttackAt = System.currentTimeMillis();
    }
    private static void checkHealth(ServerPlayer h, ServerPlayer r, float hh, float rh) {
        if (h.getHealth() != hh || r.getHealth() != rh) throw new AssertionError("Wrong shield health at " + phase + ": " + h.getHealth() + "/" + r.getHealth());
    }
    private static void position(ServerPlayer h, ServerPlayer r) { h.connection.teleport(.5, 81, .5, -90, 0); r.connection.teleport(1.9, 81, .5, 90, 0); }
    private static void pulse() { pulsed = true; releaseAt = System.currentTimeMillis() + 240; }
    private static KeyMapping grabKey() { return (KeyMapping)field("grabKey"); }
    private static boolean wasGrabPressed() { return (boolean)field("wasGrabKeyPressed"); }
    private static Object field(String name) {
        try { var f = GrabInputHandler.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void expect(MinecraftServer server, int next) { phase = next; ack.clear(); for (var p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next)); }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "shield_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "shield_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private ShieldInputAudit() {}
}
