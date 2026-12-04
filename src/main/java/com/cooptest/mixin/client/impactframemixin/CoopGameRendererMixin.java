package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.blackflash.BlackFlashClient;
import com.cooptest.client.CoopChromaHandler;
import com.cooptest.client.CoopRadialBlurHandler;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class CoopGameRendererMixin {
    @Shadow private Identifier postEffectId;
    @Shadow private boolean effectActive;
    @Unique private Identifier coop$owned;
    @Unique private Identifier coop$previous;
    @Unique private boolean coop$previousActive;

    @Inject(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V", at = @At("HEAD"))
    private void coop$effects(DeltaTracker tracker, boolean advanceGameTime, CallbackInfo ci) {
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
        if (wanted != null) {
            if (coop$owned == null) {
                coop$previous = postEffectId;
                coop$previousActive = effectActive;
            }
            postEffectId = wanted;
            effectActive = true;
            coop$owned = wanted;
        } else if (coop$owned != null) {
            if (coop$owned.equals(postEffectId)) {
                postEffectId = coop$previous;
                effectActive = coop$previousActive;
            }
            coop$owned = null;
            coop$previous = null;
        }
    }
}
