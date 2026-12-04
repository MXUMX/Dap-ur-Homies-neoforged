package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.DapSessionManager;
import com.cooptest.FacingDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Non-facing perfect entry through the production tier selector, not a fabricated animation. */
final class PerfectDapTests {
    static final List<String> CASES = List.of("complete", "cleanup", "position_cancel", "reentry", "charge_rejected",
        "newer_freeze", "superseded_animation", "missing_player", "dead", "spectator", "dimension", "stale_actor",
        "mount_cancel", "facing_control");
    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "perfect-" + feature);
        var a = actors.first; var b = actors.second;
        var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
        try {
            if (feature.equals("reentry")) {
                long before = System.nanoTime();
                TestPackets.observe(a.getUUID(), packet -> {
                    if (!(packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom)) return;
                    long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - before);
                    if (custom.payload() instanceof ChargedDapHandler.PerfectDapImpactFramePayload)
                        System.out.println("[Perfect Reentry Timing] Impact after " + elapsed + "ms");
                    String event = custom.payload() instanceof ChargedDapHandler.PerfectDapFreezePayload freeze ? "freeze=" + freeze.frozen()
                        : custom.payload() instanceof PoseNetworking.AnimStateSyncPayload anim && (anim.playerId().equals(a.getUUID()) || anim.playerId().equals(b.getUUID()))
                            ? "animation=" + anim.animStateOrdinal() : null;
                    if (event != null) {
                        String stack = StackWalker.getInstance().walk(frames -> frames.filter(frame -> frame.getClassName().startsWith("com.cooptest."))
                            .limit(12).map(frame -> frame.getClassName() + "." + frame.getMethodName()).collect(java.util.stream.Collectors.joining(" -> ")));
                        System.out.println("[Perfect Reentry Trace] " + elapsed + "ms " + event + "; enableDap=" + com.cooptest.CoopMovesConfig.get().enableDap
                            + "; alive=" + a.isAlive() + "/" + b.isAlive() + "; serverAnim=" + animation(a) + "/" + animation(b) + "; " + stack);
                    }
                });
            }
            if (feature.equals("facing_control")) {
                a.setYRot(-90); a.setYHeadRot(-90); b.setYRot(90); b.setYHeadRot(90);
                select(a, b);
                check(helper, FacingDapHandler.isActive(a.getUUID()) && FacingDapHandler.isActive(b.getUUID()),
                    "Facing perfect entry stopped selecting its original branch");
                passed(helper, feature); actors.close(); return;
            }
            start(helper, a, b, !feature.equals("position_cancel"));
            if (feature.equals("complete") || feature.equals("charge_rejected")) {
                if (feature.equals("charge_rejected")) {
                    GameTestPlatform.receive(a, new ChargedDapHandler.ChargeStartPayload());
                    check(helper, !ChargedDapHandler.isCharging(a.getUUID()) && frozen(a) && frozen(b),
                        "Perfect blocking window accepted a charge or lost its freeze");
                }
                after(helper, 1850, () -> {
                    try {
                        check(helper, impacts(a) == 2 && impacts(b) == 2, "Original perfect impact cues did not each arrive once: " + impacts(a) + "/" + impacts(b));
                        check(helper, sparks(a) == 1 && sparks(b) == 1, "Normal perfect sparks did not arrive once");
                        check(helper, !frozen(a) && !frozen(b) && !ChargedDapHandler.isInBlockingAnimation(a.getUUID())
                            && !ChargedDapHandler.isInBlockingAnimation(b.getUUID()), "Completed perfect dap retained a freeze/block");
                        check(helper, !DapSessionManager.isInSession(a.getUUID()) && !DapSessionManager.isInSession(b.getUUID()), "Perfect positioning survived completion");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            if (feature.equals("reentry")) start(helper, a, b, true);
            else if (feature.equals("newer_freeze")) {
                invoke("startStage2Extender", new Class<?>[]{ServerPlayer.class, ServerPlayer.class}, a, b);
            } else switch (feature) {
                case "cleanup", "position_cancel" -> PlayerCleanupHandler.cleanup(b);
                case "superseded_animation" -> {
                    PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                    PoseNetworking.broadcastAnimState(b, AnimState.SHIELD.ordinal());
                }
                case "missing_player" -> lookup.remove(b.getUUID());
                case "dead" -> b.setHealth(0);
                case "spectator" -> b.setGameMode(GameType.SPECTATOR);
                case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "perfect-replacement", b.getUUID()));
                case "dimension" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                    b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "perfect-other-world", b.getUUID()));
                case "mount_cancel" -> check(helper, a.startRiding(b, true, true), "Perfect fixture could not mount");
                default -> throw new IllegalArgumentException(feature);
            }
            TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID());
            after(helper, feature.equals("newer_freeze") ? 1100 : 650, () -> {
                try {
                    if (feature.equals("reentry")) {
                        check(helper, impacts(a) == 2 && impacts(b) == 2, "Retired perfect entry delivered impacts into its replacement: " + impacts(a) + "/" + impacts(b));
                        check(helper, sparks(a) == 1 && sparks(b) == 1, "Retired perfect entry delivered replacement sparks");
                    } else {
                        check(helper, impacts(a) == 0 && impacts(b) == 0, "Interrupted perfect dap delivered retired impact cues: " + feature);
                        check(helper, sparks(a) == 0 && sparks(b) == 0, "Interrupted perfect dap delivered retired sparks: " + feature);
                        if (feature.equals("newer_freeze")) check(helper, frozen(a) && frozen(b), "Retired perfect dap released a newer freeze");
                        else check(helper, !frozen(a) && !frozen(b), "Interrupted perfect pair retained a freeze: " + feature);
                        if (feature.equals("superseded_animation")) check(helper,
                            animation(a) == AnimState.SHIELD.ordinal()
                                && animation(b) == AnimState.SHIELD.ordinal(), "Perfect cancellation reset replacement animations");
                    }
                    passed(helper, feature);
                } finally { lookup.put(b.getUUID(), b); actors.close(); }
            });
        } catch (Throwable error) { lookup.put(b.getUUID(), b); actors.close(); throw error; }
    }
    static void start(GameTestHelper helper, ServerPlayer a, ServerPlayer b, boolean positioned) {
        a.setYRot(0); a.setYHeadRot(0); b.setYRot(0); b.setYHeadRot(0);
        var cfg = com.cooptest.blackflash.BlackFlashConfig.get();
        boolean before = cfg.perfectDapSparks; double chance = cfg.perfectDapSparkChance;
        cfg.perfectDapSparks = true; cfg.perfectDapSparkChance = 1;
        try {
            select(a, b);
            check(helper, !FacingDapHandler.isActive(a.getUUID()), "Non-facing fixture selected facing-perfect instead");
            if (positioned) {
                invoke(DapSessionManager.class, "tick", new Class<?>[]{MinecraftServer.class}, a.level().getServer());
                check(helper, frozen(a) && frozen(b), "Non-facing perfect positioning did not enter its native freeze");
            }
        } finally { cfg.perfectDapSparks = before; cfg.perfectDapSparkChance = chance; }
    }
    private static void select(ServerPlayer a, ServerPlayer b) {
        invoke("executeTier3Great", new Class<?>[]{ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class,
            boolean.class, boolean.class, long.class}, a.level(), a.position().add(b.position()).scale(.5), a, b, true, true, 0L);
    }
    private static int impacts(ServerPlayer p) { return TestPackets.received(p.getUUID(), ChargedDapHandler.PerfectDapImpactFramePayload.class).size(); }
    private static long sparks(ServerPlayer p) {
        return TestPackets.received(p.getUUID(), com.cooptest.blackflash.BlackFlashHandler.BlackFlashPayload.class).stream()
            .filter(packet -> packet.kind() == 2 && Math.hypot(packet.x() - p.getX(), packet.z() - p.getZ()) < 2.5).count();
    }
    private static int animation(ServerPlayer p) {
        try { var method = PoseNetworking.class.getDeclaredMethod("serverAnimation", java.util.UUID.class); method.setAccessible(true); return (int)method.invoke(null, p.getUUID()); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static boolean frozen(ServerPlayer p) { return ChargedDapHandler.isPerfectDapFrozen(p.getUUID()); }
    private static void invoke(String name, Class<?>[] types, Object... args) { invoke(ChargedDapHandler.class, name, types, args); }
    private static void invoke(Class<?> owner, String name, Class<?>[] types, Object... args) {
        try { var method = owner.getDeclaredMethod(name, types); method.setAccessible(true); method.invoke(null, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= deadline, "Waiting for real perfect-dap deadline")).thenIdle(1).thenExecute(action);
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Perfect Dap Audit] " + feature + " passed"); helper.succeed(); }
    private PerfectDapTests() {}
}
