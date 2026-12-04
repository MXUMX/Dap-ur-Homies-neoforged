package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.DapSession;
import com.cooptest.DapSessionManager;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import com.cooptest.platform.ServerTickEvents;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Native ticks and real wall-clock deadlines, with captured vanilla sound/custom payload transport. */
final class DapTimelineTests {
    private static boolean gateRegistered, timedTestsStarted;
    static void useRealTime() { timedTestsStarted = true; }
    static void registerClockGate() {
        if (gateRegistered) return;
        gateRegistered = true;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Vanilla GameTestServer deliberately does not wait between ticks; timers need real time.
            if (timedTestsStarted && server instanceof net.minecraft.gametest.framework.GameTestServer) {
                java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
            }
        });
        if (Boolean.getBoolean("coopmoves.flairBoundaryAudit")) {
            com.cooptest.platform.ServerLifecycleEvents.SERVER_STARTED.register(started ->
                ServerTickEvents.END_SERVER_TICK.register(server -> {
                    if (server == started && server instanceof net.minecraft.gametest.framework.GameTestServer
                            && server.getPlayerList().getPlayers().stream().anyMatch(player -> com.cooptest.DapFlair.hasWindow(player.getUUID()))) {
                        System.out.println("[Flair Boundary Audit] Stalled after gameplay maintenance for 900ms");
                        java.util.concurrent.locks.LockSupport.parkNanos(900_000_000);
                    }
                }));
        }
    }
    static final List<String> CASES = List.of("cleanup_tier0", "cleanup_tier1", "cleanup_tier2",
        "complete_tier0", "complete_tier1", "complete_tier2", "reentry", "superseded_animation", "partner_handoff", "charge_handoff",
        "missing_player", "dead", "spectator", "dimension", "stale_session", "stale_before_tick", "reentrant_position", "invalid_pair", "position_timeout");

    static void run(GameTestHelper helper, String feature) {
        if (feature.startsWith("cleanup_") || feature.startsWith("complete_")
                || feature.equals("reentry") || feature.equals("superseded_animation") || feature.endsWith("_handoff")) {
            // Synchronous feature-switch fixtures finish before these native multi-tick checks start.
            helper.runAfterDelay(2, () -> delayed(helper, feature));
            return;
        }
        try (var actors = new TestPlayers(helper, "timeline-session")) {
            var a = actors.first; var b = actors.second;
            var server = helper.getLevel().getServer();
            int[] completed = {0};
            if (feature.equals("invalid_pair")) {
                check(helper, DapSessionManager.createSession(a.getUUID(), a.getUUID(), 1.4, DapSession.DapType.NORMAL_DAP) == null,
                    "Positioning accepted the same player twice");
                for (double distance : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
                    check(helper, DapSessionManager.createSession(a.getUUID(), b.getUUID(), distance, DapSession.DapType.NORMAL_DAP) == null,
                        "Positioning accepted an invalid distance");
                }
                passed(helper, feature); return;
            }
            var session = feature.equals("stale_before_tick") ? boundSession(a, b)
                : DapSessionManager.createSession(a.getUUID(), b.getUUID(), 1.4, DapSession.DapType.NORMAL_DAP);
            session.onComplete(() -> completed[0]++);
            var players = CoopMovesGameTests.testPlayers(server);
            switch (feature) {
                case "reentrant_position" -> {
                    DapSession[] replacement = {null};
                    session.onComplete(() -> {
                        DapSessionManager.removeSessionForPlayer(a.getUUID());
                        replacement[0] = DapSessionManager.createSession(a.getUUID(), b.getUUID(), 1.5, DapSession.DapType.NORMAL_DAP);
                    });
                    tickSessions(server);
                    check(helper, replacement[0] != null && DapSessionManager.getSession(a.getUUID()) == replacement[0]
                        && DapSessionManager.isInSession(a.getUUID()) && DapSessionManager.isInSession(b.getUUID()),
                        "Completed positioning removed its replacement session");
                }
                case "position_timeout" -> {
                    for (int i = 0; i < 101; i++) {
                        b.setPos(a.getX() + 20, a.getY(), a.getZ());
                        tickSessions(server);
                    }
                    check(helper, completed[0] == 1 && !DapSessionManager.isInSession(a.getUUID()),
                        "Positioning timeout discarded the session without its completion callback");
                }
                case "stale_session", "stale_before_tick" -> {
                    b.setPos(a.getX() + 20, a.getY(), a.getZ());
                    if (feature.equals("stale_session")) tickSessions(server);
                    var replacement = GameTestPlatform.testPlayer(helper.getLevel(), "timeline-replacement", a.getUUID());
                    replacement.setPos(a.position());
                    Vec3 before = replacement.position();
                    players.put(a.getUUID(), replacement);
                    try {
                        tickSessions(server);
                        check(helper, completed[0] == 0 && !DapSessionManager.isInSession(a.getUUID())
                            && replacement.position().equals(before), "Old positioning session acted on a same-UUID replacement");
                    } finally { players.put(a.getUUID(), a); }
                }
                default -> {
                    if (feature.equals("missing_player")) players.remove(b.getUUID());
                    else if (feature.equals("dead")) b.setHealth(0);
                    else if (feature.equals("spectator")) b.setGameMode(GameType.SPECTATOR);
                    else if (feature.equals("dimension")) players.put(b.getUUID(), GameTestPlatform.testPlayer(
                        server.getLevel(net.minecraft.world.level.Level.NETHER), "timeline-other-world", b.getUUID()));
                    else throw new IllegalArgumentException(feature);
                    try {
                        tickSessions(server);
                        check(helper, completed[0] == 0 && !DapSessionManager.isInSession(a.getUUID())
                            && !DapSessionManager.isInSession(b.getUUID()), "Invalid positioning participant retained pair or ran completion: " + feature);
                    } finally { players.put(b.getUUID(), b); }
                }
            }
            passed(helper, feature);
        }
    }

    private static void delayed(GameTestHelper helper, String feature) {
        timedTestsStarted = true;
        var actors = new TestPlayers(helper, "timeline");
        try {
            var a = actors.first; var b = actors.second;
            int tier = feature.endsWith("tier0") ? 0 : feature.endsWith("tier2") ? 2 : 1;
            start(helper, a, b, tier);
            if (feature.endsWith("_handoff")) {
                resetCapture(a, b);
                ServerPlayer next;
                if (feature.equals("partner_handoff")) {
                    next = actors.add("timeline-next-partner");
                    next.setPos(b.position());
                    start(helper, a, next, 2);
                } else {
                    next = null;
                    GameTestPlatform.receive(a, new ChargedDapHandler.ChargeStartPayload());
                    check(helper, ChargedDapHandler.isCharging(a.getUUID()), "New charge was not accepted for the handoff fixture");
                }
                check(helper, resets(a, b, b) == 1, "Leaving the old pair did not reset the abandoned partner");
                check(helper, resets(a, a, a) == 0, "Handoff reset the participant starting a new action");
                after(helper, 2100, () -> {
                    try {
                        check(helper, resets(a, b, b) == 1, "Abandoned partner was reset repeatedly or not at all");
                        check(helper, resets(a, a, a) == (next == null ? 0 : 1), "Old sequence reset the new action");
                        if (next != null) check(helper, resets(a, next, next) == 1, "Replacement partner never completed");
                        else check(helper, ChargedDapHandler.isCharging(a.getUUID()), "Old sequence cleared the new charge");
                        passed(helper, feature);
                    } finally { actors.close(); }
                });
                return;
            }
            if (feature.equals("reentry")) {
                after(helper, 600, () -> {
                    try {
                        start(helper, a, b, 2);
                        resetCapture(a, b);
                        after(helper, 1300, () -> {
                            try {
                                check(helper, resets(a, a, b) == 0, "Previous dap reset its replacement animation");
                                after(helper, 800, () -> finish(helper, actors, feature, 2));
                            } catch (Throwable error) { actors.close(); throw error; }
                        });
                    } catch (Throwable error) { actors.close(); throw error; }
                });
                return;
            }
            if (feature.startsWith("cleanup_")) PlayerCleanupHandler.cleanup(b);
            if (feature.startsWith("cleanup_") || feature.equals("superseded_animation")) {
                PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                PoseNetworking.broadcastAnimState(b, AnimState.SHIELD.ordinal());
            }
            resetCapture(a, b);
            after(helper, 2100, () -> finish(helper, actors, feature, tier));
        } catch (Throwable error) { actors.close(); throw error; }
    }

    private static void start(GameTestHelper helper, ServerPlayer a, ServerPlayer b, int tier) {
        PoseNetworking.broadcastAnimState(a, AnimState.DAP_HIT_BAD.ordinal());
        PoseNetworking.broadcastAnimState(b, AnimState.DAP_HIT_BAD.ordinal());
        try {
            var method = ChargedDapHandler.class.getDeclaredMethod("executeTier" + tier,
                net.minecraft.server.level.ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class);
            method.setAccessible(true);
            method.invoke(null, a.level(), a.position().add(b.position()).scale(.5), a, b);
            tickSessions(a.level().getServer());
            check(helper, !DapSessionManager.isInSession(a.getUUID()), "Ordinary dap positioning fixture did not complete");
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature, int tier) {
        try {
            var a = actors.first; var b = actors.second;
            boolean completed = feature.startsWith("complete_") || feature.equals("reentry");
            check(helper, resets(a, a, b) == (completed ? 2 : 0), "Wrong delayed animation reset count: " + feature);
            check(helper, sounds(a, b) == (completed ? 1 : 0), "Wrong delayed impact sound count: " + feature + "/tier" + tier
                + "; captured=" + TestPackets.packets(a.getUUID(), ClientboundSoundPacket.class).stream()
                    .map(p -> p.getSound().value().location() + "@" + p.getX() + "," + p.getZ()).toList()
                + "; players=" + a.position() + "/" + b.position());
            passed(helper, feature);
        } finally { actors.close(); }
    }
    private static long resets(ServerPlayer receiver, ServerPlayer a, ServerPlayer b) {
        return TestPackets.received(receiver.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
            .filter(p -> p.playerId().equals(a.getUUID()) || p.playerId().equals(b.getUUID())).filter(p -> p.animStateOrdinal() == 0).count();
    }
    private static long sounds(ServerPlayer a, ServerPlayer b) {
        Vec3 mid = a.position().add(b.position()).scale(.5);
        var expected = new ClientboundSoundPacket(net.minecraft.core.Holder.direct(SoundEvents.PLAYER_ATTACK_WEAK),
            net.minecraft.sounds.SoundSource.PLAYERS, mid.x, mid.y + 1.3, mid.z, .9f, 1.1f, 0);
        return TestPackets.packets(a.getUUID(), ClientboundSoundPacket.class).stream()
            .filter(p -> p.getSound().value().location().equals(SoundEvents.PLAYER_ATTACK_WEAK.location())
                && p.getX() == expected.getX() && p.getZ() == expected.getZ()).count();
    }
    private static void resetCapture(ServerPlayer a, ServerPlayer b) { TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID()); }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for actual dap delay"))
            .thenExecute(action);
    }
    private static void tickSessions(MinecraftServer server) {
        try {
            var method = DapSessionManager.class.getDeclaredMethod("tick", MinecraftServer.class);
            method.setAccessible(true); method.invoke(null, server);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static DapSession boundSession(ServerPlayer first, ServerPlayer second) {
        try {
            var method = DapSessionManager.class.getMethod("createSession", ServerPlayer.class, ServerPlayer.class, double.class, DapSession.DapType.class);
            return (DapSession)method.invoke(null, first, second, 1.4, DapSession.DapType.NORMAL_DAP);
        } catch (NoSuchMethodException oldBaseline) {
            // The checksum-pinned previous release has only the UUID factory.
            return DapSessionManager.createSession(first.getUUID(), second.getUUID(), 1.4, DapSession.DapType.NORMAL_DAP);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void passed(GameTestHelper helper, String feature) {
        System.out.println("[Dap Timeline Audit] " + feature + " passed"); helper.succeed();
    }
    private DapTimelineTests() {}
}
