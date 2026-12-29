package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.ModEffects;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.blackflash.BlackFlashClient;
import com.cooptest.blackflash.BlackFlashConfig;
import com.cooptest.blackflash.BlackFlashDap;
import com.cooptest.blackflash.BlackFlashHandler;
import com.cooptest.blackflash.BlackFlashRedap;
import com.cooptest.blackflash.BlackFlashStats;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Real G charge and re-dap input; no action clocks, rewards or stats are seeded. */
public final class BlackFlashInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean TIMEOUT = Boolean.getBoolean("coopmoves.blackFlashTimeout");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static final Map<UUID, Integer> baseline = new HashMap<>(), grants = new HashMap<>();
    private static final List<Integer> kinds = new ArrayList<>();
    private static final Map<Integer, Integer> visualSamples = new HashMap<>();
    private static final Set<Integer> frozenKinds = new HashSet<>();
    private static int phase, ticks, pending, clientTicks, pendingTicks, matchingTicks, windows, presses, chargeStarts, chargeReleases, entries, silencePackets;
    private static boolean listening, sentReady, pulsed, gDown;
    private static long releaseAt, redapAt, entryAt;
    private static boolean handedOff;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.blackFlashInputAudit"); }
    private static void record(String kind, Object value) { System.out.println("[Black Flash Input] " + kind + ": " + new Gson().toJson(value)); }
    public static Boolean rawKeyOverride(int code) {
        var key = ChargedDapClientHandler.getChargedDapKey();
        return enabled() && key != null && code == KeyBindingHelper.getBoundKeyOf(key).getValue() ? gDown : null;
    }
    private static void key(boolean down) { gDown = down; ChargedDapClientHandler.getChargedDapKey().setDown(down); }
    public static void sent(CustomPacketPayload packet) {
        if (!enabled()) return;
        if (packet instanceof ChargedDapHandler.ChargeStartPayload) chargeStarts++;
        else if (packet instanceof ChargedDapHandler.ChargeReleasePayload) chargeReleases++;
        else if (packet instanceof BlackFlashRedap.PressPayload) presses++;
        else return;
        record("Input send", Map.of("type", packet.type().id().toString(), "starts", chargeStarts, "releases", chargeReleases,
            "presses", presses, "window", windows));
    }
    public static <T extends CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> observeReceiver(
            CustomPacketPayload.Type<T> type, ClientPlayNetworking.PlayPayloadHandler<T> delegate) {
        if (!enabled()) return delegate;
        return (packet, context) -> {
            delegate.receive(packet, context);
            context.client().execute(() -> {
                if (packet instanceof BlackFlashRedap.WindowPayload window) {
                    windows++; if (!TIMEOUT) redapAt = System.currentTimeMillis() + window.openInMs() + 80;
                    record("Window", Map.of("index", windows, "opensInMs", window.openInMs(), "windowMs", window.windowMs()));
                } else if (packet instanceof BlackFlashHandler.BlackFlashPayload burst && burst.kind() != 1 && burst.kind() != 2) {
                    kinds.add(burst.kind()); record("Burst", Map.of("kind", burst.kind(), "count", kinds.size()));
                } else if (packet instanceof BlackFlashHandler.SilencePayload silence) {
                    silencePackets++; record("Silence", Map.of("durationMs", silence.durationMs()));
                }
            });
        };
    }
    public static void entered(ServerPlayer a, ServerPlayer b, boolean counted) {
        if (!enabled()) return;
        entries++; entryAt = System.currentTimeMillis();
        record("Entry", Map.of("a", a.getName().getString(), "b", b.getName().getString(), "counted", counted,
            "alwaysOn", BlackFlashDap.isAlwaysOn(), "chance", BlackFlashConfig.get().blackFlashChance));
        if (!counted || BlackFlashDap.isAlwaysOn()) throw new AssertionError("Black Flash fixture bypassed earned perfect-dap entry");
    }
    public static void rewarded(ServerPlayer player) {
        if (!enabled() || handedOff) return;
        int count = grants.merge(player.getUUID(), 1, Integer::sum);
        var todo = player.getEffect(ModEffects.TODO); var strength = player.getEffect(MobEffects.STRENGTH);
        var regen = player.getEffect(MobEffects.REGENERATION); var absorption = player.getEffect(MobEffects.ABSORPTION);
        record("Reward", Map.of("player", player.getName().getString(), "count", count, "todo", todo == null ? 0 : todo.getDuration(),
            "strength", strength == null ? 0 : strength.getDuration(), "regen", regen == null ? 0 : regen.getDuration(),
            "health", player.getHealth(), "absorption", player.getAbsorptionAmount(), "elapsed", System.currentTimeMillis() - entryAt));
        if (todo == null || strength == null || regen == null || absorption == null || player.getHealth() != 20
                || player.getAbsorptionAmount() != 8 || absorption.getAmplifier() != 1
                || todo.getAmplifier() != 0 || strength.getAmplifier() != 0 || regen.getAmplifier() != 0
                || todo.getDuration() < count * 1200 - 100 || todo.getDuration() > count * 1200
                || strength.getDuration() != todo.getDuration() || regen.getDuration() != todo.getDuration())
            throw new AssertionError("Earned Black Flash reward differs");
    }
    public static void init() {
        if (TodoInputAudit.enabled()) TodoInputAudit.init();
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 3) {
                key(false); System.out.println("[Black Flash Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else { pending = packet.phase; pendingTicks = 0; matchingTicks = 0; pulsed = false; }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Black Flash client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Black Flash Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(BlackFlashInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(BlackFlashInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Black Flash client timed out at " + pending);
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true; client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Black Flash Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        long now = System.currentTimeMillis();
        if (releaseAt != 0 && now >= releaseAt) { key(false); releaseAt = 0; }
        if (redapAt != 0 && now >= redapAt) {
            key(true); redapAt = 0; releaseAt = now + 100;
            record("Bound redap", Map.of("window", windows, "now", now));
        }
        if (pending == 0) return;
        pendingTicks++;
        if (pending == 1 && !pulsed) { key(true); releaseAt = now + 350; pulsed = true; }
        var actors = client.level.players().stream().filter(p -> Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())).toList();
        var clips = actors.stream().map(p -> StrongSlapInputNetworkAudit.animation(client, p.getUUID())).toList();
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        if (!kinds.isEmpty() && actors.size() == 2 && clips.stream().allMatch("black_flash_dap"::equals)) {
            int kind = kinds.getLast(); visualSamples.merge(kind, 1, Integer::sum);
            if (frozen) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (!blocked) throw new AssertionError("Black Flash freeze did not block movement");
                frozenKinds.add(kind);
            }
        }
        var expected = TIMEOUT ? List.of(0) : List.of(0, 3, 4, 5);
        boolean rewarded = client.player.hasEffect(ModEffects.TODO) && client.player.hasEffect(MobEffects.STRENGTH)
            && client.player.hasEffect(MobEffects.REGENERATION) && client.player.getHealth() == 20 && client.player.getAbsorptionAmount() == 8;
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> actors.size() == 2 && client.player.onGround() && client.player.getHealth() == 12 && !client.player.hasEffect(ModEffects.TODO)
                && clips.stream().allMatch(String::isEmpty) && !frozen && !FirstPersonAnimationTest.isActive();
            case 1 -> kinds.equals(expected) && presses == (TIMEOUT ? 0 : 3) && windows == (TIMEOUT ? 1 : 3)
                && expected.stream().allMatch(kind -> visualSamples.getOrDefault(kind, 0) >= 2 && frozenKinds.contains(kind))
                && FirstPersonAnimationTest.isActive() && rewarded;
            case 2 -> rewarded && client.player.onGround() && ClientAccess.screen(client) == null && clips.stream().allMatch(String::isEmpty)
                && !frozen && !FirstPersonAnimationTest.isActive() && !ChargedDapClientHandler.isLocalPlayerCharging()
                && !(boolean)field(BlackFlashClient.class, "silenced") && (long)field(BlackFlashClient.class, "redapCloseAt") < 0;
            default -> throw new AssertionError(pending);
        };
        matchingTicks = matched ? matchingTicks + 1 : 0;
        if (matchingTicks >= 4 || pendingTicks > 300) {
            boolean input = matched && pending == 2;
            if (input) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean moves = client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick(); if (!moves) throw new AssertionError("Black Flash retained input freeze");
            }
            String detail = "timeout=" + TIMEOUT + ", kinds=" + kinds + ", windows=" + windows + ", presses=" + presses
                + ", samples=" + visualSamples + ", frozenKinds=" + frozenKinds + ", frozen=" + frozen + ", pal=" + clips
                + ", firstPerson=" + FirstPersonAnimationTest.isActive() + ", health=" + client.player.getHealth()
                + ", absorption=" + client.player.getAbsorptionAmount() + ", rewarded=" + rewarded + ", ground=" + client.player.onGround()
                + ", observedTicks=" + matchingTicks + ", inputChecked=" + input + ", silencePackets=" + silencePackets
                + ", silenced=" + field(BlackFlashClient.class, "silenced") + ", redapCloseAt=" + field(BlackFlashClient.class, "redapCloseAt");
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (handedOff) return;
        if (++ticks > 2400) throw new AssertionError("Black Flash server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 0) {
            var config = CoopMovesConfig.get();
            if (BlackFlashDap.isAlwaysOn() || BlackFlashConfig.get().blackFlashChance != 1 || config.dapChargeWindowMs != 250
                    || config.dapReleaseWindowMs != 500 || config.dapPerfectWindowMs != 85) throw new AssertionError("Unexpected Black Flash fixture configuration");
            for (int x = TodoInputAudit.enabled() ? -16 : -8; x <= (TodoInputAudit.enabled() ? 128 : 16); x++) for (int z = TodoInputAudit.enabled() ? -16 : -8; z <= (TodoInputAudit.enabled() ? 16 : 8); z++) {
                a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                if (TodoInputAudit.enabled()) for (int y=81;y<=100;y++) a.level().setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(player, false);
                player.removeAllEffects(); player.setAbsorptionAmount(0); player.setHealth(12);
                player.getFoodData().setFoodLevel(16); player.getFoodData().setSaturation(0); player.getInventory().clearContent();
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) player.setItemSlot(slot, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); baseline.put(player.getUUID(), stat(player));
            }
            position(a, b); expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> { position(a, b); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> {
                    int count = TIMEOUT ? 1 : 4;
                    if (entries != 1 || grants.getOrDefault(a.getUUID(), 0) != count || grants.getOrDefault(b.getUUID(), 0) != count
                            || stat(a) - baseline.get(a.getUUID()) != count || stat(b) - baseline.get(b.getUUID()) != count)
                        throw new AssertionError("Black Flash did not grant/count every earned chain link");
                    expect(server, 2);
                }
                case 2 -> {
                    if (!((Map<?, ?>)field(BlackFlashRedap.class, "WINDOWS")).isEmpty()
                            || !((List<?>)field(BlackFlashDap.class, "PENDING")).isEmpty() || !((List<?>)field(BlackFlashDap.class, "UNFREEZE")).isEmpty()) return;
                    record("PASS", Map.of("timeout", TIMEOUT, "entries", entries, "hostGrants", grants.get(a.getUUID()), "guestGrants", grants.get(b.getUUID()),
                        "hostStatsDelta", stat(a) - baseline.get(a.getUUID()), "guestStatsDelta", stat(b) - baseline.get(b.getUUID()),
                        "stats", Map.of(a.getUUID().toString(), Map.of("name", "AuditHost", "daps", stat(a)), b.getUUID().toString(), Map.of("name", "AuditGuest", "daps", stat(b))),
                        "elapsed", System.currentTimeMillis() - entryAt));
                    if (TodoInputAudit.enabled()) { handedOff=true; TodoInputAudit.begin(server); }
                    else expect(server, 3);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void position(ServerPlayer a, ServerPlayer b) {
        a.connection.teleport(.5, 81, .5, -90, 0); b.connection.teleport(1.9, 81, .5, 90, 0);
    }
    private static int stat(ServerPlayer player) {
        var entry = ((Map<?, ?>)field(BlackFlashStats.class, "STATS")).get(player.getUUID());
        return entry == null ? 0 : ((BlackFlashStats.Entry)entry).daps;
    }
    private static Object field(Class<?> type, String name) {
        try { var f = type.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "black_flash_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "black_flash_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private BlackFlashInputAudit() {}
}
