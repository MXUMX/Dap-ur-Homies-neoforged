package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.client.CoopClientSettings;
import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.CoopImpactRenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @Inject(method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
            at = @At("RETURN"), cancellable = true)
    private void impactLayer(LivingEntityRenderState state, boolean visible, boolean translucent, boolean outline,
                             CallbackInfoReturnable<RenderType> cir) {
        var frame = com.cooptest.platform.RenderData.get(state, CoopImpactRenderType.FRAME_KEY);
        if (frame != null && cir.getReturnValue() != null && CoopImpactRenderType.isReady()) {
            cir.setReturnValue(CoopImpactRenderType.layer(getTextureLocation(state), frame));
        }
    }
}
