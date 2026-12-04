package com.cooptest.platform;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;

public final class EntityActions {
    public static boolean swinging(LivingEntity entity) { return entity.isSwinging(); }
    public static void motionSync(Entity entity, boolean value) { entity.syncVelocity = value; }
    public static void invulnerable(Entity entity, boolean value) { entity.setPermanentlyInvulnerable(value); }
    public static void swing(LivingEntity entity, InteractionHand hand) { swing(entity, hand, false); }
    public static void swing(LivingEntity entity, InteractionHand hand, boolean self) { entity.swing(hand, SwingAnimation.DEFAULT, self); }
    public static void knockback(LivingEntity target, double strength, double x, double z, DamageSource source, float damage) {
        target.knockback(strength, x, z, source, damage);
    }
    private EntityActions() {}
}
