package com.cooptest.fabric.test.mixin;

import com.cooptest.gametest.ClientVerification;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class FrameCaptureMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void captureFrame(CallbackInfo ci) {
        if (System.getProperty("fabric.client.gametest") != null && !ClientVerification.completed) ClientVerification.frame();
    }
}
