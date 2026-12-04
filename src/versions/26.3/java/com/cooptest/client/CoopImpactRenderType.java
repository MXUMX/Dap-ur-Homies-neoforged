package com.cooptest.client;

import com.cooptest.platform.SimpleSynchronousResourceReloadListener;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import java.util.function.Consumer;

public final class CoopImpactRenderType {
    public static final net.minecraft.util.context.ContextKey<CoopImpactHandler.FrameType> FRAME_KEY =
            new net.minecraft.util.context.ContextKey<>(Identifier.fromNamespaceAndPath("coopmoves", "impact_frame"));
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath("testcoop", "core/impact_entity");
    private static final RenderPipeline WHITE = pipeline("white", "COOP_WHITE");
    private static final RenderPipeline BLACK = pipeline("black", "COOP_BLACK");
    private static final RenderPipeline INVERT = pipeline("invert", "COOP_INVERT");
    private static final Function<Identifier, RenderType> WHITE_LAYERS = layers("white", WHITE);
    private static final Function<Identifier, RenderType> BLACK_LAYERS = layers("black", BLACK);
    private static final Function<Identifier, RenderType> INVERT_LAYERS = layers("invert", INVERT);
    private static boolean ready;

    private static RenderPipeline pipeline(String name, String define) {
        return RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("coopmoves", "pipeline/impact_" + name))
                .withFragmentShader(SHADER).withShaderDefine(define)
                .withShaderDefine("NO_OVERLAY").withShaderDefine("NO_CARDINAL_LIGHTING")
                .withColorTargetState(ColorTargetState.DEFAULT).withCull(false).build();
    }

    private static Function<Identifier, RenderType> layers(String name, RenderPipeline pipeline) {
        var cache = new java.util.concurrent.ConcurrentHashMap<Identifier, RenderType>();
        return texture -> cache.computeIfAbsent(texture, key -> RenderType.create("coopmoves_impact_" + name,
                RenderSetup.builder(pipeline).withTexture("Sampler0", key).createRenderSetup()));
    }

    public static void register(Consumer<RenderPipeline> registrar) {
        registrar.accept(WHITE);
        registrar.accept(BLACK);
        registrar.accept(INVERT);
    }

    public static void reload(ResourceManager manager) {
        ready = manager.getResource(Identifier.fromNamespaceAndPath("testcoop", "shaders/core/impact_entity.fsh")).isPresent();
        if (!ready) throw new IllegalStateException("Missing Coop Moves impact entity shader");
    }

    public static boolean isReady() { return ready; }
    public static RenderType getWhiteLayer(Identifier texture) { return WHITE_LAYERS.apply(texture); }
    public static RenderType getBlackLayer(Identifier texture) { return BLACK_LAYERS.apply(texture); }
    public static RenderType getInvertLayer(Identifier texture) { return INVERT_LAYERS.apply(texture); }

    public static RenderType layer(Identifier texture, CoopImpactHandler.FrameType frame) {
        return switch (frame) {
            case WHITE, RED -> getBlackLayer(texture);
            case BLACK, CYAN -> getWhiteLayer(texture);
            case INVERT -> getInvertLayer(texture);
        };
    }

    public static SimpleSynchronousResourceReloadListener createReloadListener() {
        return new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() { return Identifier.fromNamespaceAndPath("coopmoves", "impact_shaders"); }
            @Override public void onResourceManagerReload(ResourceManager manager) { CoopImpactRenderType.reload(manager); }
        };
    }

    private CoopImpactRenderType() {}
}
