package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.GrabMechanic;
import com.cooptest.GroundPoundHandler;
import com.cooptest.MeteorStrikeHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.bros.BrosAbilities;
import com.cooptest.bros.BrosHandler;
import com.cooptest.meme.SpinYeetHandler;
import com.cooptest.platform.EntityActions;
import com.cooptest.platform.MinecraftTypes;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class TerrainProtectionTests {
    static void run(GameTestHelper helper) {
        var world = helper.getLevel();
        var server = world.getServer();
        var a = CoopMovesGameTests.testPlayer(world, "terrain-a");
        var b = CoopMovesGameTests.testPlayer(world, "terrain-b");
        var players = CoopMovesGameTests.testPlayers(server);
        players.put(a.getUUID(), a); players.put(b.getUUID(), b);
        var center = helper.absolutePos(new BlockPos(0, 40, 0));
        var blocks = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, 2, 2))) {
            blocks.add(pos.immutable());
            world.setBlock(pos, Blocks.GLASS.defaultBlockState(), 3);
        }
        a.setPos(Vec3.atBottomCenterOf(center));
        b.setPos(a.position().add(1, 0, 0));
        EntityActions.invulnerable(a, true); EntityActions.invulnerable(b, true);
        boolean original = CoopMovesConfig.get().noGriefMode;
        var mob = MinecraftTypes.HUSK.create(world, EntitySpawnReason.COMMAND);
        mob.setNoAi(true);
        mob.snapTo(a.getX(), a.getY(), a.getZ(), 0, 0);
        EntityActions.invulnerable(mob, true);
        try {
            CoopMovesConfig.get().noGriefMode = true;
            invoke(GroundPoundHandler.class, "executeImpact", new Class<?>[]{ServerPlayer.class, double.class}, a, 20d);
            intact(helper, blocks, "Ground pound");
            invoke(MeteorStrikeHandler.class, "impact", new Class<?>[]{ServerLevel.class, BlockPos.class, ServerPlayer.class}, world, center, a);
            intact(helper, blocks, "Meteor crater and explosions");
            invoke(GrabMechanic.class, "createFireExplosion", new Class<?>[]{ServerPlayer.class}, a);
            intact(helper, blocks, "Thrown fire explosion");

            var dataClass = Class.forName("com.cooptest.GrabMechanic$ThrownPlayerData");
            var constructor = dataClass.getDeclaredConstructor(double.class, boolean.class, Vec3.class);
            constructor.setAccessible(true);
            Object data = constructor.newInstance(a.getY(), true, new Vec3(1, 0, 0));
            a.setDeltaMovement(1, 0, 0);
            invoke(GrabMechanic.class, "checkWallCollision", new Class<?>[]{ServerPlayer.class, dataClass}, a, data);
            invoke(GrabMechanic.class, "spawnFireTrail", new Class<?>[]{ServerPlayer.class, dataClass}, a, data);
            intact(helper, blocks, "Thrown wall collision and fire trail");

            invoke(BrosHandler.class, "start", new Class<?>[]{LivingEntity.class, LivingEntity.class}, a, b);
            var session = map(BrosHandler.class, "byEntity").get(a.getUUID());
            field(session, "rushTicksLeft", 1);
            field(session, "rushDx", 1d);
            field(session, "rushDz", 0d);
            invoke(BrosAbilities.class, "tickRush", new Class<?>[]{MinecraftServer.class, session.getClass()}, server, session);
            intact(helper, blocks, "Bros rush");

            world.addFreshEntity(mob);
            check(helper, world.getEntity(mob.getUUID()) == mob, "Spin Yeet fixture entity did not enter the server level");
            map(SpinYeetHandler.class, "yeetedTicks").put(mob.getUUID(), 100);
            map(SpinYeetHandler.class, "yeetedWorlds").put(mob.getUUID(), world);
            invoke(SpinYeetHandler.class, "onTick", new Class<?>[]{MinecraftServer.class}, server);
            intact(helper, blocks, "Spin Yeet terrain trail");
            CoopMovesConfig.get().noGriefMode = false;
            invoke(SpinYeetHandler.class, "onTick", new Class<?>[]{MinecraftServer.class}, server);
            check(helper, blocks.stream().anyMatch(pos -> world.getBlockState(pos).isAir()),
                    "Spin Yeet terrain test did not exercise its enabled destruction path");
            System.out.println("[Feature Audit] noGriefMode preserved terrain through six attack paths; enabled Spin Yeet still breaks blocks");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        } finally {
            CoopMovesConfig.get().noGriefMode = original;
            try {
                map(SpinYeetHandler.class, "yeetedTicks").remove(mob.getUUID());
                map(SpinYeetHandler.class, "yeetedWorlds").remove(mob.getUUID());
            } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
            mob.discard();
            for (var player : new ServerPlayer[]{a, b}) {
                PlayerCleanupHandler.cleanup(player);
                players.remove(player.getUUID());
            }
            blocks.forEach(pos -> world.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
        }
        helper.succeed();
    }

    private static void intact(GameTestHelper helper, java.util.List<BlockPos> blocks, String path) {
        check(helper, blocks.stream().allMatch(pos -> helper.getLevel().getBlockState(pos).is(Blocks.GLASS)), path + " ignored noGriefMode");
    }
    private static void invoke(Class<?> type, String name, Class<?>[] signature, Object... args) throws ReflectiveOperationException {
        var method = type.getDeclaredMethod(name, signature);
        method.setAccessible(true); method.invoke(null, args);
    }
    private static void field(Object target, String name, Object value) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name);
        field.setAccessible(true); field.set(target, value);
    }
    private static Map<UUID, Object> map(Class<?> type, String name) throws ReflectiveOperationException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true); return (Map<UUID, Object>)field.get(null);
    }
    private TerrainProtectionTests() {}
}
