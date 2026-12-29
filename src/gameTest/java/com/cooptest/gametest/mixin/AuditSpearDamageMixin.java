package com.cooptest.gametest.mixin;

import com.cooptest.gametest.SpearInputAudit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class AuditSpearDamageMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void before(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        SpearInputAudit.hurtBoundary((LivingEntity)(Object)this, level, source, amount, null);
        com.cooptest.gametest.BrosInputAudit.damage((LivingEntity)(Object)this, source, amount, null);
        com.cooptest.gametest.TodoInputAudit.damage((LivingEntity)(Object)this, source, amount, null);
    }
    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void after(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        SpearInputAudit.hurtBoundary((LivingEntity)(Object)this, level, source, amount, ci.getReturnValue());
        com.cooptest.gametest.BrosInputAudit.damage((LivingEntity)(Object)this, source, amount, ci.getReturnValue());
        com.cooptest.gametest.TodoInputAudit.damage((LivingEntity)(Object)this, source, amount, ci.getReturnValue());
    }
}
