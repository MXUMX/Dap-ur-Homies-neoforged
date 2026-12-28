package com.cooptest.gametest.mixin;

import com.cooptest.gametest.MahitoInputAudit;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class AuditMahitoUseMixin {
    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void before(CallbackInfo callback) { MahitoInputAudit.useBoundary((LivingEntity)(Object)this, false); }
    @Inject(method = "completeUsingItem", at = @At("RETURN"))
    private void after(CallbackInfo callback) { MahitoInputAudit.useBoundary((LivingEntity)(Object)this, true); }
}
