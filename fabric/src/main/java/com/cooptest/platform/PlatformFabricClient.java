package com.cooptest.platform;

import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.ShaderpackImpactFrames;
import com.cooptest.client.render.WorldGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class PlatformFabricClient {
    private static final RenderStateDataKey<List<WorldGeometry.Batch>> EFFECTS = RenderStateDataKey.create();
    public static void init() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK.register(client -> {
            for (var listener : ClientTickEvents.START_CLIENT_TICK.listeners()) listener.onStartTick(client);
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (var listener : ClientTickEvents.END_CLIENT_TICK.listeners()) listener.onEndTick(client);
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            for (var listener : ClientPlayConnectionEvents.JOIN.listeners()) listener.onPlayReady(handler, ClientPlayNetworking::send, client);
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            com.cooptest.client.PlayerPoseSnapshot.clear();
            for (var listener : ClientPlayConnectionEvents.DISCONNECT.listeners()) listener.onPlayDisconnect(handler, client);
        });
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
            for (var listener : ClientCommandRegistrationCallback.EVENT.listeners()) listener.register(dispatcher, context);
        });
        for (var listener : ResourceManagerHelper.CLIENT) {
            if (!(listener instanceof SimpleSynchronousResourceReloadListener named)) throw new IllegalArgumentException("Reload listener needs an identifier");
            net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
                    .registerReloadListener(named.getFabricId(), listener);
        }
        com.cooptest.client.render.EffectRenderTypes.register(RenderPipelines::register);
        com.cooptest.client.render.GuiEffects.register(RenderPipelines::register);
        com.cooptest.client.render.ImpactComposite.register(RenderPipelines::register);
        com.cooptest.client.CoopImpactRenderType.register(RenderPipelines::register);
        PictureInPictureRegistration.register();
        HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, id("impact_background"), (context, delta) -> {
            if (CoopImpactHandler.playing && (CoopImpactHandler.currentFrameType != CoopImpactHandler.FrameType.INVERT
                    || com.cooptest.client.compat.ShaderpackCompat.shaderPackInUse())) {
                ShaderpackImpactFrames.render(context, delta.getGameTimeDeltaPartialTick(true));
            }
        });
        HudElementRegistry.addLast(id("overlays"), (context, delta) -> {
            for (var listener : HudRenderCallback.EVENT.listeners()) listener.onHudRender(context, delta);
        });
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            var matrices = new PoseStack();
            var renderContext = new WorldRenderContext() {
                public net.minecraft.client.Camera camera() { return context.camera(); }
                public PoseStack matrixStack() { return matrices; }
                public net.minecraft.client.DeltaTracker tickCounter() { return context.deltaTracker(); }
            };
            ((FabricRenderState)context.levelState()).setData(EFFECTS, WorldGeometry.extract(() -> {
                for (var phase : List.of(WorldRenderEvents.START, WorldRenderEvents.BEFORE_ENTITIES,
                        WorldRenderEvents.AFTER_TRANSLUCENT, WorldRenderEvents.LAST)) {
                    for (var listener : phase.listeners()) listener.onRender(renderContext);
                }
            }));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            var batches = ((FabricRenderState)context.levelState()).getData(EFFECTS);
            if (batches == null) return;
            for (var batch : batches) context.submitNodeCollector().submitCustomGeometry(context.poseStack(), batch.type(), batch::submit);
        });
    }
    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("coopmoves", path); }
    private PlatformFabricClient() {}
}
