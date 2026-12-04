package com.cooptest.platform;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;

public final class EntityActions {
    public static boolean swinging(LivingEntity entity) { return entity.swinging; }
    public static void motionSync(Entity entity, boolean value) { entity.hurtMarked = value; }
    public static void invulnerable(Entity entity, boolean value) { entity.setInvulnerable(value); }
    public static void swing(LivingEntity entity, InteractionHand hand) { entity.swing(hand); }
    public static void swing(LivingEntity entity, InteractionHand hand, boolean self) { entity.swing(hand, self); }
    public static void knockback(LivingEntity target, double strength, double x, double z, DamageSource source, float damage) {
        target.knockback(strength, x, z, source, damage);
    }
    private EntityActions() {}
}
