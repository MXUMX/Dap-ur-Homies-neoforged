package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DapComboChain;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.DapFlairClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.client.QTEClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Natural charge/release and bound G/H input; only startup feature configuration is selected. */
public final class DapComboInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean TIMEOUT = Boolean.getBoolean("coopmoves.dapComboTimeout");
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static final Set<Integer> serverStages = new java.util.LinkedHashSet<>(), windows = new java.util.LinkedHashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, pulseTicks, finalTicks;
    private static boolean listening, sentReady, released, sawQte, sawExtend1, sawExtend2, sawFinal;
    private static long releaseAt;
    private static int pulses;
    private static int steadyChargeTicks;
    private static long previousClientTick;
    private static String last = "";

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.dapComboInputAudit"); }
    public static Boolean rawKeyOverride(int code) {
        if (!enabled()) return null;
        for (var key : new net.minecraft.client.KeyMapping[]{ChargedDapClientHandler.getChargedDapKey(), HighFiveClientHandler.getHighFiveKey()})
            if (key != null && com.cooptest.platform.KeyBindingHelper.getBoundKeyOf(key).getValue() == code) return key.isDown();
        return null;
    }
    public static void sent(CustomPacketPayload payload) {
        if (enabled() && (payload instanceof com.cooptest.QTEButtonPressPayload || payload instanceof com.cooptest.DapFlair.FlairPressPayload))
            System.out.println("[Dap Combo] Sent: " + payload + ", qte=" + QTEClientHandler.isActive() + ", stage=" + QTEClientHandler.getStage()
                + ", flairArmed=" + DapFlairClientHandler.isArmed());
    }
    @SuppressWarnings("unchecked")
    private static Map<UUID, DapComboChain.ComboSession> sessions() {
        try { var f = DapComboChain.class.getDeclaredField("activeCombos"); f.setAccessible(true); return (Map<UUID, DapComboChain.ComboSession>)f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static void observeDap(float a, float b, float fireA, float fireB, long first, long second) {
        if (enabled()) System.out.println("[Dap Combo] Native release: charge=" + a + "/" + b + ", fire=" + fireA + "/" + fireB
            + ", releaseDifferenceMs=" + Math.abs(first - second));
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            context.client().getFramerateLimitTracker().onInputReceived();
            if (p.phase == 4) {
                keys(false, false); System.out.println("[Dap Combo] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = p.phase; pendingTicks = 0;
                if (pending == 1) keys(true, false);
                if (pending == 2) {
                    releaseAt = System.currentTimeMillis() + (HOST ? 0 : 325);
                    System.out.println("[Dap Combo] Release scheduled: due=" + releaseAt + ", received=" + System.currentTimeMillis());
                    if (HOST) { keys(false, false); released = true; }
                }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Dap combo client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Dap Combo] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(DapComboInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(DapComboInputAudit::server);
    }
    private static void keys(boolean g, boolean h) {
        Minecraft.getInstance().getFramerateLimitTracker().onInputReceived();
        ChargedDapClientHandler.getChargedDapKey().setDown(g); HighFiveClientHandler.getHighFiveKey().setDown(h);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        long now = System.currentTimeMillis(), tickGap = previousClientTick == 0 ? 0 : now - previousClientTick;
        previousClientTick = now;
        if (++clientTicks > 1800) throw new AssertionError("Dap combo client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true; client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Dap Combo] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var players = client.level.players().stream().filter(p -> Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())).toList();
        if (players.size() != 2) return;
        var clips = players.stream().map(p -> StrongSlapInputNetworkAudit.animation(client, p.getUUID())).toList();
        var states = players.stream().map(p -> CoopAnimationHandler.getAnimState(p.getUUID())).toList();
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        if (pending == 2) {
            if (!released && System.currentTimeMillis() >= releaseAt) {
                System.out.println("[Dap Combo] Release sampled: due=" + releaseAt + ", actual=" + System.currentTimeMillis());
                keys(false, false); released = true;
            }
            sawQte |= QTEClientHandler.isActive();
            sawExtend1 |= new HashSet<>(clips).equals(Set.of("perfect_dap_extandp1", "perfect_dap_extandp2"));
            sawExtend2 |= clips.stream().allMatch("perfect_dap_extand_both"::equals);
            if (clips.stream().allMatch("perfect_dap_extande_myboyp1"::equals)) { sawFinal = true; finalTicks++; }
            if (pulseTicks > 0) {
                pulseTicks--; if (pulseTicks == 0) keys(false, false);
            } else if (!TIMEOUT && released && QTEClientHandler.isActive() && !windows.contains(QTEClientHandler.getStage())
                && System.currentTimeMillis() >= QTEClientHandler.getWindowStart() && System.currentTimeMillis() <= QTEClientHandler.getWindowEnd()) {
                windows.add(QTEClientHandler.getStage()); pulses++; pulseTicks = 2;
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (!frozen || !blocked || !FirstPersonAnimationTest.isActive()) throw new AssertionError("Active combo lost movement/first-person state");
                String button = QTEClientHandler.getExpectedButton(); keys("G".equals(button), "H".equals(button));
                System.out.println("[Dap Combo] Bound input: stage=" + QTEClientHandler.getStage() + ", button=" + button
                    + ", flairArmed=" + DapFlairClientHandler.isArmed() + ", frozen=" + frozen + ", movementBlocked=" + blocked);
            }
        }
        String detail = "timeout=" + TIMEOUT + ", qte=" + QTEClientHandler.isActive() + ", stage=" + QTEClientHandler.getStage()
            + ", button=" + QTEClientHandler.getExpectedButton() + ", frozen=" + frozen + ", firstPerson=" + FirstPersonAnimationTest.isActive()
            + ", pal=" + clips + ", states=" + states + ", windows=" + windows + ", pulses=" + pulses + ", extend1=" + sawExtend1
            + ", extend2=" + sawExtend2 + ", final=" + sawFinal + ", finalTicks=" + finalTicks + ", ground=" + client.player.onGround()
            + ", released=" + released + ", flairArmed=" + DapFlairClientHandler.isArmed();
        if (pending == 2 && !last.equals(detail)) { last = detail; System.out.println("[Dap Combo] Client: " + detail); }
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> players.stream().allMatch(p -> p.onGround() && Math.abs(p.getY() - 81) < .1)
                && clips.stream().allMatch(String::isEmpty) && !frozen && !FirstPersonAnimationTest.isActive();
            case 1 -> ChargedDapClientHandler.isLocalPlayerCharging() && ChargedDapClientHandler.getLocalChargePercent() >= 1
                && clips.stream().allMatch("dap_charge_idle"::equals);
            case 2 -> TIMEOUT ? sawQte && !QTEClientHandler.isActive() && states.stream().allMatch(s -> s == CoopAnimationHandler.AnimState.NONE)
                : sawExtend1 && sawExtend2 && sawFinal && finalTicks >= 4 && windows.containsAll(Set.of(1, 2, -3, -2, -1));
            case 3 -> !QTEClientHandler.isActive() && !frozen && !FirstPersonAnimationTest.isActive()
                && clips.stream().allMatch(String::isEmpty) && states.stream().allMatch(s -> s == CoopAnimationHandler.AnimState.NONE)
                && !ChargedDapClientHandler.isLocalPlayerCharging();
            default -> throw new AssertionError(pending);
        };
        if (pending == 1) {
            steadyChargeTicks = matched && tickGap >= 20 && tickGap <= 100 ? steadyChargeTicks + 1 : 0;
            matched = steadyChargeTicks >= 20;
        }
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched && pendingTicks >= 2 || pendingTicks > 300) {
            boolean movementChecked = matched && pending == 3;
            if (movementChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (blocked) throw new AssertionError("Combo retained movement lock");
            }
            ClientPlayNetworking.send(new Reply(pending, matched, detail + ", groundedTicks=" + groundedTicks + ", steadyChargeTicks=" + steadyChargeTicks
                + ", tickGapMs=" + tickGap + ", movementChecked=" + movementChecked)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 1800) throw new AssertionError("Dap combo server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        var session = sessions().get(a.getUUID());
        if (session != null && serverStages.add(session.stage)) System.out.println("[Dap Combo] Server stage: " + session.stage
            + ", ticks=" + session.ticksInStage + ", button=" + session.expectedButton);
        if (phase == 0) {
            if (System.getProperty("coopmoves.dapComboSeed") != null) {
                try {
                    var f = DapComboChain.class.getDeclaredField("RANDOM"); f.setAccessible(true);
                    ((java.util.Random)f.get(null)).setSeed(Long.getLong("coopmoves.dapComboSeed"));
                    System.out.println("[Dap Combo] Button RNG seed fixture: " + System.getProperty("coopmoves.dapComboSeed"));
                } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            }
            var cfg = CoopMovesConfig.get();
            if (!cfg.enableDapCombo || cfg.dapChargeWindowMs != 250 || cfg.dapReleaseWindowMs != 500 || cfg.dapPerfectWindowMs != 85)
                throw new AssertionError("Combo requires enabled startup flag and unchanged charge/release clocks");
            for (int x = -5; x <= 6; x++) for (int z = -4; z <= 4; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var p : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.CREATIVE); p.removeAllEffects();
                p.getAbilities().flying = false; p.onUpdateAbilities(); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setDeltaMovement(0, 0, 0);
            }
            position(a, b); expect(server, -2);
        } else if (ack.size() == 2) {
            switch (phase) {
                case -2 -> { position(a, b); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> {
                    if (!ChargedDapHandler.isFullyCharged(a.getUUID()) || !ChargedDapHandler.isFullyCharged(b.getUUID())) return;
                    expect(server, 2);
                }
                case 2 -> {
                    if (!serverStages.containsAll(TIMEOUT ? Set.of(0, -1) : Set.of(0, 1, 2, 3))) throw new AssertionError("Combo skipped expected stages: " + serverStages);
                    expect(server, 3);
                }
                case 3 -> {
                    if (DapComboChain.isInCombo(a.getUUID()) || DapComboChain.isInCombo(b.getUUID())) throw new AssertionError("Combo retained server membership");
                    System.out.println("[Dap Combo] PASS: native charge/release and " + (TIMEOUT ? "unanswered timeout" : "three-stage G/H completion") + "; stages=" + serverStages);
                    expect(server, 4);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    public static void observeRelease(net.minecraft.server.level.ServerPlayer player, String boundary) {
        if (enabled()) System.out.println("[Dap Combo] Release " + boundary + ": player=" + player.getName().getString()
            + ", now=" + System.currentTimeMillis() + ", charge=" + ChargedDapHandler.getChargePercent(player.getUUID())
            + ", waiting=" + ChargedDapHandler.waitingForPartner + ", releaseTimes=" + ChargedDapHandler.releaseTime
            + ", position=" + player.position());
    }
    private static void position(net.minecraft.server.level.ServerPlayer a, net.minecraft.server.level.ServerPlayer b) {
        a.connection.teleport(.5, 81, .5, -90, 0); b.connection.teleport(1.9, 81, .5, 90, 0);
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; ack.clear(); for (var p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "dapcombo_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "dapcombo_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); },
            b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private DapComboInputAudit() {}
}
