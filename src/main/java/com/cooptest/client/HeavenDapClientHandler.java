package com.cooptest.client;

import com.cooptest.HeavenDapPayloads;
import com.cooptest.client.compat.ShaderpackCompat;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.HudRenderCallback;
import com.cooptest.platform.ResourceManagerHelper;
import com.cooptest.platform.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundSource;

public class HeavenDapClientHandler {
   private static boolean wasPlayingLastTick = false;

   public static void register() {
      ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(CoopImpactRenderType.createReloadListener());
      WorldRenderEvents.LAST.register(CoopShockwaveRenderer::render);
      HudRenderCallback.EVENT.register((context, tickCounter) -> {
         HeavenWhiteOverlay.render(context, tickCounter.getGameTimeDeltaTicks());
         if (CoopImpactHandler.playing) {
            if (ShaderpackCompat.shaderPackInUse()) {
               CoopSpeedLinesRenderer.render(context);
            } else {
               int w = context.guiWidth();
               int h = context.guiHeight();
               if (CoopImpactHandler.currentFrameType == CoopImpactHandler.FrameType.INVERT) drawInvert(context, w, h);

               CoopSpeedLinesRenderer.render(context);
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         boolean wasPlaying = wasPlayingLastTick;
         wasPlayingLastTick = CoopImpactHandler.playing;
         CoopImpactHandler.tick();
         HeavenWhiteOverlay.tick();
         CoopCameraShakeHandler.tick();
         CoopChromaHandler.tick();
         CoopRadialBlurHandler.tick();
         CoopSpeedLinesRenderer.tick();
         if (wasPlaying && !CoopImpactHandler.playing && !CoopImpactHandler.suppressOverlay) {
            HeavenWhiteOverlay.start();
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(HeavenWhiteOverlay::stop));
      ClientPlayNetworking.registerGlobalReceiver(HeavenDapPayloads.HeavenDapStartPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (!HeavenWhiteOverlay.isActive()) {
            HeavenWhiteOverlay.start();
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(HeavenDapPayloads.HeavenDapEndPayload.ID, (payload, ctx) -> ctx.client().execute(HeavenWhiteOverlay::stop));
      ClientPlayNetworking.registerGlobalReceiver(HeavenDapPayloads.RestoreVolumePayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (ctx.client().options != null) {
            ctx.client().options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0);
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(HeavenDapPayloads.HeavenImpactPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         CoopImpactHandler.start(CoopImpactHandler.HEAVEN_DAP_SEQUENCE, 33L, false);
         CoopCameraShakeHandler.shake(1.5F, CoopImpactHandler.HEAVEN_DAP_SEQUENCE.length * 33L);
         CoopChromaHandler.start();
         CoopRadialBlurHandler.start();
         CoopSpeedLinesRenderer.start();
         CoopScreenSquishHandler.trigger();
      }));
   }

   private static void drawInvert(GuiGraphicsExtractor context, int w, int h) {
      context.fill(net.minecraft.client.renderer.RenderPipelines.GUI_INVERT, 0, 0, w, h, -1);
   }

   public record QTEButtonPressPayload(String button) implements CustomPacketPayload {
      public static final Identifier QTE_BUTTON_PRESS_ID = Identifier.fromNamespaceAndPath("cooptest", "qte_button_press");
      public static final Type<HeavenDapClientHandler.QTEButtonPressPayload> ID = new Type(QTE_BUTTON_PRESS_ID);
      public static final StreamCodec<RegistryFriendlyByteBuf, HeavenDapClientHandler.QTEButtonPressPayload> CODEC = StreamCodec.composite(
         ByteBufCodecs.STRING_UTF8, HeavenDapClientHandler.QTEButtonPressPayload::button, HeavenDapClientHandler.QTEButtonPressPayload::new
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }
}
