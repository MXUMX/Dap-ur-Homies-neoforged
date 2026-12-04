package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.render.ImpactItemSubmission;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemFeatureRenderer.class)
public class ItemImpactMixin {
    @ModifyExpressionValue(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer;getLayerColorSafe([ILnet/minecraft/client/resources/model/geometry/BakedQuad$MaterialInfo;)I"))
    private int impactColor(int original, @Local(argsOnly = true) SubmitNodeStorage.ItemSubmit submit) {
        var frame = ((ImpactItemSubmission)(Object)submit).coop$impactFrame();
        if (frame == null) return original;
        return frame == CoopImpactHandler.FrameType.WHITE || frame == CoopImpactHandler.FrameType.RED
                ? 0xFF000000 : 0xFFFFFFFF;
    }

    @ModifyExpressionValue(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeStorage$ItemSubmit;lightCoords()I"))
    private int impactLight(int original, @Local(argsOnly = true) SubmitNodeStorage.ItemSubmit submit) {
        return ((ImpactItemSubmission)(Object)submit).coop$impactFrame() == null ? original : 15728880;
    }
}
