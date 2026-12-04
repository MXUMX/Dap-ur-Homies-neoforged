package com.cooptest.mixin.client;

import com.cooptest.blackflash.BlackFlashSlideClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class SlideViewBobMixin {
    @Inject(method = "bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("HEAD"), cancellable = true)
    private void noBobDuringSlide(CallbackInfo ci) {
        if (BlackFlashSlideClient.isSliding()) ci.cancel();
    }
}
