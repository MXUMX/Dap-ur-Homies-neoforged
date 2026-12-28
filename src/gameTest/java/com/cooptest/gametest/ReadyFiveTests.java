package com.cooptest.gametest;

import com.cooptest.PlayerCleanupHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.HighFiveHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import com.cooptest.highfive.ReadyFiveHandler;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Synchronous production pairing, independent invalidation, and unmodified wall-clock cues. */
final class ReadyFiveTests {
    static final List<String> CASES = List.of("complete", "cleanup", "pose_cancel", "stale_arm", "replacement_visual",
        "missing_player", "stale_actor", "dimension_identity", "dead", "spectator", "mount", "reentry", "runtime_disable", "hand_ack");

    static void run(GameTestHelper helper, String feature) {
        var actors = new TestPlayers(helper, "readyfive-" + feature);
        var a = actors.first; var b = actors.second;
        var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
        boolean enabled = CoopMovesConfig.get().enableHighFive;
        Runnable close = () -> { CoopMovesConfig.get().enableHighFive = enabled; lookup.put(b.getUUID(), b); actors.close(); };
        try {
            a.setOnGround(true); b.setOnGround(true);
            PoseNetworking.poseStates.put(a.getUUID(), PoseState.GRAB_READY);
            PoseNetworking.poseStates.put(b.getUUID(), PoseState.GRAB_READY);
            if (feature.equals("hand_ack")) {
                PoseNetworking.poseStates.put(a.getUUID(), PoseState.NONE);
                GameTestPlatform.receive(a, new HighFiveHandler.HighFiveRequestPayload());
                helper.runAfterDelay(3, () -> {
                    try {
                        check(helper, TestPackets.received(a.getUUID(), HighFiveHandler.HandRaisedSyncPayload.class).stream()
                            .anyMatch(packet -> packet.playerId().equals(a.getUUID()) && packet.raised()), "Ordinary high-five handoff fixture did not raise its hand");
                        PoseNetworking.poseStates.put(a.getUUID(), PoseState.GRAB_READY);
                        TestPackets.watch(a.getUUID());
                        GameTestPlatform.receive(a, new HighFiveHandler.HighFiveRequestPayload());
                        helper.runAfterDelay(3, () -> {
                            try {
                                check(helper, TestPackets.received(a.getUUID(), HighFiveHandler.HandRaisedSyncPayload.class).stream()
                                    .anyMatch(packet -> packet.playerId().equals(a.getUUID()) && !packet.raised()), "Consumed ready-five H did not acknowledge the ordinary raised hand");
                                check(helper, !HighFiveHandler.isInHighFiveMode(a.getUUID()), "Ready-five retained ordinary server hand-raise ownership");
                                passed(helper, feature);
                            } finally { close.run(); }
                        });
                    } catch (RuntimeException | Error error) { close.run(); throw error; }
                }); return;
            }
            check(helper, ReadyFiveHandler.onHandRaise(a) && ReadyFiveHandler.onHandRaise(b), "Ready-five fixture did not arm");
            if (feature.equals("stale_arm")) PoseNetworking.poseStates.put(a.getUUID(), PoseState.NONE);
            pair(a.level().getServer());
            if (feature.equals("stale_arm")) {
                boolean started = ReadyFiveHandler.isActive(a.getUUID()) || ReadyFiveHandler.isActive(b.getUUID());
                after(helper, 1200, () -> {
                    try { check(helper, !started, "Ready-five paired an actor who left readiness after arming"); passed(helper, feature); }
                    finally { close.run(); }
                }); return;
            }
            check(helper, ReadyFiveHandler.isActive(a.getUUID()) && ReadyFiveHandler.isActive(b.getUUID()), "Production pair did not start");
            if (feature.equals("complete")) {
                after(helper, 1200, () -> {
                    try { completed(helper, actors, 1); passed(helper, feature); }
                    finally { close.run(); }
                }); return;
            }
            if (feature.equals("reentry")) {
                after(helper, 250, () -> {
                    try {
                        PlayerCleanupHandler.cleanup(a);
                        PoseNetworking.poseStates.put(a.getUUID(), PoseState.GRAB_READY);
                        PoseNetworking.poseStates.put(b.getUUID(), PoseState.GRAB_READY);
                        TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID());
                        check(helper, ReadyFiveHandler.onHandRaise(a) && ReadyFiveHandler.onHandRaise(b), "Interrupted pair could not re-arm");
                        pair(a.level().getServer());
                        boolean restarted = ReadyFiveHandler.isActive(a.getUUID()) && ReadyFiveHandler.isActive(b.getUUID());
                        after(helper, 500, () -> {
                            try {
                                check(helper, restarted, "Interrupted ready-five stranded the old partner and blocked re-entry");
                                check(helper, ReadyFiveHandler.isActive(a.getUUID()) && ReadyFiveHandler.isActive(b.getUUID()), "Old finish retired a replacement ready-five");
                                check(helper, impacts(a) == 1 && impacts(b) == 1, "Old impact leaked into replacement ready-five");
                                after(helper, 500, () -> {
                                    try { completed(helper, actors, 1); passed(helper, feature); }
                                    finally { close.run(); }
                                });
                            } catch (RuntimeException | Error error) { close.run(); throw error; }
                        });
                    } catch (RuntimeException | Error error) { close.run(); throw error; }
                }); return;
            }
            switch (feature) {
                case "cleanup" -> PlayerCleanupHandler.cleanup(a);
                case "pose_cancel" -> PoseNetworking.poseStates.put(a.getUUID(), PoseState.NONE);
                case "replacement_visual" -> PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                case "missing_player" -> lookup.remove(b.getUUID());
                case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "readyfive-replacement", b.getUUID()));
                case "dimension_identity" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                    b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "readyfive-other-world", b.getUUID()));
                case "dead" -> b.setHealth(0);
                case "spectator" -> b.setGameMode(GameType.SPECTATOR);
                case "mount" -> check(helper, b.startRiding(a, true, true), "Could not create native mount interruption");
                case "runtime_disable" -> CoopMovesConfig.get().enableHighFive = false;
                default -> throw new IllegalArgumentException(feature);
            }
            var firstPosition = a.position(); var secondPosition = b.position();
            TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID());
            after(helper, 1200, () -> {
                try {
                    check(helper, !ReadyFiveHandler.isActive(a.getUUID()) && !ReadyFiveHandler.isActive(b.getUUID()), "Invalid ready-five retained a participant");
                    check(helper, impacts(a) == 0 && impacts(b) == 0, "Cancelled ready-five emitted a delayed impact: " + feature);
                    check(helper, a.position().equals(firstPosition) && b.position().equals(secondPosition), "Cancelled ready-five applied delayed repositioning: " + feature);
                    if (feature.equals("cleanup") || feature.equals("pose_cancel"))
                        check(helper, PoseNetworking.poseStates.getOrDefault(a.getUUID(), PoseState.NONE) == PoseState.NONE, "Cancelled ready-five resurrected readiness");
                    if (feature.equals("replacement_visual")) check(helper, TestPackets.received(a.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
                        .noneMatch(packet -> packet.playerId().equals(a.getUUID()) && packet.animStateOrdinal() == AnimState.NONE.ordinal()), "Old ready-five cleared a replacement visual");
                    if (feature.equals("mount")) check(helper, b.getVehicle() == a, "Ready-five cancellation destroyed the replacement mount");
                    passed(helper, feature);
                } finally { close.run(); }
            });
        } catch (RuntimeException | Error error) { close.run(); throw error; }
    }
    private static int impacts(net.minecraft.server.level.ServerPlayer player) {
        return TestPackets.received(player.getUUID(), ReadyFiveHandler.ReadyFiveImpactPayload.class).size();
    }
    private static void completed(GameTestHelper helper, TestPlayers actors, int count) {
        for (var player : List.of(actors.first, actors.second)) {
            check(helper, !ReadyFiveHandler.isActive(player.getUUID()), "Completed ready-five remained active");
            check(helper, PoseNetworking.poseStates.get(player.getUUID()) == PoseState.GRAB_READY, "Completed ready-five lost readiness");
            check(helper, impacts(player) == count, "Completed ready-five did not emit exactly one native impact per round");
        }
    }
    private static void pair(MinecraftServer server) {
        try { var method = ReadyFiveHandler.class.getDeclaredMethod("tryPair", MinecraftServer.class); method.setAccessible(true); method.invoke(null, server); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for actual ready-five cue retirement")).thenExecute(action);
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Ready Five Audit] " + feature + " passed"); helper.succeed(); }
    private ReadyFiveTests() {}
}
