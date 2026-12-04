package com.cooptest.blackflash;

import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopCameraShakeHandler;
import com.cooptest.client.CoopClientSettings;
import com.cooptest.client.CoopImpactHandler;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.WorldRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;


@Environment(EnvType.CLIENT)
public final class BlackFlashClient {
   private static final long FRAME_MS = 42L;
   private static final CoopImpactHandler.FrameType[] FRAMES = new CoopImpactHandler.FrameType[]{
      CoopImpactHandler.FrameType.BLACK,
      CoopImpactHandler.FrameType.RED,
      CoopImpactHandler.FrameType.BLACK,
      CoopImpactHandler.FrameType.WHITE,
      CoopImpactHandler.FrameType.WHITE,
      CoopImpactHandler.FrameType.INVERT,
      CoopImpactHandler.FrameType.RED,
      CoopImpactHandler.FrameType.BLACK,
      CoopImpactHandler.FrameType.RED,
      CoopImpactHandler.FrameType.BLACK
   };
   private static final boolean[] CHROME_FRAME = new boolean[]{false, false, false, true, true, false, false, false, false, false};
   private static final CoopImpactHandler.FrameType[] CHAIN2_FRAMES = new CoopImpactHandler.FrameType[]{
      CoopImpactHandler.FrameType.RED, CoopImpactHandler.FrameType.BLACK
   };
   private static final long CHAIN2_FRAME_MS = 45L;
   private static final float CHAIN2_SHAKE = 1.3F;
   private static final CoopImpactHandler.FrameType[] CHAIN3_FRAMES = new CoopImpactHandler.FrameType[]{CoopImpactHandler.FrameType.INVERT};
   private static final long CHAIN3_FRAME_MS = 60L;
   private static final float CHAIN3_SHAKE = 1.5F;
   private static final long CHAIN_SHAKE_MS = 450L;
   private static final CoopImpactHandler.FrameType[] FINALE_FRAMES = new CoopImpactHandler.FrameType[]{
      CoopImpactHandler.FrameType.BLACK,
      CoopImpactHandler.FrameType.RED,
      CoopImpactHandler.FrameType.WHITE,
      CoopImpactHandler.FrameType.WHITE,
      CoopImpactHandler.FrameType.INVERT,
      CoopImpactHandler.FrameType.RED,
      CoopImpactHandler.FrameType.BLACK
   };
   private static final boolean[] FINALE_CHROME = new boolean[]{false, false, true, true, false, false, false};
   private static final float FINALE_SHAKE = 2.7F;
   private static final double EFFECT_RADIUS = 10.0;
   private static final int GRADE_TICKS = 4;
   private static final float SHAKE_START = 2.3F;
   private static final float SHAKE_FADE_POWER = 1.0F;
   private static final float SHAKE_EDGE_FALLOFF = 0.0F;
   private static final long WINDOW_MS = FRAMES.length * 42L;
   private static final Identifier CHROME_ID = Identifier.fromNamespaceAndPath("minecraft", "shaders/post/cooptest_bf_chrome.json");
   private static final Identifier GRADE_ID = Identifier.fromNamespaceAndPath("minecraft", "shaders/post/cooptest_bf_grade.json");
   private static int clientTicks = 0;
   private static long impactStartMs = -1L;
   private static CoopImpactHandler.FrameType[] runFrames = FRAMES;
   private static boolean[] runChrome = CHROME_FRAME;
   private static long runFrameMs = 42L;
   private static float shakeAmount = 0.0F;
   private static long shakeEndMs = 0L;
   private static long redapOpenAt = -1L;
   private static long redapCloseAt = -1L;
   private static boolean redapLastDown = false;
   private static int gradeStartTick = -1;
   private static int gradeEndTick = -1;
   private static long shakeStartMs = -1L;
   private static long cameraRestoreAtMs = -1L;
   private static boolean cameraSwitched = false;
   private static boolean silenced = false;
   private static long silenceUntilMs = 0L;
   private static float shakeFalloff = 1.0F;

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(
         BlackFlashHandler.BlackFlashPayload.ID, (payload, context) -> context.client().execute(() -> onBurst(payload))
      );
      BlackFlashSlideClient.register();
      BlackFlashAuraRenderer.register();
      ClientPlayNetworking.registerGlobalReceiver(
         BlackFlashTodo.KickCameraPayload.ID, (payload, context) -> context.client().execute(() -> kickCamera(payload.durationMs()))
      );
      ClientPlayNetworking.registerGlobalReceiver(BlackFlashRedap.WindowPayload.ID, (payload, context) -> context.client().execute(() -> {
         long now = System.currentTimeMillis();
         redapOpenAt = now + payload.openInMs();
         redapCloseAt = redapOpenAt + payload.windowMs();
         redapLastDown = dapKeyHeld(context.client());
      }));
      WorldRenderEvents.LAST.register(ctx -> pollRedap());
      ClientPlayNetworking.registerGlobalReceiver(BlackFlashHandler.SilencePayload.ID, (payload, context) -> context.client().execute(() -> {
         if (!silenced) {
            context.client().getSoundManager().pauseAllExcept();
            silenced = true;
         }

         silenceUntilMs = System.currentTimeMillis() + payload.durationMs();
      }));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         clientTicks++;
         tickKickCamera();
         if (silenced && System.currentTimeMillis() >= silenceUntilMs) {
            endSilence();
         }

         BlackFlashRenderer.prune(clientTicks);
         tickShake();
      });
      WorldRenderEvents.LAST.register(BlackFlashRenderer::render);
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(BlackFlashClient::reset));
   }

   private static void endSilence() {
      if (silenced) {
         silenced = false;
         Minecraft.getInstance().getSoundManager().resume();
      }
   }

   private static void onBurst(BlackFlashHandler.BlackFlashPayload p) {
      Vec3 center = new Vec3(p.x(), p.y(), p.z());
      int kind = p.kind();

      int variant = switch (kind) {
         case 2 -> 1;
         case 3 -> 2;
         case 4 -> 3;
         case 5 -> 4;
         default -> 0;
      };
      BlackFlashRenderer.add(center, p.groundY(), p.axisX(), p.axisZ(), p.seed(), clientTicks, variant);
      if (kind != 1 && kind != 2) {
         endSilence();
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            double dist = mc.player.getEyePosition().distanceTo(center);
            if (!(dist > 10.0)) {
               boolean flashesAllowed = CoopClientSettings.get().impactFramesEnabled;
               long lightningMs = (long)(BlackFlashRenderer.LIGHTNING_END_TICKS * 50.0F);
               boolean grade;
               switch (kind) {
                  case 3:
                     runFrames = CHAIN2_FRAMES;
                     runChrome = new boolean[CHAIN2_FRAMES.length];
                     runFrameMs = 45L;
                     grade = false;
                     shakeAmount = 1.3F;
                     shakeEndMs = 450L;
                     break;
                  case 4:
                     runFrames = CHAIN3_FRAMES;
                     runChrome = new boolean[CHAIN3_FRAMES.length];
                     runFrameMs = 60L;
                     grade = false;
                     shakeAmount = 1.5F;
                     shakeEndMs = 450L;
                     break;
                  case 5:
                     runFrames = FINALE_FRAMES;
                     runChrome = FINALE_CHROME;
                     runFrameMs = 42L;
                     grade = true;
                     shakeAmount = 2.7F;
                     shakeEndMs = lightningMs;
                     break;
                  default:
                     runFrames = FRAMES;
                     runChrome = CHROME_FRAME;
                     runFrameMs = 42L;
                     grade = true;
                     shakeAmount = 2.3F;
                     shakeEndMs = lightningMs;
               }

               int gradeDelay = 0;
               if (flashesAllowed) {
                  impactStartMs = System.currentTimeMillis();
                  CoopImpactHandler.start(runFrames, runFrameMs, true);
                  gradeDelay = (int)Math.ceil(runFrames.length * runFrameMs / 50.0);
               }

               if (flashesAllowed && grade) {
                  gradeStartTick = clientTicks + gradeDelay;
                  gradeEndTick = gradeStartTick + 4;
               }

               shakeStartMs = System.currentTimeMillis();
               shakeFalloff = 1.0F - 0.0F * (float)(dist / 10.0);
               tickShake();
            }
         }
      }
   }

   private static void tickShake() {
      if (shakeStartMs >= 0L) {
         long t = System.currentTimeMillis() - shakeStartMs;
         long end = Math.max(1L, shakeEndMs);
         if (t >= end) {
            shakeStartMs = -1L;
         } else {
            float left = 1.0F - (float)t / (float)end;
            float amount = shakeAmount * (float)Math.pow(left, 1.0);
            CoopCameraShakeHandler.shake(amount * shakeFalloff, Math.min(100L, end - t));
         }
      }
   }

   private static int frameIndex() {
      if (impactStartMs < 0L) {
         return -1;
      }

      long elapsed = System.currentTimeMillis() - impactStartMs;
      return elapsed >= 0L && elapsed < runFrames.length * runFrameMs ? (int)(elapsed / runFrameMs) : -1;
   }

   public static Identifier currentPostEffect() {
      if (!CoopClientSettings.get().impactFramesEnabled) {
         if (impactStartMs >= 0L) {
            impactStartMs = -1L;
            CoopImpactHandler.playing = false;
         }

         gradeEndTick = -1;
         return null;
      } else {
         int frame = frameIndex();
         if (frame >= 0) {
            CoopImpactHandler.tick();
            return runChrome[Math.min(frame, runChrome.length - 1)] ? CHROME_ID : null;
         } else {
            return clientTicks >= gradeStartTick && clientTicks < gradeEndTick ? GRADE_ID : null;
         }
      }
   }

   private static void kickCamera(long durationMs) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
         mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
         cameraSwitched = true;
      }

      cameraRestoreAtMs = System.currentTimeMillis() + durationMs;
   }

   private static void tickKickCamera() {
      if (cameraSwitched && System.currentTimeMillis() >= cameraRestoreAtMs) {
         restoreCamera();
      }
   }

   private static void restoreCamera() {
      if (cameraSwitched) {
         cameraSwitched = false;
         Minecraft mc = Minecraft.getInstance();
         if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
         }
      }
   }

   private static void pollRedap() {
      if (redapCloseAt >= 0L) {
         Minecraft mc = Minecraft.getInstance();
         long now = System.currentTimeMillis();
         if (now > redapCloseAt) {
            redapCloseAt = -1L;
         } else {
            boolean down = dapKeyHeld(mc);
            boolean pressed = down && !redapLastDown;
            redapLastDown = down;
            if (pressed && now >= redapOpenAt - 80L) {
               ClientPlayNetworking.send(new BlackFlashRedap.PressPayload());
               redapCloseAt = -1L;
            }
         }
      }
   }

   private static boolean dapKeyHeld(Minecraft mc) {
      KeyMapping key = ChargedDapClientHandler.getChargedDapKey();
      if (key != null && mc.getWindow() != null) {
         int code = KeyBindingHelper.getBoundKeyOf(key).getValue();
         if (code < 0) {
            return false;
         }

         long win = mc.getWindow().handle();
         return com.cooptest.platform.ClientInputs.down(KeyBindingHelper.getBoundKeyOf(key));
      } else {
         return false;
      }
   }

   public static int ticks() {
      return clientTicks;
   }

   private static void reset() {
      impactStartMs = -1L;
      redapCloseAt = -1L;
      gradeStartTick = -1;
      gradeEndTick = -1;
      shakeStartMs = -1L;
      endSilence();
      restoreCamera();
      BlackFlashRenderer.clear();
   }

   private BlackFlashClient() {
   }
}
