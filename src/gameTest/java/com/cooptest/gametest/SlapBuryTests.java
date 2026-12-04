package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.platform.PlayerBlockBreakEvents;
import com.cooptest.platform.ServerLivingEntityEvents;
import com.cooptest.slap.SlapBuryHandler;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class SlapBuryTests {
    static final List<String> CASES = List.of("ground", "movement", "jump", "mining", "timeout", "cleanup", "targets", "disabled");

    static void run(GameTestHelper helper, String feature) {
        var world = helper.getLevel();
        var server = world.getServer();
        var victim = CoopMovesGameTests.testPlayer(world, "buried-player");
        var miner = CoopMovesGameTests.testPlayer(world, "buried-rescuer");
        var players = CoopMovesGameTests.testPlayers(server);
        players.put(victim.getUUID(), victim);
        players.put(miner.getUUID(), miner);
        var ground = helper.absolutePos(new BlockPos(1, 3, 1));
        var state = world.getBlockState(ground);
        var under = world.getBlockState(ground.below());
        boolean enabled = CoopMovesConfig.get().enableSlap;
        CoopMovesConfig.get().enableSlap = true;
        world.setBlock(ground, Blocks.STONE.defaultBlockState(), 3);
        world.setBlock(ground.below(), Blocks.STONE.defaultBlockState(), 3);
        victim.setPos(Vec3.atBottomCenterOf(ground.above()));
        miner.setPos(victim.position().add(1, 0, 0));
        try {
            switch (feature) {
                case "ground" -> {
                    world.setBlock(ground.below(), Blocks.AIR.defaultBlockState(), 3);
                    SlapBuryHandler.bury(victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Buried without two solid support blocks");
                    world.setBlock(ground.below(), Blocks.STONE.defaultBlockState(), 3);
                    victim.setDeltaMovement(1, 1, 1);
                    SlapBuryHandler.bury(victim);
                    check(helper, SlapBuryHandler.isBuried(victim.getUUID()) && victim.getY() == ground.getY(), "Valid slap did not pin the victim inside ground");
                    check(helper, victim.getDeltaMovement().equals(Vec3.ZERO), "Bury retained motion");
                    Object original = buried().get(victim.getUUID());
                    SlapBuryHandler.bury(victim);
                    check(helper, original == buried().get(victim.getUUID()), "Repeated bury reset the escape timer");
                }
                case "movement" -> {
                    SlapBuryHandler.bury(victim);
                    victim.setPos(victim.position().add(2, 1, 2));
                    tick(server);
                    check(helper, victim.position().distanceTo(Vec3.atBottomCenterOf(ground)) < .001, "Buried victim drifted out of pin");
                    check(helper, ServerLivingEntityEvents.ALLOW_DAMAGE.listeners().stream()
                        .anyMatch(listener -> !listener.allowDamage(victim, world.damageSources().inWall(), 1)), "Buried victim is not protected from suffocation");
                    check(helper, ServerLivingEntityEvents.ALLOW_DAMAGE.listeners().stream()
                        .allMatch(listener -> listener.allowDamage(victim, world.damageSources().generic(), 1)), "Bury incorrectly grants general invulnerability");
                }
                case "jump" -> {
                    SlapBuryHandler.bury(victim);
                    call("jump", new Class<?>[]{ServerPlayer.class}, victim);
                    check(helper, SlapBuryHandler.isBuried(victim.getUUID()), "Early jump escaped the two-second hold");
                    age(victim, 2100);
                    call("jump", new Class<?>[]{ServerPlayer.class}, victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()) && victim.getY() == ground.getY() + 1
                        && victim.getDeltaMovement().y == .45, "Mature jump did not pop the victim out");
                    double y = victim.getY();
                    call("jump", new Class<?>[]{ServerPlayer.class}, victim);
                    check(helper, victim.getY() == y, "Stray jump packet moved an unburied player");
                }
                case "mining" -> {
                    SlapBuryHandler.bury(victim);
                    check(helper, !victim.gameMode.destroyBlock(ground) && SlapBuryHandler.isBuried(victim.getUUID()), "Victim mined own block during the stuck timer");
                    PlayerBlockBreakEvents.Before deny = (level, player, pos, block, entity) -> !pos.equals(ground);
                    PlayerBlockBreakEvents.BEFORE.register(deny);
                    try {
                        check(helper, !miner.gameMode.destroyBlock(ground) && SlapBuryHandler.isBuried(victim.getUUID()), "Canceled break released the victim");
                    } finally { PlayerBlockBreakEvents.BEFORE.listeners().remove(deny); }
                    miner.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
                    check(helper, miner.gameMode.destroyBlock(ground), "Creative rescuer could not mine the block");
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Successful creative break did not fire the shared AFTER hook");
                    world.setBlock(ground, Blocks.STONE.defaultBlockState(), 3);
                    victim.setPos(Vec3.atBottomCenterOf(ground.above()));
                    SlapBuryHandler.bury(victim);
                    age(victim, 2100);
                    check(helper, victim.gameMode.destroyBlock(ground) && !SlapBuryHandler.isBuried(victim.getUUID()), "Victim could not mine out after the hold");
                }
                case "timeout" -> {
                    SlapBuryHandler.bury(victim);
                    age(victim, 16000);
                    tick(server);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()) && victim.getY() == ground.getY() + 1, "Maximum buried timer did not release the victim");
                }
                case "cleanup" -> {
                    SlapBuryHandler.bury(victim);
                    PlayerCleanupHandler.cleanup(victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Lifecycle cleanup retained buried state");
                    victim.setPos(Vec3.atBottomCenterOf(ground.above()));
                    SlapBuryHandler.bury(victim);
                    world.setBlock(ground, Blocks.AIR.defaultBlockState(), 3);
                    tick(server);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Externally removed ground retained buried state");
                }
                case "targets" -> {
                    victim.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
                    SlapBuryHandler.bury(victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Spectator was buried");
                    victim.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                    check(helper, victim.startRiding(miner, true, false), "Passenger fixture failed");
                    SlapBuryHandler.bury(victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Passenger was buried instead of preserving the separate crush branch");
                    victim.stopRiding();
                    victim.setHealth(0);
                    SlapBuryHandler.bury(victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Dead player was buried");
                }
                case "disabled" -> {
                    CoopMovesConfig.get().enableSlap = false;
                    SlapBuryHandler.bury(victim);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()), "Disabled slap still buried a player");
                    CoopMovesConfig.get().enableSlap = true;
                    SlapBuryHandler.bury(victim);
                    CoopMovesConfig.get().enableSlap = false;
                    tick(server);
                    check(helper, !SlapBuryHandler.isBuried(victim.getUUID()) && victim.getY() == ground.getY() + 1, "Runtime disable left the victim trapped");
                }
                default -> throw new IllegalArgumentException(feature);
            }
            System.out.println("[Slap Bury Audit] " + feature + " passed");
            helper.succeed();
        } finally {
            CoopMovesConfig.get().enableSlap = enabled;
            for (var player : List.of(victim, miner)) {
                player.stopRiding();
                PlayerCleanupHandler.cleanup(player);
                players.remove(player.getUUID());
            }
            world.setBlock(ground, state, 3);
            world.setBlock(ground.below(), under, 3);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Object> buried() {
        try {
            var field = SlapBuryHandler.class.getDeclaredField("BURIED");
            field.setAccessible(true);
            return (Map<UUID, Object>)field.get(null);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void age(ServerPlayer player, long milliseconds) {
        Object original = buried().get(player.getUUID());
        try {
            var type = original.getClass();
            var parts = type.getRecordComponents();
            Object[] values = new Object[parts.length];
            Class<?>[] types = new Class<?>[parts.length];
            for (int i = 0; i < parts.length; i++) {
                var accessor = parts[i].getAccessor();
                accessor.setAccessible(true);
                types[i] = parts[i].getType();
                values[i] = parts[i].getName().equals("since") ? System.currentTimeMillis() - milliseconds : accessor.invoke(original);
            }
            var constructor = type.getDeclaredConstructor(types);
            constructor.setAccessible(true);
            buried().put(player.getUUID(), constructor.newInstance(values));
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void tick(MinecraftServer server) { call("tick", new Class<?>[]{MinecraftServer.class}, server); }
    private static void call(String name, Class<?>[] signature, Object... arguments) {
        try {
            var method = SlapBuryHandler.class.getDeclaredMethod(name, signature);
            method.setAccessible(true);
            method.invoke(null, arguments);
        } catch (InvocationTargetException exception) { throw new IllegalStateException(exception.getCause()); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private SlapBuryTests() {}
}
