package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.SlapHandler;
import com.cooptest.StrongSlapHandler;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Preserve landed-effect lifetimes while retiring only their original pending work. */
final class OrdinarySlapBoundaryTests {
    static final List<String> CASES = List.of("look_replaced", "look_cleanup", "look_stale_player", "look_dead_player",
        "mounted_victim", "charge_handoff", "pair_reentry");
    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> {
            DapTimelineTests.useRealTime();
            var actors = new TestPlayers(helper, "slap-boundary-" + feature);
            guarded(actors, () -> {
                var a = actors.first; var b = actors.second;
                boolean aerial = !feature.equals("charge_handoff") && !feature.equals("pair_reentry");
                b.setPos(a.getX() + 1, a.getY(), a.getZ());
                face(a); face(b); a.setOnGround(!aerial);
                a.setGameMode(GameType.SURVIVAL); b.setGameMode(GameType.SURVIVAL);
                a.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                b.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                if (feature.equals("mounted_victim")) {
                    var carrier = actors.add("slap-carrier"); carrier.setPos(b.position());
                    check(helper, b.startRiding(carrier, true, true), "Mounted aerial fixture failed to mount");
                    System.out.println("[Ordinary Slap Boundary Audit] Native mount raised target; attackerY=" + a.getY() + "; targetY=" + b.getY());
                    a.setPos(a.getX(), b.getY(), a.getZ());
                }
                check(helper, SlapHandler.checkSlapOnRelease(a, 1000), "Slap boundary entry failed: " + feature);
                if (feature.equals("charge_handoff")) {
                    GameTestPlatform.receive(a, new ChargedDapHandler.ChargeStartPayload());
                    check(helper, ChargedDapHandler.isCharging(a.getUUID()), "Replacement charge did not start");
                    after(helper, 700, () -> guarded(actors, () -> {
                        check(helper, closes(b) == 0 && ChargedDapHandler.isCharging(a.getUUID()), "Retired slap hit during a new accepted charge");
                        finish(helper, actors, feature);
                    })); return;
                }
                if (feature.equals("pair_reentry")) {
                    var replacement = actors.add("slap-new-partner");
                    b.setPos(a.getX() + 10, a.getY(), a.getZ());
                    replacement.setPos(a.getX() + 1, a.getY(), a.getZ()); face(replacement); face(a);
                    check(helper, SlapHandler.checkSlapOnRelease(a, 1000), "Replacement slap did not start");
                    after(helper, 700, () -> guarded(actors, () -> {
                        check(helper, closes(b) == 0 && closes(replacement) == 1, "Old pending slap hit the abandoned partner after replacement");
                        finish(helper, actors, feature);
                    })); return;
                }
                helper.startSequence().thenWaitUntil(() -> helper.assertTrue(closes(b) == 1, "Waiting for actual aerial impact"))
                    .thenExecute(() -> guarded(actors, () -> landed(helper, actors, feature)));
            });
        });
    }
    private static void landed(GameTestHelper helper, TestPlayers actors, String feature) {
        var b = actors.second;
        check(helper, locks(b, true) == 1, "Aerial hit did not acquire its look lock");
        var lookup = CoopMovesGameTests.testPlayers(b.level().getServer());
        if (feature.equals("mounted_victim")) check(helper, !b.isPassenger() && !com.cooptest.slap.SlapBuryHandler.isBuried(b.getUUID()),
            "Mounted aerial victim was not detached or was incorrectly buried");
        if (feature.equals("look_cleanup")) {
            PlayerCleanupHandler.cleanup(b);
            check(helper, locks(b, false) == 1, "Cleanup stranded a landed aerial look lock");
        }
        if (feature.equals("look_replaced")) StrongSlapHandler.sendLookLockAtYaw(b, 33);
        if (feature.equals("look_stale_player")) lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "slap-new-player", b.getUUID()));
        if (feature.equals("look_dead_player")) b.setHealth(0);
        if (feature.equals("look_dead_player")) helper.runAfterDelay(2, () -> guarded(actors, () ->
            check(helper, locks(b, false) == 1, "Dead victim retained the landed aerial look lock")));
        after(helper, 3300, () -> guarded(actors, () -> {
            try {
                long expected = feature.equals("look_replaced") || feature.equals("look_stale_player") ? 0 : 1;
                check(helper, locks(b, false) == expected, "Retired aerial look release affected a replacement or fired twice: " + feature);
                finish(helper, actors, feature);
            } finally { lookup.put(b.getUUID(), b); }
        }));
    }
    private static void face(ServerPlayer player) { player.setYRot(-90); player.setYHeadRot(-90); player.setXRot(0); }
    private static long closes(ServerPlayer player) { return TestPackets.received(player.getUUID(), SlapHandler.ScreenClosePayload.class).size(); }
    private static long locks(ServerPlayer player, boolean locked) { return TestPackets.received(player.getUUID(), StrongSlapHandler.LookLockPayload.class)
        .stream().filter(p -> p.playerId().equals(player.getUUID()) && p.locked() == locked).count(); }
    private static void after(GameTestHelper helper, long ms, Runnable action) {
        long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(ms);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= until, "Waiting for original aerial release deadline")).thenExecute(action);
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature) {
        System.out.println("[Ordinary Slap Boundary Audit] " + feature + " passed"); helper.succeed(); actors.close();
    }
    private static void guarded(TestPlayers actors, Runnable action) {
        try { action.run(); } catch (Throwable error) {
            var lookup = CoopMovesGameTests.testPlayers(actors.first.level().getServer());
            lookup.put(actors.first.getUUID(), actors.first); lookup.put(actors.second.getUUID(), actors.second);
            actors.close(); throw error;
        }
    }
    private OrdinarySlapBoundaryTests() {}
}
