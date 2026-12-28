package com.cooptest.gametest;

import com.cooptest.PlayerCleanupHandler;
import com.cooptest.SitHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.ServerLivingEntityEvents;
import com.cooptest.platform.ServerLifecycleEvents;
import com.google.gson.Gson;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Native /sit command packets and the registered F poll; pickup/lift/reset clocks are untouched. */
public final class SitInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MISS = Boolean.getBoolean("coopmoves.sitOutOfRange");
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, observedTicks, sitCalls, pickupCalls, standCalls;
    private static boolean listening, sentReady, rawF;
    private static long pickupAt, clientPickupAt, requestedAt;
    private record Event(String kind, String player, double y, long now, boolean sitting) {}
    private record Damage(String player, String source, boolean fall, boolean inWall, float amount, double y, double fallDistance,
                          float beforeHealth, boolean sitting, boolean inPickup, long elapsedPickupMs) {}

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.sitInputAudit"); }
    public static Boolean rawKeyOverride(int code) {
        return enabled() && code == com.mojang.blaze3d.platform.InputConstants.KEY_F ? rawF : null;
    }
    public static void sent(CustomPacketPayload payload) {
        if (enabled() && payload instanceof SitHandler.SitFHoldPayload p)
            System.out.println("[Sit Input] F packet: holding=" + p.holding());
    }
    public static void event(String kind, ServerPlayer player) {
        if (!enabled()) return;
        switch (kind) {
            case "sit" -> sitCalls++;
            case "pickup" -> { pickupCalls++; pickupAt = System.currentTimeMillis(); }
            case "stand" -> standCalls++;
            default -> throw new AssertionError(kind);
        }
        System.out.println("[Sit Input] Server event: " + JSON.toJson(new Event(kind, player.getName().getString(), player.getY(),
            System.currentTimeMillis(), SitHandler.isSitting(player.getUUID()))));
    }
    private static Object field(String name) {
        try { var f = SitHandler.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            var client = context.client(); client.getFramerateLimitTracker().onInputReceived();
            if (p.phase == 8) {
                rawF = false; System.out.println("[Sit Input] COMPLETE on " + (HOST ? "host" : "guest")); client.stop();
            } else {
                pending = p.phase; pendingTicks = 0; observedTicks = 0; requestedAt = System.currentTimeMillis();
                if (!HOST && pending == 2) rawF = true;
                if (!HOST && pending == 3) rawF = false;
                if (HOST && (pending == 1 || pending == 5 && !MISS || pending == 6)) {
                    client.getConnection().sendCommand("sit"); System.out.println("[Sit Input] Sent native /sit at phase " + pending);
                }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Sit client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Sit Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(SitInputAudit::client);
        if (HOST) {
            // Mod construction order varies; sample only after native sitting maintenance.
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                var listeners = ServerTickEvents.END_SERVER_TICK.listeners();
                int maintenance = -1;
                for (int i = 0; i < listeners.size(); i++)
                    if (listeners.get(i).getClass().getName().startsWith(SitHandler.class.getName() + "$$Lambda")) maintenance = i;
                if (maintenance < 0) throw new AssertionError("Native sitting maintenance is not registered");
                System.out.println("[Sit Input] Observer order: maintenance=" + maintenance + ", audit=" + listeners.size());
                ServerTickEvents.END_SERVER_TICK.register(SitInputAudit::server);
            });
            ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
                if (entity instanceof ServerPlayer p && Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())) {
                    boolean inPickup = ((Set<?>)field("activePickup")).stream().anyMatch(key -> key.toString().contains(p.getUUID().toString()));
                    System.out.println("[Sit Input] Damage: " + JSON.toJson(new Damage(p.getName().getString(), source.toString(), source.is(DamageTypes.FALL),
                        source.is(DamageTypes.IN_WALL), amount, p.getY(), p.fallDistance, p.getHealth(), SitHandler.isSitting(p.getUUID()), inPickup,
                        pickupAt == 0 ? -1 : System.currentTimeMillis() - pickupAt)));
                }
                return true;
            });
        }
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Sit client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true; client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Sit Input] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var sitter = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var helper = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (sitter == null || helper == null) return;
        String sitterClip = StrongSlapInputNetworkAudit.animation(client, sitter.getUUID()), helperClip = StrongSlapInputNetworkAudit.animation(client, helper.getUUID());
        var sitterState = CoopAnimationHandler.getAnimState(sitter.getUUID()); var helperState = CoopAnimationHandler.getAnimState(helper.getUUID());
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen(), firstPerson = FirstPersonAnimationTest.isActive();
        boolean sitting = sitterState == CoopAnimationHandler.AnimState.SITTING && sitterClip.equals("sitting");
        boolean helperIdle = helperState == CoopAnimationHandler.AnimState.NONE && helperClip.isEmpty();
        boolean bothIdle = sitterState == CoopAnimationHandler.AnimState.NONE && sitterClip.isEmpty() && helperIdle;
        boolean pickup = sitterState == CoopAnimationHandler.AnimState.STAND_UP && helperState == CoopAnimationHandler.AnimState.REACH_PICKUP
            && sitterClip.equals("stand_up") && helperClip.equals("reach_pickup");
        if (pickup && clientPickupAt == 0) clientPickupAt = System.currentTimeMillis();
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> sitter.onGround() && helper.onGround() && Math.abs(sitter.getY() - 81) < .1 && Math.abs(helper.getY() - 81) < .1
                && bothIdle && !frozen && !firstPerson;
            case 1, 5 -> sitting && helperIdle && frozen == HOST && firstPerson == HOST;
            case 2 -> sitting && helperState == CoopAnimationHandler.AnimState.REACH_DOWN && helperClip.equals("reach_down")
                && frozen == HOST && firstPerson;
            case 3 -> MISS ? sitting && helperIdle && frozen == HOST && firstPerson == HOST : pickup && frozen && (!HOST ? firstPerson : true);
            case 4 -> MISS ? sitting && helperIdle && frozen == HOST && firstPerson == HOST && System.currentTimeMillis() - requestedAt >= 1000
                : bothIdle && !frozen && !firstPerson && clientPickupAt != 0 && System.currentTimeMillis() - clientPickupAt >= 7500
                    && sitter.onGround() && helper.onGround() && Math.abs(sitter.getY() - 81) < .1 && Math.abs(helper.getY() - 81) < .1;
            case 6, 7 -> bothIdle && !frozen && !firstPerson && sitter.onGround() && helper.onGround()
                && Math.abs(sitter.getY() - 81) < .1 && Math.abs(helper.getY() - 81) < .1 && (pending != 7 || System.currentTimeMillis() - requestedAt >= 1000);
            default -> throw new AssertionError(pending);
        };
        matched &= sitter.getHealth() == 20 && helper.getHealth() == 20;
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        observedTicks = matched ? observedTicks + 1 : 0;
        if (matched && observedTicks >= 4 || pendingTicks > 300) {
            boolean checked = matched && pending != -2;
            boolean blocked = false;
            if (checked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (blocked != frozen) throw new AssertionError("Sit movement input disagrees with its freeze at " + pending);
            }
            String detail = "outOfRange=" + MISS + ", pal=[" + sitterClip + ", " + helperClip + "], states=[" + sitterState + ", " + helperState
                + "], frozen=" + frozen + ", firstPerson=" + firstPerson + ", inputChecked=" + checked + ", movementBlocked=" + blocked
                + ", observedTicks=" + observedTicks + ", groundedTicks=" + groundedTicks + ", rawF=" + rawF + ", position=[" + sitter.position() + ", " + helper.position()
                + "], health=" + sitter.getHealth() + "/" + helper.getHealth() + ", elapsedPickupMs=" + (clientPickupAt == 0 ? -1 : System.currentTimeMillis() - clientPickupAt);
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Sit server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 0) {
            for (int x = -4; x <= 8; x++) for (int z = -4; z <= 4; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var p : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(p, false);
                p.getAbilities().flying = false; p.onUpdateAbilities(); p.removeAllEffects(); p.getInventory().clearContent();
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) p.setItemSlot(slot, ItemStack.EMPTY);
                p.setHealth(20); p.setAbsorptionAmount(0); p.getFoodData().setFoodLevel(6); p.getFoodData().setSaturation(0); p.setDeltaMovement(0, 0, 0);
            }
            position(a, b); expect(server, -2);
        } else if (ack.size() == 2) {
            switch (phase) {
                case -2 -> { position(a, b); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> {
                    if (!SitHandler.isSitting(a.getUUID()) || Math.abs(a.getY() - 80.5) > .1) throw new AssertionError("Native sit did not establish its original half-block offset");
                    expect(server, 2);
                }
                case 2 -> {
                    if (!a.getUUID().equals(((Map<?, ?>)field("reachingSitter")).get(b.getUUID()))) throw new AssertionError("F did not reserve the actual sitter");
                    expect(server, 3);
                }
                case 3 -> {
                    if (pickupCalls != (MISS ? 0 : 1)) throw new AssertionError("Wrong pickup entry count");
                    expect(server, 4);
                }
                case 4 -> {
                    if (!((Set<?>)field("activePickup")).isEmpty() || !((Map<?, ?>)field("reachingSitter")).isEmpty()
                        || SitHandler.isSitting(a.getUUID()) != MISS || !MISS && System.currentTimeMillis() - pickupAt < 6100)
                        throw new AssertionError("Sit/pickup completion retained server ownership");
                    expect(server, 5);
                }
                case 5 -> expect(server, 6);
                case 6 -> expect(server, 7);
                case 7 -> {
                    if (SitHandler.isSitting(a.getUUID()) || !((Set<?>)field("activePickup")).isEmpty() || !((Map<?, ?>)field("reachingSitter")).isEmpty()
                        || sitCalls != (MISS ? 1 : 2) || pickupCalls != (MISS ? 0 : 1) || standCalls != 1
                        || a.getHealth() != 20 || b.getHealth() != 20 || Math.abs(a.getY() - 81) > .05)
                        throw new AssertionError("Final sit state/height/health or native command count differs");
                    System.out.println("[Sit Input] PASS: native /sit, actual F hold/release, " + (MISS ? "out-of-range no-pickup" : "default pickup/lift/reset and command re-entry")
                        + ", paired PAL/first-person/freeze/input/height recovery; health=20/20");
                    expect(server, 8);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void position(ServerPlayer a, ServerPlayer b) {
        a.connection.teleport(.5, 81, .5, -90, 0); b.connection.teleport(MISS ? 2.7 : 1.7, 81, .5, 90, 0);
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; ack.clear(); for (var p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "sit_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "sit_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); },
            b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private SitInputAudit() {}
}
