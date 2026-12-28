package com.cooptest.gametest.mixin;

import com.cooptest.client.CoopCameraShakeHandler;
import com.cooptest.gametest.ReadyFiveInputAudit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CoopCameraShakeHandler.class, remap = false)
abstract class AuditReadyFiveShakeMixin {
    @Inject(method = "shake", at = @At("HEAD"))
    private static void shake(float amount, long duration, CallbackInfo callback) {
        ReadyFiveInputAudit.recordShake(amount, duration);
    }
}
