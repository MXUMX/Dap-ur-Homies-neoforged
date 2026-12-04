package com.cooptest.blackflash;

import com.cooptest.client.render.EffectRenderTypes;
import com.cooptest.client.render.WorldGeometry;
import com.cooptest.platform.WorldRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.Vec3;

final class BlackFlashLayers {
    static final RenderType CORE = EffectRenderTypes.CORE;
    static final RenderType GLOW = EffectRenderTypes.GLOW;
    static final RenderType DARK = EffectRenderTypes.DARK;

    static Vec3 cameraPos(WorldRenderContext context) { return context.camera().position(); }
    static PoseStack.Pose entry(WorldRenderContext context) { return new PoseStack().last(); }
    static WorldGeometry buffers() { return WorldGeometry.current(); }
    private BlackFlashLayers() {}
}
