package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.NormalFacingDapHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Seeded stage clocks exercise the actual loop/ending logic; these are not live input timing tests. */
final class NormalFacingBoundaryTests {
    static final List<String> CASES = List.of("impact", "no_hold", "hold_loop", "hold_release", "charge_reentry",
        "newer_freeze", "reentry", "colocated", "duplicate_cleanup");
    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> {
            try (var actors = new TestPlayers(helper, "normal-boundary-" + feature)) {
                var a = actors.first; var b = actors.second;
                if (feature.equals("colocated")) b.setPos(a.position());
                NormalFacingDapHandler.start(a, b);
                Object session = session(a.getUUID());
                check(helper, session != null, "Normal boundary fixture did not start");
                switch (feature) {
                    case "impact" -> {
                        age(session, "startMs", 380); tick(a);
                        check(helper, impacts(a) == 0, "Normal impact fired before its 420ms boundary");
                        age(session, "startMs", 470); tick(a); tick(a);
                        check(helper, impacts(a) == 1 && impacts(b) == 1, "Normal impact did not fire once for both roles");
                    }
                    case "no_hold" -> {
                        age(session, "startMs", 2200); tick(a);
                        check(helper, stage(session).equals("CANCELLING") && ChargedDapHandler.isPerfectDapFrozen(a.getUUID()),
                            "Normal unheld hit did not retain the original cancellation interval");
                        age(session, "stageStartMs", 250); tick(a);
                        released(helper, a, b);
                    }
                    case "hold_loop", "hold_release" -> {
                        age(session, "startMs", 2200);
                        GameTestPlatform.receive(a, new NormalFacingDapHandler.DapLoopHoldPayload());
                        GameTestPlatform.receive(b, new NormalFacingDapHandler.DapLoopHoldPayload());
                        tick(a);
                        check(helper, NormalFacingDapHandler.isHolding(a.getUUID()) && animation(a) == AnimState.DAP_LOOP.ordinal()
                            && animation(b) == AnimState.DAP_LOOP.ordinal(), "Both held inputs did not enter the normal loop");
                        if (feature.equals("hold_loop")) {
                            age(session, "stageStartMs", 5000);
                            NormalFacingDapHandler.onLoopHold(a); NormalFacingDapHandler.onLoopHold(b); tick(a);
                            invoke(ClassFor.timeline(), "tick", new Class<?>[]{MinecraftServer.class}, a.level().getServer());
                            check(helper, NormalFacingDapHandler.isHolding(a.getUUID()) && ChargedDapHandler.isPerfectDapFrozen(a.getUUID())
                                && freezes(a, false) == 0 && sessions(a, false) == 0, "Persistent hold lost its pair owner or movement/session lock");
                        } else {
                            age(session, "holdA", 1000); age(session, "holdB", 1000); age(session, "stageStartMs", 300); tick(a);
                            check(helper, stage(session).equals("ENDING") && animation(a) == AnimState.DAP_HOLD_END_NEW.ordinal()
                                && animation(b) == AnimState.DAP_HOLD_END_NEW.ordinal() && freezes(a, false) == 1 && sessions(a, false) == 1,
                                "Released normal loop did not unlock both clients with the original end animation");
                            age(session, "stageStartMs", 800); tick(a);
                            check(helper, NormalFacingDapHandler.isActive(a.getUUID()), "Normal end animation retired before 850ms");
                            age(session, "stageStartMs", 900); tick(a); released(helper, a, b);
                        }
                    }
                    case "charge_reentry" -> {
                        GameTestPlatform.receive(a, new ChargedDapHandler.ChargeStartPayload());
                        check(helper, !ChargedDapHandler.isCharging(a.getUUID()) && NormalFacingDapHandler.isActive(a.getUUID())
                            && ChargedDapHandler.isPerfectDapFrozen(a.getUUID()) && freezes(a, false) == 0,
                            "Concurrent charge stole the normal-facing session/freeze");
                    }
                    case "newer_freeze" -> {
                        invoke(ChargedDapHandler.class, "startStage2Extender", new Class<?>[]{ServerPlayer.class, ServerPlayer.class}, a, b);
                        TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID()); tick(a);
                        check(helper, !NormalFacingDapHandler.isActive(a.getUUID()) && ChargedDapHandler.isPerfectDapFrozen(a.getUUID())
                            && ChargedDapHandler.isPerfectDapFrozen(b.getUUID()) && freezes(a, false) == 0 && freezes(b, false) == 0,
                            "Retired normal pair released a newer freeze");
                    }
                    case "reentry" -> {
                        NormalFacingDapHandler.cleanup(b.getUUID());
                        var c = actors.add("normal-next-partner"); c.setPos(b.position());
                        NormalFacingDapHandler.start(a, c);
                        NormalFacingDapHandler.cleanup(b.getUUID()); tick(a);
                        check(helper, NormalFacingDapHandler.isActive(a.getUUID()) && NormalFacingDapHandler.isActive(c.getUUID())
                            && !NormalFacingDapHandler.isActive(b.getUUID()) && freezes(c, false) == 0 && sessions(c, false) == 0,
                            "Old partner cleanup interfered with normal-facing reentry");
                    }
                    case "colocated" -> check(helper, Math.abs(a.position().distanceTo(b.position()) - 1.3) < .001,
                        "Coincident normal-facing actors did not separate to the original 1.3-block distance");
                    case "duplicate_cleanup" -> {
                        NormalFacingDapHandler.cleanup(a.getUUID()); NormalFacingDapHandler.cleanup(b.getUUID()); tick(a);
                        released(helper, a, b);
                    }
                    default -> throw new IllegalArgumentException(feature);
                }
                System.out.println("[Normal Boundary Audit] " + feature + " passed"); helper.succeed();
            }
        });
    }
    private static void released(GameTestHelper helper, ServerPlayer a, ServerPlayer b) {
        for (var player : List.of(a, b)) check(helper, !NormalFacingDapHandler.isActive(player.getUUID())
            && !ChargedDapHandler.isPerfectDapFrozen(player.getUUID()) && freezes(player, false) == 1 && sessions(player, false) == 1,
            "Normal completion did not release each client's freeze/session exactly once");
    }
    private static long impacts(ServerPlayer player) { return TestPackets.received(player.getUUID(), NormalFacingDapHandler.FaceDapShakePayload.class)
        .stream().filter(packet -> packet.amount() == 3 && packet.durationMs() == 80).count(); }
    private static long freezes(ServerPlayer player, boolean frozen) { return TestPackets.received(player.getUUID(), ChargedDapHandler.PerfectDapFreezePayload.class)
        .stream().filter(packet -> packet.frozen() == frozen).count(); }
    private static long sessions(ServerPlayer player, boolean active) { return TestPackets.received(player.getUUID(), NormalFacingDapHandler.FaceDapSessionPayload.class)
        .stream().filter(packet -> packet.active() == active).count(); }
    private static int animation(ServerPlayer player) { return (int)invoke(PoseNetworking.class, "serverAnimation", new Class<?>[]{UUID.class}, player.getUUID()); }
    private static String stage(Object session) {
        try { var field = session.getClass().getDeclaredField("stage"); field.setAccessible(true); return field.get(session).toString(); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static Object session(UUID player) {
        try { var field = NormalFacingDapHandler.class.getDeclaredField("sessions"); field.setAccessible(true); return ((Map<?, ?>)field.get(null)).get(player); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void age(Object session, String name, long millis) {
        try { var field = session.getClass().getDeclaredField(name); field.setAccessible(true); field.setLong(session, System.currentTimeMillis() - millis); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void tick(ServerPlayer player) { invoke(NormalFacingDapHandler.class, "tick", new Class<?>[]{MinecraftServer.class}, player.level().getServer()); }
    private static Object invoke(Class<?> type, String name, Class<?>[] types, Object... args) {
        try { var method = type.getDeclaredMethod(name, types); method.setAccessible(true); return method.invoke(null, args); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static final class ClassFor {
        static Class<?> timeline() {
            try { return Class.forName("com.cooptest.DapImpactTimeline"); }
            catch (ClassNotFoundException exception) { throw new IllegalStateException(exception); }
        }
    }
    private NormalFacingBoundaryTests() {}
}
