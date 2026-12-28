package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.GrabMechanic;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Independent known locomotion and server impulses; natural moving entry has a separate socket control. */
final class DapMotionTests {
    static final List<String> CASES = List.of("walking", "stationary", "known_over_impulse", "mounted");

    static void run(GameTestHelper helper, String feature) {
        try (var actors = new TestPlayers(helper, "dap-motion")) {
            ServerPlayer subject = actors.first;
            Vec3 expected;
            switch (feature) {
                case "walking" -> {
                    expected = new Vec3(.22, 0, 0);
                    subject.setKnownMovement(expected);
                    subject.setDeltaMovement(0, -.0784, 0);
                }
                case "stationary" -> {
                    expected = Vec3.ZERO;
                    subject.setKnownMovement(expected);
                    subject.setDeltaMovement(.6, -.0784, 0);
                }
                case "known_over_impulse" -> {
                    expected = new Vec3(.12, -.04, .08);
                    subject.setKnownMovement(expected);
                    subject.setDeltaMovement(.8, .4, -.3);
                }
                case "mounted" -> {
                    expected = new Vec3(.2, 0, .1);
                    PoseNetworking.poseStates.put(subject.getUUID(), PoseState.GRAB_READY);
                    check(helper, GrabMechanic.tryGrab(subject, actors.second), "Could not create actual grabbed-player vehicle");
                    subject.setKnownMovement(expected);
                    subject.setDeltaMovement(Vec3.ZERO);
                    actors.second.setKnownMovement(new Vec3(.9, .2, -.3));
                    subject = actors.second;
                    check(helper, subject.getKnownMovement().equals(expected), "Vanilla rider did not inherit the carrier's recorded movement");
                }
                default -> throw new IllegalArgumentException(feature);
            }
            var method = ChargedDapHandler.class.getDeclaredMethod("getEffectiveVelocity", ServerPlayer.class);
            method.setAccessible(true);
            Vec3 actual = (Vec3)method.invoke(null, subject);
            check(helper, actual.equals(expected), "Dap speed used impulse velocity instead of recorded locomotion: actual=" + actual + ", expected=" + expected);
            System.out.println("[Dap Motion Audit] " + feature + " passed; independent locomotion/impulse fixture");
            helper.succeed();
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private DapMotionTests() {}
}
