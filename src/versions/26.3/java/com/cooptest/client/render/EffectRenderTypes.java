package com.cooptest.client.render;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import java.util.Optional;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import java.util.function.Consumer;

public final class EffectRenderTypes {
    private static final RenderPipeline CORE_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(id("effect_core"))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true)).build();
    private static final RenderPipeline GLOW_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(id("effect_glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING)).build();
    private static final RenderPipeline OVERLAY_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(id("effect_overlay"))
            .withDepthStencilState(Optional.empty()).build();

    public static final RenderType CORE = type("coopmoves_effect_core", CORE_PIPELINE);
    public static final RenderType GLOW = type("coopmoves_effect_glow", GLOW_PIPELINE);
    public static final RenderType DARK = RenderTypes.debugQuads();
    public static final RenderType OVERLAY = type("coopmoves_effect_overlay", OVERLAY_PIPELINE);

    public static void register(Consumer<RenderPipeline> registrar) {
        registrar.accept(CORE_PIPELINE);
        registrar.accept(GLOW_PIPELINE);
        registrar.accept(OVERLAY_PIPELINE);
    }

    private static RenderType type(String name, RenderPipeline pipeline) {
        return RenderType.create(name, RenderSetup.builder(pipeline).sortOnUpload().createRenderSetup());
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath("coopmoves", "pipeline/" + name); }
    private EffectRenderTypes() {}
}
