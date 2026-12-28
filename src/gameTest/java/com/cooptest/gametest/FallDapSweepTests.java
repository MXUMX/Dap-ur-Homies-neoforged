package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.FallDapHandler;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Native tick/query/packet paths; established fall state and two positions are explicit fixtures. */
final class FallDapSweepTests {
    static final List<String> CASES = List.of("vertical", "diagonal", "endpoint", "side", "corner", "rising", "cleanup_history", "land_history");
    @SuppressWarnings("unchecked")
    static void run(GameTestHelper helper, String feature) {
        try (var actors = new TestPlayers(helper, "fall-dap-sweep")) {
            var a = actors.first; var v = actors.second;
            a.setGameMode(GameType.CREATIVE); v.setGameMode(GameType.CREATIVE);
            var origin = helper.absolutePos(new net.minecraft.core.BlockPos(1, 4, 1));
            double x = origin.getX(), y = origin.getY() + 64, z = origin.getZ();
            v.setPos(x, y, z);
            boolean diagonal = feature.equals("diagonal"), rising = feature.equals("rising");
            double side = feature.equals("side") ? 4 : feature.equals("corner") ? 2.9 : 0;
            a.setPos(x + (diagonal ? -5 : side), y + (rising ? -2 : 10), z + (feature.equals("corner") ? 2.9 : 0));
            a.setOnGround(false);
            Map<UUID, FallDapHandler.FallDapState> states = (Map<UUID, FallDapHandler.FallDapState>)field("fallDapPlayers");
            states.put(a.getUUID(), FallDapHandler.FallDapState.FALLING);
            tick(helper.getLevel().getServer());
            check(helper, !((Map<?, ?>)field("squashedPlayers")).containsKey(v.getUUID()), "Pre-crossing fixture unexpectedly hit the target");
            if (feature.equals("cleanup_history")) FallDapHandler.cleanup(a.getUUID());
            else if (feature.equals("land_history")) {
                ChargedDapHandler.chargeStartTime.put(a.getUUID(), System.currentTimeMillis());
                a.setOnGround(true); tick(helper.getLevel().getServer());
                check(helper, !FallDapHandler.isInFallDapState(a.getUUID()), "Landing did not retire the established fall state");
            }
            states.put(a.getUUID(), FallDapHandler.FallDapState.FALLING);
            a.setOnGround(false);
            a.setPos(x + (diagonal ? 5 : side), y + (rising ? 10 : feature.equals("endpoint") ? 1 : diagonal ? -2 : 0),
                z + (feature.equals("corner") ? 2.9 : 0));
            tick(helper.getLevel().getServer());
            boolean expected = Set.of("vertical", "diagonal", "endpoint").contains(feature);
            check(helper, ((Map<?, ?>)field("squashedPlayers")).containsKey(v.getUUID()) == expected,
                expected ? "Ready falling segment crossed the target band without a squash" : "Fall contact widened its range/direction or reused retired history");
            if (expected) check(helper, TestPackets.received(v.getUUID(), FallDapHandler.SquashAnimPayload.class).stream()
                .filter(p -> p.playerId().equals(v.getUUID())).count() == 1, "Crossing did not emit exactly one native squash payload");
            helper.succeed();
        }
    }
    private static Object field(String name) {
        try { var f = FallDapHandler.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void tick(MinecraftServer server) {
        try { var f = FallDapHandler.class.getDeclaredMethod("tick", MinecraftServer.class); f.setAccessible(true); f.invoke(null, server); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private FallDapSweepTests() {}
}
