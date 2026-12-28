package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.HeavenCrater;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Native return-position helper; ordinary impact, command and airborne anchors, plus carved-floor arithmetic. */
final class HeavenReturnTests {
    static final List<String> CASES = List.of("normal_impact", "command_hand", "airborne", "carved_floor");
    @SuppressWarnings("unchecked")
    static void run(GameTestHelper helper, String feature) {
        var cfg = CoopMovesConfig.get(); boolean crater = cfg.heavenCraterEnabled; int depth = cfg.heavenCraterDepth;
        List<Object> jobs = (List<Object>)field("jobs"); var before = new ArrayList<>(jobs);
        var blocks = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        try (var actors = new TestPlayers(helper, "heaven-return")) {
            var a = actors.first; var b = actors.second; var world = a.level();
            var floor = helper.absolutePos(new BlockPos(1, 4, 1)).above(64);
            for (var pos : BlockPos.betweenClosed(floor.offset(-1, 0, -1), floor.offset(1, 0, 1))) {
                blocks.put(pos.immutable(), world.getBlockState(pos)); world.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            }
            double feet = floor.getY() + (feature.equals("airborne") ? 8 : 1);
            a.setPos(floor.getX() - .25, feet, floor.getZ() + .5); b.setPos(floor.getX() + 1.25, feet, floor.getZ() + .5);
            cfg.heavenCraterEnabled = true; cfg.heavenCraterDepth = 2;
            var impact = new Vec3(floor.getX() + .5, feet + (feature.equals("command_hand") ? 1.4 : .5), floor.getZ() + .5);
            var result = HeavenCrater.start(world, impact, a, b, feature.equals("carved_floor"));
            double expected = floor.getY() + 1 - (feature.equals("carved_floor") ? 2 : 0);
            check(helper, result.y == expected && result.x == floor.getX() + .5 && result.z == floor.getZ() + .5,
                "Heaven return followed impact-frame height instead of the participant feet/surface: " + result + " expected Y=" + expected);
            if (!feature.equals("carved_floor")) check(helper, world.getBlockState(BlockPos.containing(result)).isAir()
                && world.getBlockState(BlockPos.containing(result).below()).is(Blocks.GRASS_BLOCK), "No-carve return is not above the intact floor");
            helper.succeed();
        } finally {
            cfg.heavenCraterEnabled = crater; cfg.heavenCraterDepth = depth;
            jobs.removeIf(job -> !before.contains(job));
            blocks.forEach((pos, state) -> helper.getLevel().setBlock(pos, state, 3));
        }
    }
    private static Object field(String name) {
        try { var f = HeavenCrater.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private HeavenReturnTests() {}
}
