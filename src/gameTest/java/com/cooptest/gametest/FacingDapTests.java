package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DapSessionManager;
import com.cooptest.FacingDapHandler;
import com.cooptest.ModSounds;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Real facing entry, native positioning/transport and wall-clock impact/completion. */
final class FacingDapTests {
    static final List<String> CASES = List.of("complete", "facing_gate", "duplicate_start", "occupied_partner", "approach_clamp",
        "colocated", "cleanup", "reentry", "missing_player", "dead", "spectator", "dimension", "stale_actor",
        "superseded_animation", "newer_freeze", "clean_handoff", "ordinary_handoff", "runtime_disable",
        "invalid_start", "charge_reentry", "mount_cancel");
    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> begin(helper, feature));
    }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "facing-" + feature);
        try {
            var a = actors.first; var b = actors.second;
            if (feature.equals("facing_gate")) {
                a.setYHeadRot(-90); b.setYHeadRot(90);
                check(helper, FacingDapHandler.areFacingEachOther(a, b), "Facing gate rejected eye contact");
                b.setYHeadRot(0);
                check(helper, !FacingDapHandler.areFacingEachOther(a, b), "Facing gate accepted a turned partner");
                b.setYHeadRot(90); a.setXRot(45);
                check(helper, !FacingDapHandler.areFacingEachOther(a, b), "Facing gate ignored vertical look direction");
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("invalid_start")) {
                FacingDapHandler.start(a, a);
                check(helper, !FacingDapHandler.isActive(a.getUUID()), "Facing entry accepted the same actor twice");
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("colocated")) b.setPos(a.position());
            if (feature.equals("clean_handoff")) {
                tier("executeTier3Mid", a, b); tickPositioning(a.level().getServer()); capture(a, b);
            }
            Vec3 midpoint = a.position().add(b.position()).scale(.5);
            FacingDapHandler.start(a, b);
            check(helper, FacingDapHandler.isActive(a.getUUID()) && FacingDapHandler.isActive(b.getUUID())
                && freezes(a, true) == 1 && freezes(b, true) == 1, "Facing entry failed to reserve/freeze both roles");
            if (feature.equals("complete")) {
                after(helper, 4600, () -> {
                    try {
                        check(helper, !FacingDapHandler.isActive(a.getUUID()) && !FacingDapHandler.isActive(b.getUUID()), "Completed facing pair retained its session");
                        for (var p : List.of(a, b)) {
                            check(helper, freezes(p, false) == 1 && impacts(p) == 1, "Facing completion did not deliver one impact and one release per role");
                            check(helper, resets(a, p) == 1, "Facing completion did not reset each role once");
                        }
                        var expected = new ClientboundSoundPacket(Holder.direct(ModSounds.PERFECT_DAP), SoundSource.PLAYERS,
                            midpoint.x, midpoint.y + 1.2, midpoint.z, 1.5f, 1, 0);
                        check(helper, TestPackets.packets(a.getUUID(), ClientboundSoundPacket.class).stream()
                            .filter(p -> p.getSound().value().location().equals(ModSounds.PERFECT_DAP.location())
                                && p.getX() == expected.getX() && p.getZ() == expected.getZ()).count() == 1, "Facing impact sound was not delivered once at its midpoint");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("duplicate_start") || feature.equals("occupied_partner")) {
                var other = feature.equals("occupied_partner") ? actors.add("facing-busy-next") : b;
                FacingDapHandler.start(a, other);
                check(helper, FacingDapHandler.isActive(b.getUUID()) && freezes(a, true) == 1 && freezes(b, true) == 1
                    && (other == b || !FacingDapHandler.isActive(other.getUUID()) && freezes(other, true) == 0),
                    "Repeated/busy facing entry stole or restarted a session");
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("approach_clamp")) {
                age(a, 400); tick(a.level().getServer());
                age(a, 500); tick(a.level().getServer());
                check(helper, Math.abs(a.position().subtract(b.position()).horizontalDistanceSqr() - 1.3 * 1.3) < .001,
                    "Facing approach skipped its final 1.3-block target between ticks");
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("colocated")) {
                check(helper, Math.abs(a.position().distanceTo(b.position()) - 2.5) < .001, "Colocated facing actors did not separate along a valid direction");
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("clean_handoff")) {
                long releasedA = freezes(a, false), releasedB = freezes(b, false);
                after(helper, 1200, () -> {
                    try {
                        check(helper, FacingDapHandler.isActive(a.getUUID()) && ChargedDapHandler.isPerfectDapFrozen(a.getUUID())
                            && ChargedDapHandler.isPerfectDapFrozen(b.getUUID()) && freezes(a, false) == releasedA && freezes(b, false) == releasedB,
                            "Old clean sequence released the newer facing freeze: active=" + FacingDapHandler.isActive(a.getUUID())
                                + ", frozen=" + ChargedDapHandler.isPerfectDapFrozen(a.getUUID()) + "/" + ChargedDapHandler.isPerfectDapFrozen(b.getUUID())
                                + ", releases=" + releasedA + "/" + freezes(a, false));
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("newer_freeze")) {
                invoke(ChargedDapHandler.class, "startStage2Extender", new Class<?>[]{ServerPlayer.class, ServerPlayer.class}, a, b);
                capture(a, b);
                after(helper, 4250, () -> {
                    try {
                        check(helper, ChargedDapHandler.isPerfectDapFrozen(a.getUUID()) && ChargedDapHandler.isPerfectDapFrozen(b.getUUID())
                            && freezes(a, false) == 0 && freezes(b, false) == 0, "Retired facing completion released a newer extender freeze");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("ordinary_handoff")) {
                capture(a, b);
                PoseNetworking.broadcastAnimState(a, AnimState.DAP_HIT_BAD.ordinal());
                PoseNetworking.broadcastAnimState(b, AnimState.DAP_HIT_BAD.ordinal());
                tier("executeTier1", a, b); tickPositioning(a.level().getServer());
                check(helper, !FacingDapHandler.isActive(a.getUUID()) && !FacingDapHandler.isActive(b.getUUID()), "Ordinary handoff retained the old facing session");
                after(helper, 2200, () -> {
                    try { check(helper, impacts(a) == 0 && freezes(a, false) == 1, "Old facing cues interfered with ordinary handoff"); passed(helper, feature); }
                    finally { actors.close(); }
                }); return;
            }
            if (feature.equals("charge_reentry")) {
                GameTestPlatform.receive(a, new ChargedDapHandler.ChargeStartPayload());
                check(helper, !ChargedDapHandler.isCharging(a.getUUID()) && FacingDapHandler.isActive(a.getUUID()), "Facing player entered a concurrent charge");
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("reentry")) {
                PlayerCleanupHandler.cleanup(b);
                var c = actors.add("facing-new-partner"); c.setPos(b.position());
                FacingDapHandler.start(a, c);
                check(helper, !FacingDapHandler.isActive(b.getUUID()) && FacingDapHandler.isActive(c.getUUID()), "Cleanup prevented facing reentry with a new partner");
                passed(helper, feature); actors.close(); return;
            }
            var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
            switch (feature) {
                case "cleanup" -> PlayerCleanupHandler.cleanup(b);
                case "missing_player" -> lookup.remove(b.getUUID());
                case "dead" -> b.setHealth(0);
                case "spectator" -> b.setGameMode(GameType.SPECTATOR);
                case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "facing-replacement", b.getUUID()));
                case "dimension" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                    b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "facing-dimension", b.getUUID()));
                case "superseded_animation" -> PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                case "mount_cancel" -> check(helper, a.startRiding(b, true, true), "Facing fixture could not mount");
                case "runtime_disable" -> {
                    var cfg = CoopMovesConfig.get(); boolean before = cfg.enableDap;
                    try { cfg.enableDap = false; tickOnly(a); } finally { cfg.enableDap = before; }
                }
                default -> throw new IllegalArgumentException(feature);
            }
            tick(a.level().getServer());
            check(helper, !FacingDapHandler.isActive(a.getUUID()) && !FacingDapHandler.isActive(b.getUUID()) && freezes(a, false) == 1,
                "Invalid/cancelled facing pair retained its session or stranded the surviving freeze: " + feature);
            if (feature.equals("superseded_animation")) check(helper, resets(a, a) == 0, "Facing cancellation reset the replacement animation");
            if (feature.equals("mount_cancel")) check(helper, a.getVehicle() == b, "Facing cancellation removed the new mount");
            lookup.put(b.getUUID(), b);
            after(helper, 1200, () -> {
                try { check(helper, impacts(a) == 0 && freezes(a, false) == 1, "Cancelled facing cue ran late: " + feature); passed(helper, feature); }
                finally { actors.close(); }
            });
        } catch (Throwable error) { actors.close(); throw error; }
    }
    private static long freezes(ServerPlayer p, boolean frozen) { return TestPackets.received(p.getUUID(), ChargedDapHandler.PerfectDapFreezePayload.class).stream().filter(v -> v.frozen() == frozen).count(); }
    private static long impacts(ServerPlayer p) { return TestPackets.received(p.getUUID(), ChargedDapHandler.FacingDapImpactPayload.class).size(); }
    private static long resets(ServerPlayer receiver, ServerPlayer target) { return TestPackets.received(receiver.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream().filter(p -> p.playerId().equals(target.getUUID()) && p.animStateOrdinal() == 0).count(); }
    private static void capture(ServerPlayer a, ServerPlayer b) { TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID()); }
    private static void tier(String name, ServerPlayer a, ServerPlayer b) { invoke(ChargedDapHandler.class, name,
        new Class<?>[]{ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class}, a.level(), a.position(), a, b); }
    private static void tick(MinecraftServer server) { invoke(FacingDapHandler.class, "tick", new Class<?>[]{MinecraftServer.class}, server); }
    private static void tickOnly(ServerPlayer player) {
        try {
            var field = FacingDapHandler.class.getDeclaredField("sessions"); field.setAccessible(true);
            Object session = ((Map<?, ?>)field.get(null)).get(player.getUUID());
            var method = FacingDapHandler.class.getDeclaredMethod("tickSession", session.getClass(), MinecraftServer.class);
            method.setAccessible(true); method.invoke(null, session, player.level().getServer());
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void tickPositioning(MinecraftServer server) { invoke(DapSessionManager.class, "tick", new Class<?>[]{MinecraftServer.class}, server); }
    private static void age(ServerPlayer player, long millis) {
        try {
            var field = FacingDapHandler.class.getDeclaredField("sessions"); field.setAccessible(true);
            Object session = ((Map<?, ?>)field.get(null)).get(player.getUUID());
            var start = session.getClass().getDeclaredField("startMs"); start.setAccessible(true); start.setLong(session, System.currentTimeMillis() - millis);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void invoke(Class<?> owner, String name, Class<?>[] types, Object... args) {
        try { var method = owner.getDeclaredMethod(name, types); method.setAccessible(true); method.invoke(null, args); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for actual facing-dap deadline")).thenExecute(action);
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Facing Dap Audit] " + feature + " passed"); helper.succeed(); }
    private FacingDapTests() {}
}
