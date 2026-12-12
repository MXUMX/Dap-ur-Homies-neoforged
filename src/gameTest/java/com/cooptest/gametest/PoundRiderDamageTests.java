package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.GroundPoundHandler;
import com.cooptest.SpinHandler;
import com.cooptest.platform.MinecraftTypes;
import com.cooptest.platform.ServerLivingEntityEvents;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Real world-managed damage targets; seeded impact/rider identity, not a helicopter playthrough. */
final class PoundRiderDamageTests {
    static final List<String> CASES = List.of("rider_safe", "ordinary_control", "later_damage", "next_impact", "fall_diver", "fall_rider", "fall_control");
    @SuppressWarnings("unchecked")
    static void run(GameTestHelper helper, String feature) {
        if (feature.startsWith("fall_")) { fall(helper, feature); return; }
        boolean grief = CoopMovesConfig.get().noGriefMode;
        Animal rider = null, neighbor = null;
        try (var actors = new TestPlayers(helper, "pound-rider-damage")) {
            CoopMovesConfig.get().noGriefMode = true;
            var player = actors.first; player.setGameMode(GameType.CREATIVE);
            var pos = helper.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2));
            player.setPos(pos.getX(), pos.getY(), pos.getZ()); player.setOnGround(true);
            rider = MinecraftTypes.COW.create(helper.getLevel(), EntitySpawnReason.COMMAND);
            neighbor = MinecraftTypes.COW.create(helper.getLevel(), EntitySpawnReason.COMMAND);
            check(helper, rider != null && neighbor != null, "Could not create native impact damage targets");
            rider.setPos(player.getX() + 1, player.getY(), player.getZ());
            neighbor.setPos(player.getX() + 2.5, player.getY(), player.getZ());
            for (var target : List.of(rider, neighbor)) {
                target.setNoAi(true); target.setDeltaMovement(Vec3.ZERO);
                check(helper, helper.getLevel().addFreshEntity(target), "Could not add world-managed impact target");
            }
            boolean protect = !feature.equals("ordinary_control");
            if (protect) ((Map<UUID, UUID>)field(SpinHandler.class, "pendingGroundPoundRider")).put(player.getUUID(), rider.getUUID());
            impact(player.getUUID(), player.getY(), protect, helper);
            check(helper, neighbor.getHealth() < 10, "Rider protection also suppressed unrelated nearby damage");
            if (protect) {
                check(helper, rider.isAlive() && rider.getHealth() == 10 && rider.getDeltaMovement().equals(Vec3.ZERO),
                    "Shared impact damaged or launched its rider: health=" + rider.getHealth() + ", motion=" + rider.getDeltaMovement());
                check(helper, !rider.isInvulnerable(), "Rider protection leaked blanket invulnerability");
                if (feature.equals("later_damage")) {
                    rider.hurt(helper.getLevel().damageSources().playerAttack(actors.second), 2);
                    check(helper, rider.getHealth() == 8, "Unrelated later damage was suppressed");
                } else if (feature.equals("next_impact")) {
                    impact(player.getUUID(), player.getY(), false, helper);
                    check(helper, rider.getHealth() < 10, "An old rider stayed protected from a later unrelated impact");
                }
            } else check(helper, rider.getHealth() < 10, "Ordinary impacts lost their existing damage");
            helper.succeed();
        } finally {
            CoopMovesConfig.get().noGriefMode = grief;
            if (rider != null) rider.discard(); if (neighbor != null) neighbor.discard();
        }
    }
    @SuppressWarnings("unchecked")
    private static void fall(GameTestHelper helper, String feature) {
        try (var actors = new TestPlayers(helper, "pound-active-fall")) {
            var spinner = actors.first; var rider = actors.second;
            spinner.setGameMode(GameType.SURVIVAL); rider.setGameMode(GameType.SURVIVAL);
            var falling = helper.getLevel().damageSources().fall();
            if (feature.equals("fall_control")) {
                check(helper, allows(spinner, falling) && allows(rider, falling), "Ordinary fall damage was suppressed");
            } else {
                ((Set<UUID>)field(GroundPoundHandler.class, "diving")).add(spinner.getUUID());
                if (feature.equals("fall_rider")) {
                    ((Map<UUID, UUID>)field(SpinHandler.class, "pendingGroundPoundRider")).put(spinner.getUUID(), rider.getUUID());
                    check(helper, rider.startRiding(spinner, true, false), "Could not mount actual shared-dive rider");
                }
                var target = feature.equals("fall_rider") ? rider : spinner;
                check(helper, !allows(target, falling), "Active ground-pound participant still takes vanilla fall damage");
                check(helper, allows(target, helper.getLevel().damageSources().playerAttack(spinner)), "Active dive suppressed unrelated damage");
                if (feature.equals("fall_rider")) {
                    rider.stopRiding();
                    check(helper, allows(rider, falling), "Detached rider retained fall immunity");
                }
                GroundPoundHandler.cleanup(spinner.getUUID());
                check(helper, allows(target, falling), "Finished diver retained fall immunity");
            }
            helper.succeed();
        }
    }
    private static boolean allows(net.minecraft.server.level.ServerPlayer target, net.minecraft.world.damagesource.DamageSource source) {
        return ServerLivingEntityEvents.ALLOW_DAMAGE.listeners().stream().allMatch(listener -> listener.allowDamage(target, source, 4));
    }
    @SuppressWarnings("unchecked")
    private static void impact(UUID player, double y, boolean mega, GameTestHelper helper) {
        ((Set<UUID>)field(GroundPoundHandler.class, "diving")).add(player);
        ((Map<UUID, Double>)field(GroundPoundHandler.class, "diveStartY")).put(player, y + 10);
        ((Map<UUID, Long>)field(GroundPoundHandler.class, "diveStartTime")).put(player, System.currentTimeMillis());
        if (mega) GroundPoundHandler.markMegaPound(player);
        GroundPoundHandler.tick(helper.getLevel().getServer());
    }
    private static Object field(Class<?> owner, String name) {
        try { var field = owner.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private PoundRiderDamageTests() {}
}
