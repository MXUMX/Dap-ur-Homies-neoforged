package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.DapFlair;
import com.cooptest.DapSession;
import com.cooptest.DapSessionManager;
import com.cooptest.ModSounds;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Actual clean-tier entry, native ticks/deadlines, freeze leases and captured transport. */
final class CleanDapTests {
    static final List<String> CASES = List.of("complete", "fallback", "position_cancel", "delayed_position",
        "cleanup", "reentry", "partner_handoff", "ordinary_handoff", "missing_player", "dead", "spectator",
        "dimension", "stale_actor", "superseded_animation", "newer_freeze", "flair_handoff", "extender_control");
    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> begin(helper, feature));
    }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "clean-" + feature);
        try {
            var a = actors.first; var b = actors.second;
            if (feature.equals("extender_control")) {
                extender(a, b);
                after(helper, 5000, () -> {
                    try {
                        check(helper, !frozen(a) && !frozen(b) && ChargedDapHandler.isInComboCooldown(a.getUUID())
                            && ChargedDapHandler.isInComboCooldown(b.getUUID()), "Extender control changed unfreeze/cooldown behavior");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("fallback")) DapSessionManager.createSession(a, b, 1.4, DapSession.DapType.NORMAL_DAP);
            if (feature.equals("position_cancel") || feature.equals("delayed_position")) b.setPos(a.getX() + 10, a.getY(), a.getZ());
            start(a, b, !feature.equals("position_cancel") && !feature.equals("delayed_position"));
            if (feature.equals("position_cancel")) {
                PlayerCleanupHandler.cleanup(b);
                after(helper, 1200, () -> finish(helper, actors, feature, false)); return;
            }
            if (feature.equals("delayed_position")) {
                Vec3 effectPos = a.position();
                check(helper, !frozen(a) && !frozen(b), "Clean freeze began before positioning finished");
                var session = DapSessionManager.getSession(a.getUUID());
                session.tick(a.level().getServer());
                check(helper, shakes(a) == 0 && !frozen(a), "Clean impact ran before positioning completed");
                for (int i = 0; i < 100; i++) session.tick(a.level().getServer());
                check(helper, frozen(a) && frozen(b), "Positioned clean pair did not freeze");
                after(helper, 1200, () -> finish(helper, actors, feature, true, effectPos)); return;
            }
            check(helper, frozen(a) && frozen(b), "Clean entry did not freeze both players");
            if (feature.equals("reentry")) {
                after(helper, 500, () -> {
                    try {
                        Vec3 effectPos = a.position();
                        start(a, b, true); capture(a, b);
                        after(helper, 600, () -> {
                            try {
                                check(helper, frozen(a) && frozen(b) && releases(a) == 0 && releases(b) == 0,
                                    "Old clean deadline released its replacement freeze");
                                after(helper, 650, () -> finish(helper, actors, feature, true, effectPos));
                            } catch (Throwable error) { actors.close(); throw error; }
                        });
                    } catch (Throwable error) { actors.close(); throw error; }
                }); return;
            }
            if (feature.equals("partner_handoff")) {
                capture(a, b);
                var c = actors.add("clean-next"); c.setPos(b.position());
                start(a, c, true);
                check(helper, !frozen(b) && releases(b) == 1, "Old clean partner remained frozen after handoff");
                after(helper, 1200, () -> {
                    try {
                        check(helper, !frozen(a) && !frozen(c) && shakes(a) == 1 && shakes(c) == 1 && shakes(b) == 0
                            && releases(b) == 1, "Clean handoff delivered stale effects to the abandoned player");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("ordinary_handoff")) {
                capture(a, b);
                PoseNetworking.broadcastAnimState(a, AnimState.DAP_HIT_BAD.ordinal());
                PoseNetworking.broadcastAnimState(b, AnimState.DAP_HIT_BAD.ordinal());
                invoke("executeTier1", new Class<?>[]{ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class}, a.level(), a.position(), a, b);
                tick(a.level().getServer());
                check(helper, !frozen(a) && !frozen(b), "Ordinary dap inherited the previous clean freeze");
                after(helper, 2100, () -> finish(helper, actors, feature, false)); return;
            }
            if (feature.equals("newer_freeze")) {
                extender(a, b); capture(a, b);
                after(helper, 1200, () -> {
                    try {
                        check(helper, frozen(a) && frozen(b) && releases(a) == 0 && releases(b) == 0 && shakes(a) == 0,
                            "Clean callback released or shook a newer extender");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("flair_handoff")) {
                DapFlair.open(a.level(), a.position(), a, b, 1500, 3, false, true);
                PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                PoseNetworking.broadcastAnimState(b, AnimState.SHIELD.ordinal());
                after(helper, 1200, () -> {
                    try {
                        check(helper, DapFlair.hasWindow(a.getUUID()) && DapFlair.hasWindow(b.getUUID()), "Clean cancellation deleted a newer flair window");
                        check(helper, !frozen(a) && !frozen(b) && shakes(a) == 0 && shakes(b) == 0, "Retired clean cues interfered with the newer flair");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("cleanup")) {
                PlayerCleanupHandler.cleanup(b);
                check(helper, !frozen(a) && !frozen(b), "Lifecycle cleanup stranded the clean partner's freeze");
                check(helper, !DapFlair.hasWindow(a.getUUID()) && !DapFlair.hasWindow(b.getUUID()), "Clean cancellation retained its flair");
            }
            if (feature.equals("superseded_animation")) {
                PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                PoseNetworking.broadcastAnimState(b, AnimState.SHIELD.ordinal());
            }
            var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
            switch (feature) {
                case "missing_player" -> lookup.remove(b.getUUID());
                case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "clean-replacement", b.getUUID()));
                case "dimension" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                    b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "clean-other-world", b.getUUID()));
                case "dead" -> b.setHealth(0);
                case "spectator" -> b.setGameMode(GameType.SPECTATOR);
            }
            boolean success = feature.equals("complete") || feature.equals("fallback");
            after(helper, 1200, () -> { lookup.put(b.getUUID(), b); finish(helper, actors, feature, success); });
        } catch (Throwable error) { actors.close(); throw error; }
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature, boolean success) {
        finish(helper, actors, feature, success, Vec3.atLowerCornerOf(helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1))));
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature, boolean success, Vec3 effectPos) {
        try {
            var a = actors.first; var b = actors.second;
            check(helper, !frozen(a) && !frozen(b), "Clean pair remained frozen: " + feature);
            check(helper, shakes(a) == (success ? 1 : 0) && shakes(b) == (success ? 1 : 0), "Wrong clean shake delivery: " + feature);
            if (success) {
                for (var p : List.of(a, b)) check(helper, releases(p) == 1 && !ChargedDapHandler.isInBlockingAnimation(p.getUUID()),
                    "Clean completion did not release input exactly once");
                var expected = new ClientboundSoundPacket(net.minecraft.core.Holder.direct(ModSounds.CLEAN_DAP_2),
                    net.minecraft.sounds.SoundSource.PLAYERS, effectPos.x, effectPos.y, effectPos.z, 1, 1, 0);
                check(helper, TestPackets.packets(a.getUUID(), ClientboundSoundPacket.class).stream()
                    .filter(p -> p.getSound().value().location().equals(ModSounds.CLEAN_DAP_2.location())
                        && p.getX() == expected.getX() && p.getZ() == expected.getZ()).count() == 1, "Clean follow-up sound was not delivered exactly once");
            }
            passed(helper, feature);
        } finally { actors.close(); }
    }
    private static boolean frozen(ServerPlayer p) { return ChargedDapHandler.isPerfectDapFrozen(p.getUUID()); }
    private static long releases(ServerPlayer p) { return TestPackets.received(p.getUUID(), ChargedDapHandler.PerfectDapFreezePayload.class).stream().filter(payload -> !payload.frozen()).count(); }
    private static long shakes(ServerPlayer p) { return TestPackets.received(p.getUUID(), DapFlair.FlairShakePayload.class).stream().filter(payload -> payload.shake() == 1.05f && payload.shakeMs() == 490).count(); }
    private static void capture(ServerPlayer a, ServerPlayer b) { TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID()); }
    private static void start(ServerPlayer a, ServerPlayer b, boolean positioned) {
        invoke("executeTier3Mid", new Class<?>[]{ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class}, a.level(), a.position(), a, b);
        if (positioned) tick(a.level().getServer());
    }
    private static void extender(ServerPlayer a, ServerPlayer b) { invoke("startStage2Extender", new Class<?>[]{ServerPlayer.class, ServerPlayer.class}, a, b); }
    private static void tick(MinecraftServer server) {
        try { var method = DapSessionManager.class.getDeclaredMethod("tick", MinecraftServer.class); method.setAccessible(true); method.invoke(null, server); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void invoke(String name, Class<?>[] types, Object... args) {
        try { var method = ChargedDapHandler.class.getDeclaredMethod(name, types); method.setAccessible(true); method.invoke(null, args); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for real clean-dap deadline")).thenExecute(action);
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Clean Dap Audit] " + feature + " passed"); helper.succeed(); }
    private CleanDapTests() {}
}
