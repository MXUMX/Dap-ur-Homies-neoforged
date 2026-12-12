package com.cooptest.gametest;

import com.cooptest.GrabMechanic;
import com.cooptest.GroundPoundHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Native throw tracking/ticks; collision, impact height and the timeout boundary are explicit fixtures. */
final class PoundLandingTests {
    static final List<String> CASES = List.of("landing", "ordinary_control", "expired_control", "dive_timeout");
    static void run(GameTestHelper helper, String feature) {
        var actors = new TestPlayers(helper, "pound-landing");
        try {
            for (var player : List.of(actors.first, actors.second)) player.setGameMode(GameType.CREATIVE);
            PoseNetworking.poseStates.put(actors.first.getUUID(), PoseState.GRAB_READY);
            check(helper, GrabMechanic.tryGrab(actors.first, actors.second), "Could not create native throw fixture grab");
            check(helper, GrabMechanic.tryThrow(actors.first, 1), "Could not create native throw fixture launch");
            helper.runAfterDelay(14, () -> {
                try {
                    var player = actors.second;
                    check(helper, GrabMechanic.isPlayerThrown(player.getUUID()), "Native pending throw did not become flight tracking");
                    var above = helper.absolutePos(new net.minecraft.core.BlockPos(1, 16, 1));
                    player.setPos(above.getX(), above.getY(), above.getZ());
                    if (feature.equals("dive_timeout")) {
                        player.setOnGround(false);
                        Object flight = ((Map<?, ?>)field(GrabMechanic.class, "thrownPlayers")).get(player.getUUID());
                        var ticks = flight.getClass().getDeclaredField("ticksFlying"); ticks.setAccessible(true); ticks.setInt(flight, 101);
                        GameTestPlatform.receive(player, new GroundPoundHandler.GroundPoundStartPayload());
                    } else {
                        player.setOnGround(true);
                        if (!feature.equals("ordinary_control")) {
                            var impact = GroundPoundHandler.class.getDeclaredMethod("executeImpact", ServerPlayer.class, double.class);
                            impact.setAccessible(true); impact.invoke(null, player, 10);
                            if (feature.equals("expired_control")) {
                                @SuppressWarnings("unchecked") var ends = (Map<java.util.UUID, Long>)field(GroundPoundHandler.class, "landStunEnd");
                                ends.put(player.getUUID(), System.currentTimeMillis() - 1);
                            }
                        }
                    }
                    helper.runAfterDelay(2, () -> {
                        try {
                            var packets = TestPackets.received(player.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
                                .filter(packet -> packet.playerId().equals(player.getUUID())).toList();
                            int expected = feature.equals("landing") ? AnimState.GROUND_POUND_LAND.ordinal() : feature.equals("dive_timeout") ? AnimState.GROUND_POUND_DIVE.ordinal() : AnimState.NONE.ordinal();
                            check(helper, !packets.isEmpty() && packets.getLast().animStateOrdinal() == expected,
                                "Throw cleanup overwrote the owned pound animation: " + packets);
                            if (feature.equals("dive_timeout")) check(helper, GroundPoundHandler.isDiving(player.getUUID())
                                && PoseNetworking.poseStates.get(player.getUUID()) == PoseState.GRABBED, "Throw timeout cleared the active dive pose");
                            if (feature.equals("landing")) check(helper, PoseNetworking.poseStates.get(player.getUUID()) == PoseState.NONE,
                                "Ground pound did not retire the thrown pose before landing playback");
                            helper.succeed();
                        } finally { actors.close(); }
                    });
                } catch (ReflectiveOperationException exception) { actors.close(); throw new IllegalStateException(exception); }
                catch (RuntimeException | Error error) { actors.close(); throw error; }
            });
        } catch (RuntimeException | Error error) { actors.close(); throw error; }
    }
    private static Object field(Class<?> owner, String name) {
        try { var field = owner.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private PoundLandingTests() {}
}
