package com.cooptest.platform;

import com.cooptest.client.render.EffectRenderTypes;
import com.cooptest.client.render.WorldGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

public final class PlatformNeoForgeClient {
    private static final ContextKey<List<WorldGeometry.Batch>> EFFECTS =
            new ContextKey<>(Identifier.fromNamespaceAndPath("coopmoves", "world_effects"));

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.registerCategory(KeyBindingHelper.CATEGORY);
            for (KeyMapping binding : KeyBindingHelper.PENDING) event.register(binding);
        });
        modBus.addListener((AddClientReloadListenersEvent event) -> {
            for (var listener : ResourceManagerHelper.CLIENT) {
                if (!(listener instanceof SimpleSynchronousResourceReloadListener named)) {
                    throw new IllegalArgumentException("Reload listener must have a stable identifier: " + listener);
                }
                event.addListener(named.getFabricId(), listener);
            }
        });
        modBus.addListener((RegisterRenderPipelinesEvent event) -> {
            EffectRenderTypes.register(event::registerPipeline);
            com.cooptest.client.render.GuiEffects.register(event::registerPipeline);
            com.cooptest.client.render.ImpactComposite.register(event::registerPipeline);
            com.cooptest.client.CoopImpactRenderType.register(event::registerPipeline);
        });
        modBus.addListener(com.cooptest.client.render.EntitySnapshots::register);
        modBus.addListener(PictureInPictureRegistration::register);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((ClientTickEvent.Pre event) -> {
            for (var listener : ClientTickEvents.START_CLIENT_TICK.listeners()) listener.onStartTick(Minecraft.getInstance());
        });
        game.addListener((ClientTickEvent.Post event) -> {
            for (var listener : ClientTickEvents.END_CLIENT_TICK.listeners()) listener.onEndTick(Minecraft.getInstance());
        });
        game.addListener((RenderGuiEvent.Post event) -> {
            for (var listener : HudRenderCallback.EVENT.listeners()) listener.onHudRender(event.getGuiGraphics(), event.getPartialTick());
        });
        game.addListener((RenderGuiEvent.Pre event) -> {
            if (com.cooptest.client.CoopImpactHandler.playing
                    && (com.cooptest.client.CoopImpactHandler.currentFrameType != com.cooptest.client.CoopImpactHandler.FrameType.INVERT
                        || com.cooptest.client.compat.ShaderpackCompat.shaderPackInUse())) {
                com.cooptest.client.ShaderpackImpactFrames.render(event.getGuiGraphics(),
                        event.getPartialTick().getGameTimeDeltaPartialTick(true));
            }
        });
        game.addListener((ViewportEvent.ComputeCameraAngles event) -> {
            Minecraft client = Minecraft.getInstance();
            boolean mirrored = client.options.getCameraType().isMirrored();
            float mirror = mirrored ? -1 : 1;
            float yaw = event.getYaw(), pitch = event.getPitch(), roll = event.getRoll();
            if (event.getCamera().entity() == client.player) {
                yaw += com.cooptest.client.HuddleFreeLook.yawOffset();
                pitch += com.cooptest.client.HuddleFreeLook.pitchOffset();
            }
            if (com.cooptest.client.CoopCameraShakeHandler.isActive()) {
                yaw += com.cooptest.client.CoopCameraShakeHandler.yawOffset;
                pitch += mirror * com.cooptest.client.CoopCameraShakeHandler.pitchOffset;
                roll += mirror * com.cooptest.client.CoopCameraShakeHandler.rollOffset;
            }
            roll -= mirror * com.cooptest.meme.SpinYeetClientHandler.getCameraRoll();
            event.setYaw(yaw);
            event.setPitch(pitch);
            event.setRoll(roll);
        });
        game.addListener(PlatformNeoForgeClient::extractWorldEffects);
        game.addListener(PlatformNeoForgeClient::submitWorldEffects);
        game.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> {
            Minecraft client = Minecraft.getInstance();
            for (var listener : ClientPlayConnectionEvents.JOIN.listeners()) {
                listener.onPlayReady(client.getConnection(), ClientPlayNetworking::send, client);
            }
        });
        game.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            com.cooptest.client.PlayerPoseSnapshot.clear();
            Minecraft client = Minecraft.getInstance();
            for (var listener : ClientPlayConnectionEvents.DISCONNECT.listeners()) {
                listener.onPlayDisconnect(client.getConnection(), client);
            }
        });
        game.addListener((RegisterClientCommandsEvent event) -> {
            for (var listener : ClientCommandRegistrationCallback.EVENT.listeners()) {
                listener.register(event.getDispatcher(), event.getBuildContext());
            }
        });
    }

    private static void extractWorldEffects(ExtractLevelRenderStateEvent event) {
        PoseStack matrices = new PoseStack();
        WorldRenderContext context = new WorldRenderContext() {
            @Override public Camera camera() { return event.getCamera(); }
            @Override public PoseStack matrixStack() { return matrices; }
            @Override public DeltaTracker tickCounter() { return event.getDeltaTracker(); }
        };
        event.getRenderState().setRenderData(EFFECTS, WorldGeometry.extract(() -> {
            for (var phase : List.of(WorldRenderEvents.START, WorldRenderEvents.BEFORE_ENTITIES,
                    WorldRenderEvents.AFTER_TRANSLUCENT, WorldRenderEvents.LAST)) {
                for (var listener : phase.listeners()) listener.onRender(context);
            }
        }));
    }

    private static void submitWorldEffects(SubmitCustomGeometryEvent event) {
        var effects = event.getLevelRenderState().getRenderData(EFFECTS);
        if (effects == null) return;
        for (var batch : effects) {
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), batch.type(), batch::submit);
        }
    }

    static void dispatch(CustomPacketPayload payload) { ClientPlayNetworking.dispatch(payload); }
    private PlatformNeoForgeClient() {}
}
