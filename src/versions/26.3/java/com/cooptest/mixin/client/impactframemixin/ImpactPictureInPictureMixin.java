package com.cooptest.mixin.client.impactframemixin;

import com.cooptest.client.ShaderpackImpactFrames;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PictureInPictureRenderer.class)
public abstract class ImpactPictureInPictureMixin {
    @Shadow private GpuTextureView textureView;

    @Inject(method = "blitTexture", at = @At("HEAD"), cancellable = true)
    private void composite(PictureInPictureRenderState state, GuiRenderState gui, CallbackInfo ci) {
        if (!(state instanceof ShaderpackImpactFrames.Frame frame)) return;
        gui.addBlitToCurrentLayer(new BlitRenderState(frame.effect().pipeline(),
                TextureSetup.singleTexture(textureView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)),
                frame.pose(), frame.x0(), frame.y0(), frame.x1(), frame.y1(),
                0, 1, 1, 0, frame.background(), frame.scissorArea(), null));
        ci.cancel();
    }
}
