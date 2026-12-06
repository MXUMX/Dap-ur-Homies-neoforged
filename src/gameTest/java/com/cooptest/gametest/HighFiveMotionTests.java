package com.cooptest.gametest;

import com.cooptest.GrabMechanic;
import com.cooptest.HighFiveHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Actual registered tick records independently seeded locomotion and impulse fixtures. */
final class HighFiveMotionTests {
    static final List<String> CASES = List.of("walking", "stationary", "mounted");

    static void run(GameTestHelper helper, String feature) {
        var actors = new TestPlayers(helper, "highfive-motion");
        try {
            var subject = actors.first;
            double expected = 14;
            actors.first.setKnownMovement(new Vec3(.7, 0, 0));
            actors.first.setDeltaMovement(Vec3.ZERO);
            if (feature.equals("stationary")) {
                subject.setKnownMovement(Vec3.ZERO);
                subject.setDeltaMovement(1, 0, 0);
                expected = 0;
            } else if (feature.equals("mounted")) {
                PoseNetworking.poseStates.put(subject.getUUID(), PoseState.GRAB_READY);
                check(helper, GrabMechanic.tryGrab(subject, actors.second), "Could not create native rider delegation fixture");
                actors.second.setKnownMovement(new Vec3(.9, 0, 0));
                actors.second.setDeltaMovement(Vec3.ZERO);
                subject = actors.second;
            } else if (!feature.equals("walking")) throw new IllegalArgumentException(feature);
            final var measured = subject;
            final double required = expected;
            helper.runAfterDelay(3, () -> {
                try {
                    var history = HighFiveHandler.speedHistory.get(measured.getUUID());
                    check(helper, history != null && !history.isEmpty(), "Actual high-five tick did not record the fixture player");
                    check(helper, Math.abs(history.getLast() - required) < .0001,
                        "High-five speed used impulse instead of known locomotion: actual=" + history.getLast() + ", expected=" + required);
                    System.out.println("[High Five Motion Audit] " + feature + " passed; native tick, independent known movement/impulse fixture");
                    helper.succeed();
                } finally { actors.close(); }
            });
        } catch (RuntimeException | Error error) { actors.close(); throw error; }
    }
    private HighFiveMotionTests() {}
}
