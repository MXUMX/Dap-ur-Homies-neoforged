package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.client.CoopClientSettings;
import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.render.ImpactItemSubmission;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemFeatureRenderer.Submit.class)
public class ItemImpactStateMixin implements ImpactItemSubmission {
    @Shadow @Final private ItemDisplayContext displayContext;
    @Unique private CoopImpactHandler.FrameType coop$frame;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void captureFrame(CallbackInfo ci) {
        if (displayContext.firstPerson() && CoopImpactHandler.playing && CoopClientSettings.get().impactFramesEnabled) {
            coop$frame = CoopImpactHandler.currentFrameType;
        }
    }

    @Override public CoopImpactHandler.FrameType coop$impactFrame() { return coop$frame; }
}
