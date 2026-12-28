package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.SpearStrikeHandler;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Seeded native server entry/target geometry; real input and flight belong to SpearInputAudit. */
final class SpearTests {
    static final List<String> CASES = List.of("items", "custom_matches", "any_item", "defaults", "throw_steer",
        "acknowledged_steer", "hit", "release", "missile", "missile_hit", "ride_window", "pose_off");

    static void run(GameTestHelper helper, String feature) {
        var config = CoopMovesConfig.get();
        boolean enabled = config.enableSpearStrike, any = config.spearAnyItem;
        String matches = config.spearItemMatches;
        Zombie target = null;
        config.enableSpearStrike = true; config.spearAnyItem = false; config.spearItemMatches = "spear,lance,pike,javelin";
        try (var actors = new TestPlayers(helper, "spear-" + feature)) {
            if (List.of("items", "custom_matches", "any_item", "defaults").contains(feature)) {
                if (feature.equals("defaults")) {
                    var fresh = new CoopMovesConfig();
                    var old = new com.google.gson.Gson().fromJson("{\"spearAimRange\":6,\"spearHomingTurn\":0.35}", CoopMovesConfig.class);
                    check(helper, fresh.spearAimRange == 10 && fresh.spearAimConeDeg == 55 && fresh.spearHomingTurn == .65
                        && fresh.spearHomingMinSpeed == 1.3 && fresh.spearHitRadius == 2.2 && !fresh.spearAnyItem, "Modern spear defaults differ");
                    check(helper, old.spearAimRange == 6 && old.spearHomingTurn == .35 && old.spearItemMatches.equals(fresh.spearItemMatches), "Existing saved spear choices were overwritten");
                } else {
                    if (feature.equals("custom_matches")) config.spearItemMatches = "  STICK , ,";
                    if (feature.equals("any_item")) config.spearAnyItem = true;
                    check(helper, !SpearStrikeHandler.isSpear(ItemStack.EMPTY) && !SpearStrikeHandler.isSpear(null), "Empty hands count as a spear");
                    check(helper, SpearStrikeHandler.isSpear(new ItemStack(Items.TRIDENT)), "Trident is not accepted");
                    check(helper, SpearStrikeHandler.isSpear(new ItemStack(Items.STICK)) != feature.equals("items"), "Configured item eligibility differs");
                    if (feature.equals("items")) check(helper, SpearStrikeHandler.isSpear(new ItemStack(Items.WOODEN_SPEAR)), "Native wooden spear is rejected");
                }
                helper.succeed(); return;
            }
            var a = actors.first; var b = actors.second; var server = a.level().getServer();
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
            a.setOnGround(false); a.setXRot(0); a.setDeltaMovement(Vec3.ZERO);
            target = new Zombie(a.level()); target.setNoAi(true); target.setPersistenceRequired();
            if (feature.equals("missile_hit")) { target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100); target.setHealth(100); }
            target.setPos(a.getX() + (feature.endsWith("hit") ? 1.5 : 5), a.getY(), a.getZ());
            check(helper, a.level().addFreshEntity(target), "Spear target is not world-managed");
            if (feature.equals("missile_hit")) a.setXRot((float)-Math.toDegrees(Math.atan2(target.getBoundingBox().getCenter().y - a.getEyeY(), target.getX() - a.getX())));
            b.setGameMode(GameType.SURVIVAL); b.setHealth(20);
            b.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
            PoseNetworking.poseStates.put(a.getUUID(), PoseState.GRABBED);
            if (feature.startsWith("missile")) server.getCommands().getDispatcher().execute("spearmissile on", server.createCommandSourceStack());
            GameTestPlatform.receive(a, new SpearStrikeHandler.SpearHoldPayload(true));
            if (feature.equals("acknowledged_steer")) GameTestPlatform.receive(a, new SpearStrikeHandler.SpearAckPayload(true));
            if (feature.equals("ride_window")) {
                a.startRiding(b, true, true); tick(server); a.stopRiding(); a.setOnGround(false);
                a.setPos(b.getX() - 2, b.getY(), b.getZ());
                PoseNetworking.poseStates.put(a.getUUID(), PoseState.NONE);
            }
            tick(server);
            System.out.println("[Spear Server] " + feature + ": actor=" + a.position() + ", target=" + target.position()
                + ", yaw=" + a.getYRot() + ", pitch=" + a.getXRot() + ", locks=" + TestPackets.received(a.getUUID(), SpearStrikeHandler.SpearLockPayload.class));
            check(helper, TestPackets.received(a.getUUID(), SpearStrikeHandler.SpearPosePayload.class).stream().anyMatch(p -> p.flying()), "Spear pose was not sent to actor");
            check(helper, TestPackets.received(b.getUUID(), SpearStrikeHandler.SpearPosePayload.class).stream().anyMatch(p -> p.flying()), "Spear pose was not sent to observer");
            if (feature.endsWith("hit")) {
                if (feature.equals("missile_hit")) { tick(server); tick(server); }
                check(helper, target.getHealth() < (feature.equals("missile_hit") ? 100 : 20), "Native spear impact did not damage target");
                check(helper, a.getDeltaMovement().y >= config.spearBounce, "Native spear hit did not bounce striker");
                if (feature.equals("missile_hit")) {
                    tick(server); tick(server);
                    try {
                        var states = SpearStrikeHandler.class.getDeclaredField("states"); states.setAccessible(true);
                        Object state = ((java.util.Map<?, ?>)states.get(null)).get(a.getUUID());
                        var chain = state.getClass().getDeclaredField("chain"); chain.setAccessible(true);
                        check(helper, chain.getInt(state) == 0, "Spent missile fell through to an ordinary spear strike");
                    } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
                }
            } else if (feature.equals("release") || feature.equals("pose_off")) {
                if (feature.equals("release")) GameTestPlatform.receive(a, new SpearStrikeHandler.SpearHoldPayload(false));
                else a.setOnGround(true);
                tick(server);
                var poses = TestPackets.received(a.getUUID(), SpearStrikeHandler.SpearPosePayload.class);
                check(helper, !poses.getLast().flying(), "Spear pose survives release/landing");
                check(helper, TestPackets.received(a.getUUID(), SpearStrikeHandler.SpearLockPayload.class).getLast().targetId() == -2, "Spear steering survives release/landing");
            } else {
                var locks = TestPackets.received(a.getUUID(), SpearStrikeHandler.SpearLockPayload.class);
                check(helper, !locks.isEmpty() && locks.getLast().targetId() == (feature.equals("missile") ? -1 : target.getId()), "Native target acquisition differs");
                check(helper, feature.equals("acknowledged_steer") ? a.getDeltaMovement().lengthSqr() == 0
                    : a.getDeltaMovement().length() >= (feature.equals("missile") ? config.spearMissileSpeed : config.spearHomingMinSpeed) - 1e-6,
                    "Server fallback/acknowledged steering differs");
            }
            helper.succeed();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException(e); }
        finally {
            if (target != null) target.discard();
            config.enableSpearStrike = enabled; config.spearAnyItem = any; config.spearItemMatches = matches;
            try { helper.getLevel().getServer().getCommands().getDispatcher().execute("spearmissile off", helper.getLevel().getServer().createCommandSourceStack()); }
            catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException(e); }
        }
    }
    private static void tick(MinecraftServer server) {
        try { var method = SpearStrikeHandler.class.getDeclaredMethod("tick", MinecraftServer.class); method.setAccessible(true); method.invoke(null, server); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private SpearTests() {}
}
