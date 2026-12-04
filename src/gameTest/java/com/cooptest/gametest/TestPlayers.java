package com.cooptest.gametest;

import com.cooptest.PlayerCleanupHandler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Native players in fixture lookup/query lists; no entity-manager spawn or socket. */
final class TestPlayers implements AutoCloseable {
    final ServerPlayer first, second;
    private final ServerLevel level;
    private final List<ServerPlayer> owned = new ArrayList<>();

    TestPlayers(GameTestHelper helper, String prefix) {
        level = helper.getLevel();
        try {
            first = add(prefix + "-first");
            second = add(prefix + "-second");
            var origin = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
            first.setPos(origin.getX(), origin.getY(), origin.getZ());
            second.setPos(origin.getX() + 1.4, origin.getY(), origin.getZ());
            first.setYRot(-90);
            second.setYRot(90);
        } catch (RuntimeException | Error exception) {
            close();
            throw exception;
        }
    }
    ServerPlayer add(String name) {
        var player = CoopMovesGameTests.testPlayer(level, name);
        owned.add(player);
        CoopMovesGameTests.testPlayers(level.getServer()).put(player.getUUID(), player);
        serverPlayers(player).add(player);
        level.players().add(player);
        TestPackets.watch(player.getUUID());
        return player;
    }
    @Override public void close() {
        for (var player : owned) {
            player.stopRiding();
            PlayerCleanupHandler.cleanup(player);
            CoopMovesGameTests.testPlayers(level.getServer()).remove(player.getUUID());
            serverPlayers(player).remove(player);
            level.players().remove(player);
            TestPackets.forget(player.getUUID());
        }
    }
    @SuppressWarnings("unchecked")
    private static List<ServerPlayer> serverPlayers(ServerPlayer player) {
        try {
            // NeoForge exposes an unmodifiable public view of this backing list.
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            field.setAccessible(true);
            return (List<ServerPlayer>)field.get(player.level().getServer().getPlayerList());
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
}
