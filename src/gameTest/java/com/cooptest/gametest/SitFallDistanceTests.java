package com.cooptest.gametest;

import com.cooptest.SitHandler;
import com.cooptest.platform.ServerLivingEntityEvents;
import com.cooptest.platform.ServerTickEvents;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Seeded fall debt at native command/tick boundaries; the timed lift is covered by SitInputAudit. */
final class SitFallDistanceTests {
    static final List<String> CASES = List.of("entry", "maintenance", "toggle", "ordinary_control");

    static void run(GameTestHelper helper, String feature) {
        try (var actors = new TestPlayers(helper, "sit-fall")) {
            var player = actors.first;
            player.setGameMode(GameType.SURVIVAL);
            player.setHealth(20);
            var server = player.level().getServer();
            var commands = server.getCommands().getDispatcher();
            double originalY = player.getY();
            if (feature.equals("ordinary_control")) {
                player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                check(helper, player.connection.hasClientLoaded(), "Fall-damage control did not complete vanilla client loading");
                player.fallDistance = 12;
                for (var listener : ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
                check(helper, player.fallDistance == 12, "Sit maintenance cleared an ordinary player's fall debt");
                var source = player.level().damageSources().fall();
                check(helper, ServerLivingEntityEvents.ALLOW_DAMAGE.listeners().stream().allMatch(l -> l.allowDamage(player, source, 4)),
                    "Sit introduced ordinary fall immunity");
                player.hurt(source, 4);
                check(helper, player.getHealth() == 16, "Standing player no longer takes normal fall damage");
            } else {
                player.fallDistance = 12;
                commands.execute("sit", player.createCommandSourceStack());
                if (feature.equals("maintenance")) {
                    player.fallDistance = 12;
                    player.setPos(player.getX(), originalY - .7, player.getZ());
                    for (var listener : ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
                } else if (feature.equals("toggle")) {
                    player.fallDistance = 12;
                    commands.execute("sit", player.createCommandSourceStack());
                }
                check(helper, player.fallDistance == 0, "Scripted sit boundary retained accumulated fall distance: " + feature);
                check(helper, player.getY() == originalY - (feature.equals("toggle") ? 0 : .5), "Sit changed its original height contract");
                check(helper, SitHandler.isSitting(player.getUUID()) != feature.equals("toggle"), "Wrong sit ownership after command/tick");
                check(helper, !player.isInvulnerable() && player.getHealth() == 20, "Sit used immunity or changed health");
            }
            helper.succeed();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException(e); }
    }

    private SitFallDistanceTests() {}
}
