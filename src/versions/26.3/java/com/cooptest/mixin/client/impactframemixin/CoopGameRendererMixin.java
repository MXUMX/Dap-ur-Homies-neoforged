package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.blackflash.BlackFlashClient;
import com.cooptest.client.CoopChromaHandler;
import com.cooptest.client.CoopRadialBlurHandler;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class CoopGameRendererMixin {
    @Shadow public abstract java.util.List<Identifier> getRequestedPostEffects();

    @Inject(method = "update(Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void requestEffects(DeltaTracker tracker, CallbackInfo ci) {
        Identifier wanted = BlackFlashClient.currentPostEffect();
        if (wanted != null) {
            String path = wanted.getPath();
            if (path.startsWith("shaders/post/") && path.endsWith(".json")) {
                wanted = Identifier.fromNamespaceAndPath("testcoop", path.substring(13, path.length() - 5));
            }
        } else if (CoopRadialBlurHandler.isActive()) {
            wanted = Identifier.fromNamespaceAndPath("testcoop", "cooptest_radialblur");
        } else if (CoopChromaHandler.isActive()) {
            wanted = Identifier.fromNamespaceAndPath("testcoop", "cooptest_chroma");
        }
        // 26.3 rebuilds this request list every frame; other mods' effects remain intact.
        if (wanted != null) getRequestedPostEffects().add(wanted);
    }
}
