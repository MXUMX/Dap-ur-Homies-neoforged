package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.SlapHandler;
import com.cooptest.StrongSlapHandler;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Public release entry and real delayed effects; fish entry here does not certify the G-key item gate. */
final class OrdinarySlapTests {
    static final List<String> CASES = List.of("weak_complete", "front_complete", "fish_complete", "aerial_complete",
        "weak_cleanup_attacker", "weak_cleanup_victim", "front_cleanup_attacker", "front_cleanup_victim",
        "fish_cleanup_attacker", "fish_cleanup_victim", "aerial_cleanup", "logout_attacker", "logout_victim",
        "missing_attacker", "missing_victim", "stale_attacker", "stale_victim", "dead_attacker", "dead_victim",
        "spectator_during", "dimension_during", "disabled_start", "runtime_disable", "spectator_target", "dead_target",
        "superseded_animation");

    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "ordinary-slap-" + feature);
        var cfg = CoopMovesConfig.get();
        boolean enabled = cfg.enableSlap, smooth = cfg.enableNormalSlapSmoothTp;
        var a = actors.first; var b = actors.second;
        var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
        long entryNanos = System.nanoTime();
        long[] nativeLockNanos = {0}, nativeReleaseNanos = {0};
        boolean traceAerial = feature.equals("aerial_complete") && Boolean.getBoolean("coopmoves.aerialSlapTimingAudit");
        if (feature.equals("aerial_complete")) TestPackets.observe(b.getUUID(), packet -> {
            if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof StrongSlapHandler.LookLockPayload lock) {
                long now = System.nanoTime();
                if (lock.locked()) nativeLockNanos[0] = now; else nativeReleaseNanos[0] = now;
                if (traceAerial) System.out.println("[Aerial Timing Audit] Native look payload; locked=" + lock.locked()
                    + "; entryAgeNs=" + (System.nanoTime() - entryNanos));
                if (traceAerial && lock.locked()) {
                    long stall = Long.getLong("coopmoves.aerialSlapLockStallMs", 0L);
                    if (stall > 0 && stall <= 1000) {
                        System.out.println("[Aerial Timing Audit] Stalling after native look-lock publication; ms=" + stall);
                        long began = System.nanoTime(), deadline = began + TimeUnit.MILLISECONDS.toNanos(stall);
                        long remaining;
                        while ((remaining = deadline - System.nanoTime()) > 0)
                            java.util.concurrent.locks.LockSupport.parkNanos(remaining);
                        System.out.println("[Aerial Timing Audit] Native look-lock stall elapsedNs=" + (System.nanoTime() - began));
                    }
                    if (Boolean.getBoolean("coopmoves.aerialSlapEarlyCleanup")) helper.runAfterDelay(1, () -> {
                        System.out.println("[Aerial Timing Audit] Deliberate early post-impact cleanup control");
                        PlayerCleanupHandler.cleanup(b);
                    });
                }
            }
        });
        try {
            b.setPos(a.getX() + 1, a.getY(), a.getZ());
            a.setGameMode(GameType.SURVIVAL); b.setGameMode(GameType.SURVIVAL);
            a.setYRot(-90); a.setYHeadRot(-90); a.setXRot(0);
            b.setYRot(feature.startsWith("front_") ? 90 : -90); b.setYHeadRot(b.getYRot()); b.setXRot(0);
            a.setOnGround(!feature.startsWith("aerial_"));
            if (feature.startsWith("fish_")) a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD));
            if (feature.equals("spectator_target")) b.setGameMode(GameType.SPECTATOR);
            if (feature.equals("dead_target")) b.setHealth(0);
            if (feature.startsWith("aerial_")) {
                for (int below = 1; below <= 3; below++) helper.getLevel().setBlockAndUpdate(b.blockPosition().below(below), Blocks.STONE.defaultBlockState());
            }
            if (feature.equals("aerial_complete")) {
                boolean loadedBefore = b.connection.hasClientLoaded();
                a.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                b.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                check(helper, b.connection.hasClientLoaded() && b.canHarmPlayer(a)
                    && !b.isInvulnerableTo(b.level(), b.level().damageSources().playerAttack(a)), "Aerial fixture is protected from player damage");
                System.out.println("[Ordinary Slap Audit] Native loaded acknowledgement; loadedBefore=" + loadedBefore
                    + "; loadedAfter=" + b.connection.hasClientLoaded() + "; pvp=" + b.level().isPvpAllowed());
            }
            cfg.enableNormalSlapSmoothTp = false;
            if (feature.equals("disabled_start")) cfg.enableSlap = false;
            boolean started = SlapHandler.checkSlapOnRelease(a, 1000);
            cfg.enableNormalSlapSmoothTp = smooth;
            if (List.of("disabled_start", "spectator_target", "dead_target").contains(feature)) {
                check(helper, !started, "Ordinary slap accepted forbidden entry: " + feature);
                finish(helper, actors, feature); cfg.enableSlap = enabled; return;
            }
            check(helper, started, "Ordinary slap fixture did not start: " + feature);
            if (feature.endsWith("cleanup_attacker") || feature.equals("aerial_cleanup")) PlayerCleanupHandler.cleanup(a);
            if (feature.endsWith("cleanup_victim")) PlayerCleanupHandler.cleanup(b);
            switch (feature) {
                case "logout_attacker" -> GameTestPlatform.logout(a);
                case "logout_victim" -> GameTestPlatform.logout(b);
                case "missing_attacker" -> lookup.remove(a.getUUID());
                case "missing_victim" -> lookup.remove(b.getUUID());
                case "stale_attacker" -> lookup.put(a.getUUID(), GameTestPlatform.testPlayer(a.level(), "new-slap-source", a.getUUID()));
                case "stale_victim" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "new-slap-target", b.getUUID()));
                case "dimension_during" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                    a.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "other-world-target", b.getUUID()));
                case "dead_attacker" -> a.setHealth(0);
                case "dead_victim" -> b.setHealth(0);
                case "spectator_during" -> b.setGameMode(GameType.SPECTATOR);
                case "superseded_animation" -> PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                case "runtime_disable" -> cfg.enableSlap = false;
                default -> { }
            }
            boolean control = feature.endsWith("_complete");
            long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(feature.equals("aerial_complete") ? 6000 : 700);
            // The three-second hold starts at impact, not at attack entry; observe its real completion.
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                feature.equals("aerial_complete") && nativeReleaseNanos[0] != 0 || System.nanoTime() >= until,
                "Waiting for native slap completion")).thenExecute(() -> {
                try {
                    long closes = TestPackets.received(b.getUUID(), SlapHandler.ScreenClosePayload.class).size();
                    if (control) {
                        check(helper, closes == 1, "Completed slap did not close its target screen once: " + feature + "/" + closes);
                        if (feature.equals("front_complete")) check(helper, TestPackets.received(b.getUUID(), SlapHandler.CameraYawFlickPayload.class)
                            .stream().filter(p -> p.playerId().equals(b.getUUID()) && p.yawDelta() == 45).count() == 1, "Front slap yaw reaction missing");
                        else check(helper, TestPackets.received(b.getUUID(), SlapHandler.CameraFlickPayload.class)
                            .stream().filter(p -> p.playerId().equals(b.getUUID()) && p.pitchDelta() == 70).count() == 1, "Slap pitch reaction missing");
                        if (feature.equals("fish_complete")) check(helper, TestPackets.received(b.getUUID(), SlapHandler.FishSlapPayload.class).size() == 1, "Fish effect missing");
                        if (feature.equals("aerial_complete")) {
                            var locks = TestPackets.received(b.getUUID(), StrongSlapHandler.LookLockPayload.class);
                            if (traceAerial) System.out.println("[Aerial Timing Audit] Before impact-aligned completion assertion; entryAgeNs="
                                + (System.nanoTime() - entryNanos) + "; locked=" + locks.stream().filter(p -> p.locked()).count()
                                + "; released=" + locks.stream().filter(p -> !p.locked()).count() + "; remainingNs=" + lookRemaining(b)
                                + "; observedHoldNs=" + (nativeReleaseNanos[0] - nativeLockNanos[0]));
                            check(helper, locks.stream().filter(p -> p.locked()).count() == 1 && locks.stream().filter(p -> !p.locked()).count() == 1,
                                "Aerial slap did not complete its three-second look release");
                            check(helper, nativeLockNanos[0] != 0 && nativeReleaseNanos[0] - nativeLockNanos[0] >= TimeUnit.MILLISECONDS.toNanos(3000),
                                "Aerial look release arrived before its three-second native hold: " + (nativeReleaseNanos[0] - nativeLockNanos[0]));
                            check(helper, b.getHealth() == 10, "Aerial slap damage changed: " + b.getHealth());
                        }
                    } else check(helper, closes == 0, "Retired ordinary slap delivered a stale impact: " + feature);
                    finish(helper, actors, feature);
                } finally {
                    lookup.put(a.getUUID(), a); lookup.put(b.getUUID(), b);
                    cfg.enableSlap = enabled; actors.close();
                }
            });
        } catch (Throwable error) {
            lookup.put(a.getUUID(), a); lookup.put(b.getUUID(), b);
            cfg.enableSlap = enabled; cfg.enableNormalSlapSmoothTp = smooth; actors.close(); throw error;
        }
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature) {
        System.out.println("[Ordinary Slap Audit] " + feature + " passed"); helper.succeed();
        if (List.of("disabled_start", "spectator_target", "dead_target").contains(feature)) actors.close();
    }
    private static long lookRemaining(net.minecraft.server.level.ServerPlayer player) {
        try {
            var field = SlapHandler.class.getDeclaredField("lookReleases"); field.setAccessible(true);
            var release = ((java.util.Map<?, ?>)field.get(null)).get(player.getUUID());
            if (release == null) return Long.MIN_VALUE;
            var deadline = release.getClass().getDeclaredMethod("atNanos"); deadline.setAccessible(true);
            return (long)deadline.invoke(release) - System.nanoTime();
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private OrdinarySlapTests() {}
}
