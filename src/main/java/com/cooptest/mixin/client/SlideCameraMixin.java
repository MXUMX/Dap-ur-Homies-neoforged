package com.cooptest.mixin.client;

import com.cooptest.blackflash.BlackFlashSlideClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class SlideCameraMixin {
    @Inject(method = "calculateFov(F)F", at = @At("RETURN"), cancellable = true)
    private void slideFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        float multiplier = BlackFlashSlideClient.fovMultiplier();
        if (multiplier != 1) cir.setReturnValue(cir.getReturnValueF() * multiplier);
    }
}
