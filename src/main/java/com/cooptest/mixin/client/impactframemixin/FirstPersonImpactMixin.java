package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.client.CoopClientSettings;
import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.CoopImpactRenderType;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AvatarRenderer.class)
public class FirstPersonImpactMixin {
    @ModifyExpressionValue(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;entityTranslucent(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType impactArm(RenderType original, com.mojang.blaze3d.vertex.PoseStack matrices,
                                 net.minecraft.client.renderer.SubmitNodeCollector collector, int light,
                                 Identifier skin, net.minecraft.client.model.geom.ModelPart arm, boolean sleeve) {
        return CoopImpactHandler.playing && CoopClientSettings.get().impactFramesEnabled && CoopImpactRenderType.isReady()
                ? CoopImpactRenderType.layer(skin, CoopImpactHandler.currentFrameType) : original;
    }
}
