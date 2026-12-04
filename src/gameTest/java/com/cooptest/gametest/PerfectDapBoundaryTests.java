package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.DapPositioning;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Separate movement/block clocks, real release receiver, and scoped queued-positioning retirement. */
final class PerfectDapBoundaryTests {
    static final List<String> CASES = List.of("timing", "release", "stale_release", "cancelled_turn", "release_handoff");
    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "perfect-boundary-" + feature);
        var a = actors.first; var b = actors.second;
        var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
        try {
            PerfectDapTests.start(helper, a, b, true);
            if (feature.equals("timing")) {
                after(helper, 900, () -> {
                    try {
                        check(helper, !ChargedDapHandler.isPerfectDapFrozen(a.getUUID()) && !ChargedDapHandler.isPerfectDapFrozen(b.getUUID()), "Perfect movement did not release at its original 812ms boundary");
                        check(helper, ChargedDapHandler.isInBlockingAnimation(a.getUUID()) && ChargedDapHandler.isInBlockingAnimation(b.getUUID()), "Movement release ended the distinct 1210ms blocking lease early");
                        check(helper, !DapPositioning.impactHappened(a.getUUID()), "Perfect release opened before 1210ms");
                        after(helper, 450, () -> {
                            try {
                                check(helper, !ChargedDapHandler.isInBlockingAnimation(a.getUUID()) && DapPositioning.impactHappened(a.getUUID()), "Original perfect block/release boundary changed");
                                after(helper, 1300, () -> {
                                    try { check(helper, !DapPositioning.impactHappened(a.getUUID()) && !DapPositioning.impactHappened(b.getUUID()), "Perfect release window survived expiry"); passed(helper, feature); }
                                    finally { actors.close(); }
                                });
                            } catch (Throwable error) { actors.close(); throw error; }
                        });
                    } catch (Throwable error) { actors.close(); throw error; }
                }); return;
            }
            if (feature.equals("cancelled_turn")) {
                PlayerCleanupHandler.cleanup(b);
                a.setYRot(17); b.setYRot(29);
                var positionA = a.position(); var positionB = b.position();
                PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal()); PoseNetworking.broadcastAnimState(b, AnimState.SHIELD.ordinal());
                after(helper, 650, () -> {
                    try {
                        check(helper, a.getYRot() == 17 && b.getYRot() == 29 && a.position().equals(positionA) && b.position().equals(positionB), "Retired perfect turning/positioning changed replacement state");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("release")) {
                capture(a, b); release(a);
                check(helper, ends(a, a, b) == 0 && ends(b, a, b) == 0, "Early perfect release was accepted");
            }
            after(helper, 1300, () -> {
                try {
                    capture(a, b);
                    if (feature.equals("stale_release")) {
                        lookup.put(a.getUUID(), GameTestPlatform.testPlayer(a.level(), "perfect-release-replacement", a.getUUID()));
                        try { release(a); check(helper, ends(a, a, b) == 0 && ends(b, a, b) == 0, "Superseded player instance released an active perfect pair"); }
                        finally { lookup.put(a.getUUID(), a); }
                    }
                    if (feature.equals("release_handoff")) {
                        var c = actors.add("perfect-release-next"); c.setPos(b.position());
                        DapPositioning.openReleaseWindow(a, c, false);
                        PlayerCleanupHandler.cleanup(b); capture(a, b); TestPackets.watch(c.getUUID());
                        after(helper, 600, () -> {
                            try {
                                release(a);
                                check(helper, ends(a, a, c) == 2 && ends(c, a, c) == 2 && ends(a, b) == 0, "Retiring the old perfect pair erased or redirected the newer release window");
                                passed(helper, feature);
                            } finally { actors.close(); }
                        }); return;
                    }
                    release(a);
                    check(helper, ends(a, a, b) == 2 && ends(b, a, b) == 2, "Legitimate post-impact perfect release did not reach both participants");
                    after(helper, 600, () -> {
                        try {
                            check(helper, !DapPositioning.impactHappened(a.getUUID()) && !DapPositioning.impactHappened(b.getUUID()), "Released pair retained its window");
                            check(helper, TestPackets.received(a.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
                                .noneMatch(packet -> packet.animStateOrdinal() == 0 && (packet.playerId().equals(a.getUUID()) || packet.playerId().equals(b.getUUID()))), "Retired perfect completion reset the newer end animation");
                            passed(helper, feature);
                        } finally { actors.close(); }
                    });
                } catch (Throwable error) { lookup.put(a.getUUID(), a); actors.close(); throw error; }
            });
        } catch (Throwable error) { lookup.put(a.getUUID(), a); actors.close(); throw error; }
    }
    private static void release(ServerPlayer player) { GameTestPlatform.receive(player, new DapPositioning.DapReleasePayload()); }
    private static void capture(ServerPlayer a, ServerPlayer b) { TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID()); }
    private static long ends(ServerPlayer player, ServerPlayer... actors) {
        var ids = java.util.Arrays.stream(actors).map(ServerPlayer::getUUID).collect(java.util.stream.Collectors.toSet());
        return TestPackets.received(player.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
            .filter(packet -> packet.animStateOrdinal() == AnimState.DAP_END.ordinal() && ids.contains(packet.playerId())).count();
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for real perfect boundary")).thenIdle(1).thenExecute(action);
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Perfect Boundary Audit] " + feature + " passed"); helper.succeed(); }
    private PerfectDapBoundaryTests() {}
}
