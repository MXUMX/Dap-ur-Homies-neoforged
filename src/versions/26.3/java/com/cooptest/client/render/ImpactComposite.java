package com.cooptest.client.render;

import com.cooptest.blackflash.BlackFlashClient;
import com.cooptest.client.CoopChromaHandler;
import com.cooptest.client.CoopRadialBlurHandler;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.util.function.Consumer;

public final class ImpactComposite {
    public enum Effect {
        NONE, CHROME, GRADE, RADIAL, CHROMA;

        private final RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("coopmoves", "pipeline/impact_composite_" + name().toLowerCase(java.util.Locale.ROOT)))
                .withFragmentShader(Identifier.fromNamespaceAndPath("testcoop", "core/impact_composite"))
                .withShaderDefine("COOP_" + name()).withColorTargetState(ColorTargetState.DEFAULT).build();

        public RenderPipeline pipeline() { return pipeline; }
    }

    public static Effect capture() {
        Identifier effect = BlackFlashClient.currentPostEffect();
        if (effect != null) {
            if (effect.getPath().contains("bf_chrome")) return Effect.CHROME;
            if (effect.getPath().contains("bf_grade")) return Effect.GRADE;
        }
        if (CoopRadialBlurHandler.isActive()) return Effect.RADIAL;
        if (CoopChromaHandler.isActive()) return Effect.CHROMA;
        return Effect.NONE;
    }

    public static void register(Consumer<RenderPipeline> registrar) {
        for (Effect effect : Effect.values()) registrar.accept(effect.pipeline());
    }
    private ImpactComposite() {}
}
