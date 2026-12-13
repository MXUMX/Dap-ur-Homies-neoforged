package com.cooptest.gametest.mixin;

import com.cooptest.gametest.ShieldInputAudit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class AuditShieldDamageMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void damage(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        ShieldInputAudit.damage((ServerPlayer)(Object)this, source, amount);
    }
}
