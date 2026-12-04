package com.cooptest.gametest;

import com.cooptest.DapFlair;
import com.cooptest.PlayerCleanupHandler;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Real flair entry, registered input, wall-clock expiry and captured native outbound payloads. */
final class FlairWindowTests {
    static final List<String> CASES = List.of("tier1", "tier2", "tier3", "tier4", "tier5", "clean", "perfect",
        "run_sprint", "run_perfect", "unpressed", "one_sided", "duplicate", "early", "wrong_button",
        "cleanup", "reentry", "partner_handoff", "stale_actor", "stale_sender", "missing_player", "dead", "spectator", "dimension");

    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> begin(helper, feature));
    }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "flair-" + feature);
        try {
            var a = actors.first; var b = actors.second;
            if (feature.equals("stale_sender")) {
                var replacement = GameTestPlatform.testPlayer(a.level(), "flair-new-sender", a.getUUID());
                var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
                lookup.put(a.getUUID(), replacement);
                try {
                    open(replacement, b, 0, 1, false, false);
                    press(a);
                    check(helper, !pressed(a.getUUID()), "Stale player callback pressed the replacement actor's flair");
                    passed(helper, feature);
                } finally { DapFlair.cleanup(a.getUUID()); lookup.put(a.getUUID(), a); actors.close(); }
                return;
            }
            if (feature.equals("partner_handoff")) {
                open(a, b, 0, 1, false, false);
                var c = actors.add("flair-next-partner");
                open(a, c, 800, 3, false, false);
                check(helper, !DapFlair.hasWindow(b.getUUID()), "Partner handoff retained the abandoned participant's window");
                DapFlair.cleanup(b.getUUID());
                check(helper, DapFlair.hasWindow(a.getUUID()) && DapFlair.hasWindow(c.getUUID()), "Old partner cleanup deleted a replacement window");
                check(helper, closed(b) == 1, "Abandoned partner's prompt was not cleared exactly once");
                after(helper, 750, () -> {
                    try {
                        check(helper, DapFlair.hasWindow(a.getUUID()) && DapFlair.hasWindow(c.getUUID()), "Old pair timeout deleted its replacement");
                        press(a); press(c);
                        afterMaintenance(helper, 650, () -> {
                            try { check(helper, successes(a) == 1 && successes(c) == 1 && successes(b) == 0, "Partner handoff rewards reached the wrong pair"); passed(helper, feature); }
                            finally { actors.close(); }
                        });
                    } catch (Throwable error) { actors.close(); throw error; }
                });
                return;
            }
            if (feature.equals("reentry")) {
                open(a, b, 1000, 1, false, false);
                after(helper, 600, () -> {
                    try {
                        open(a, b, 1000, 3, false, false);
                        after(helper, 900, () -> {
                            try {
                                check(helper, DapFlair.hasWindow(a.getUUID()) && DapFlair.hasWindow(b.getUUID()), "Old deadline consumed a newer flair window");
                                press(a); press(b);
                                afterMaintenance(helper, 650, () -> finish(helper, actors, feature, true));
                            } catch (Throwable error) { actors.close(); throw error; }
                        });
                    } catch (Throwable error) { actors.close(); throw error; }
                });
                return;
            }
            int tier = feature.startsWith("tier") ? Integer.parseInt(feature.substring(4)) : 3;
            long impactDelay = feature.equals("early") ? 500 : 0;
            if (feature.startsWith("run_")) DapFlair.openDapRun(a.level(), a.position(), a, b, 0, feature.equals("run_perfect") ? 3 : 2);
            else open(a, b, impactDelay, tier, feature.equals("clean"), feature.equals("perfect"));
            var arm = TestPackets.received(a.getUUID(), DapFlair.FlairWindowPayload.class).getLast();
            check(helper, arm.open() && arm.tier() == tier && arm.durationMs() == (impactDelay == 0 ? 520 : 840)
                && arm.promptDelayMs() == (impactDelay == 0 ? 0 : 320), "Official flair window timing/tier changed");
            if (feature.equals("wrong_button")) {
                check(helper, !DapFlair.onButtonPress(a, "H"), "Wrong flair button was consumed");
                check(helper, !pressed(a.getUUID()), "Wrong flair button counted");
            } else if (!feature.equals("unpressed")) {
                press(a);
                if (!feature.equals("one_sided")) press(b);
                if (feature.equals("duplicate")) press(a);
            }
            Map<UUID, ServerPlayer> lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
            switch (feature) {
                case "cleanup" -> {
                    PlayerCleanupHandler.cleanup(b);
                    check(helper, closed(a) == 1 && closed(b) == 1, "Lifecycle cleanup did not clear both flair prompts");
                }
                case "missing_player" -> lookup.remove(b.getUUID());
                case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "flair-replacement", b.getUUID()));
                case "dimension" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                    b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "flair-other-world", b.getUUID()));
                case "dead" -> b.setHealth(0);
                case "spectator" -> b.setGameMode(GameType.SPECTATOR);
            }
            boolean success = feature.startsWith("tier") || List.of("clean", "perfect", "run_sprint", "run_perfect").contains(feature);
            afterMaintenance(helper, impactDelay == 0 ? 800 : 1100, () -> {
                // Restore only after the real deadline has passed, before fixture teardown.
                lookup.put(b.getUUID(), b);
                finish(helper, actors, feature, success);
            });
        } catch (Throwable error) { actors.close(); throw error; }
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature, boolean success) {
        try {
            var a = actors.first; var b = actors.second;
            check(helper, !DapFlair.hasWindow(a.getUUID()) && !DapFlair.hasWindow(b.getUUID()), "Expired flair retained participants: " + feature);
            for (var player : List.of(a, b)) {
                var packets = TestPackets.received(player.getUUID(), DapFlair.FlairSuccessPayload.class);
                check(helper, packets.size() == (success ? 1 : 0), "Wrong flair result count: " + feature + "/" + player.getName().getString());
                if (success) {
                    int tier = feature.startsWith("tier") ? Integer.parseInt(feature.substring(4)) : 3;
                    float expected = (float)(.55f * (1.6 + .9 * Math.max(0, tier - 1))) * (feature.equals("clean") ? 1.8f : 1f);
                    check(helper, Math.abs(packets.getFirst().shake() - expected) < .0001 && packets.getFirst().shakeMs() == 200, "Flair shake strength/timing changed");
                }
                if (feature.equals("clean")) {
                    effect(helper, player, MobEffects.REGENERATION, 0, 280);
                    effect(helper, player, MobEffects.RESISTANCE, 0, 160);
                } else if (feature.equals("perfect")) {
                    effect(helper, player, MobEffects.HASTE, 2, 700); effect(helper, player, MobEffects.SPEED, 2, 700);
                    effect(helper, player, MobEffects.STRENGTH, 1, 700);
                } else if (feature.startsWith("run_")) {
                    boolean perfect = feature.equals("run_perfect");
                    var cfg = com.cooptest.CoopMovesConfig.get();
                    int baseAmp = perfect ? 1 : 0;
                    int burstAmp = Math.max(0, cfg.dapRunFlairBurstAmp);
                    int baseTicks = Math.max(1, perfect ? cfg.dapRunFlairPerfectSpeedSec : cfg.dapRunFlairSprintSpeedSec) * 20;
                    int burstTicks = Math.max(1, cfg.dapRunFlairBurstSec) * 20;
                    effect(helper, player, MobEffects.SPEED, Math.max(baseAmp, burstAmp),
                        burstAmp > baseAmp ? burstTicks : burstAmp == baseAmp ? Math.max(baseTicks, burstTicks) : baseTicks);
                } else check(helper, !player.hasEffect(MobEffects.SPEED) && !player.hasEffect(MobEffects.STRENGTH)
                    && !player.hasEffect(MobEffects.REGENERATION), "Unexpected flair reward on " + feature);
            }
            passed(helper, feature);
        } finally { actors.close(); }
    }
    private static void effect(GameTestHelper helper, ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> type, int amp, int ticks) {
        var effect = player.getEffect(type);
        check(helper, effect != null && effect.getAmplifier() == amp && effect.getDuration() == ticks, "Flair reward differs from upstream: " + type);
    }
    private static void open(ServerPlayer a, ServerPlayer b, long impact, int tier, boolean clean, boolean perfect) {
        DapFlair.open(a.level(), a.position(), a, b, impact, tier, clean, perfect);
    }
    private static void press(ServerPlayer player) { GameTestPlatform.receive(player, new DapFlair.FlairPressPayload()); }
    private static long successes(ServerPlayer player) { return TestPackets.received(player.getUUID(), DapFlair.FlairSuccessPayload.class).size(); }
    private static long closed(ServerPlayer player) { return TestPackets.received(player.getUUID(), DapFlair.FlairWindowPayload.class).stream().filter(p -> !p.open()).count(); }
    private static boolean pressed(UUID player) {
        try {
            var field = DapFlair.class.getDeclaredField("windows"); field.setAccessible(true);
            Object window = ((Map<?, ?>)field.get(null)).get(player);
            var hit = window.getClass().getDeclaredField("pressedA"); hit.setAccessible(true); return hit.getBoolean(window);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for real flair deadline")).thenExecute(action);
    }
    private static void afterMaintenance(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for real flair deadline"))
            .thenIdle(1).thenExecute(action);
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Flair Window Audit] " + feature + " passed"); helper.succeed(); }
    private FlairWindowTests() {}
}
