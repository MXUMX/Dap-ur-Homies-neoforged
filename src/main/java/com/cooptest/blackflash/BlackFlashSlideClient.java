package com.cooptest.blackflash;

import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.KeyBindingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;


@Environment(EnvType.CLIENT)
public final class BlackFlashSlideClient {
   private static boolean sliding = false;
   private static long startMs = 0L;
   private static long durationMs = 0L;
   private static float startSpeed = 0.0F;
   private static float fadePower = 1.0F;
   private static float fovKick = 0.0F;
   private static final long FOV_ATTACK_MS = 120L;
   private static boolean lastAttackDown = false;

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(BlackFlashTodo.SlidePayload.ID, (payload, context) -> context.client().execute(() -> {
         sliding = payload.active();
         if (sliding) {
            startMs = System.currentTimeMillis();
            durationMs = payload.durationMs();
            startSpeed = payload.startSpeed();
            fadePower = payload.fadePower();
            fovKick = payload.fovKick();
            lastAttackDown = attackHeld(context.client());
            if (context.client().player != null) {
               BlackFlashFluidWalk.set(context.client().player.getUUID(), payload.onWater(), payload.onLava());
            }
         } else {
            BlackFlashFluidWalk.clear();
         }
      }));
      ClientTickEvents.START_CLIENT_TICK.register(BlackFlashSlideClient::drive);
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(BlackFlashSlideClient::stop));
   }

   private static void stop() {
      sliding = false;
      BlackFlashFluidWalk.clear();
   }

   public static float fovMultiplier() {
      if (sliding && !(fovKick <= 0.0F)) {
         long t = System.currentTimeMillis() - startMs;
         float f = (float)t / (float)Math.max(1L, durationMs);
         if (f >= 1.0F) {
            return 1.0F;
         }

         float attack = Math.min(1.0F, (float)t / 120.0F);
         float ease = 1.0F - (1.0F - attack) * (1.0F - attack);
         float speed = (float)Math.pow(1.0F - f, Math.max(0.2F, fadePower));
         double scale = (Double)Minecraft.getInstance().options.fovEffectScale().get();
         return 1.0F + fovKick * ease * speed * (float)scale;
      } else {
         return 1.0F;
      }
   }

   public static boolean isSliding() {
      return sliding;
   }

   private static void drive(Minecraft client) {
      if (sliding) {
         LocalPlayer player = client.player;
         if (player == null) {
            stop();
         } else {
            float f = (float)(System.currentTimeMillis() - startMs) / (float)Math.max(1L, durationMs);
            if (f >= 1.0F) {
               stop();
            } else {
               float speed = startSpeed * (float)Math.pow(1.0F - f, fadePower);
               double yaw = Math.toRadians(player.getYRot());
               Vec3 v = player.getDeltaMovement();
               player.setDeltaMovement(-Math.sin(yaw) * speed, v.y, Math.cos(yaw) * speed);
               boolean down = attackHeld(client);
               if (down && !lastAttackDown) {
                  HitResult hit = client.hitResult;
                  if (hit == null || hit.getType() != Type.ENTITY) {
                     ClientPlayNetworking.send(new BlackFlashTodo.SlideMissPayload());
                  }
               }

               lastAttackDown = down;
            }
         }
      }
   }

   private static boolean attackHeld(Minecraft mc) {
      int code = KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack).getValue();
      if (code < 0) {
         return false;
      }

      long win = mc.getWindow().handle();
      return com.cooptest.platform.ClientInputs.down(KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack));
   }

   private BlackFlashSlideClient() {
   }
}
