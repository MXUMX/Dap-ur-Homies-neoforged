package com.cooptest.meme;

import com.cooptest.client.CoopImpactHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

public class SpinYeetClientHandler {
   private static KeyMapping spinYeetKey;
   private static boolean wasHeld = false;
   private static boolean weAreGrabber = false;
   private static boolean weAreGrabbed = false;
   private static UUID localGrabberUUID = null;
   private static UUID localGrabbedUUID = null;
   private static volatile float cameraRollDegrees = 0.0F;

   public static void register() {
      spinYeetKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.coopmoves.spin_yeet", com.cooptest.platform.ClientInputs.KEYBOARD, com.mojang.blaze3d.platform.InputConstants.KEY_M, com.cooptest.platform.KeyBindingHelper.CATEGORY));
      ClientPlayNetworking.registerGlobalReceiver(SpinYeetGrabberYawPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (ctx.client().player != null && weAreGrabber) {
            ctx.client().player.setYRot(ctx.client().player.getYRot() + payload.yawDelta());
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(
         SpinYeetImpactPayload.ID, (payload, ctx) -> ctx.client().execute(() -> CoopImpactHandler.start(CoopImpactHandler.PERFECT_DAP_SEQUENCE, 33L, true))
      );
      ClientPlayNetworking.registerGlobalReceiver(SpinYeetStartPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (ctx.client().player != null) {
            UUID localUUID = ctx.client().player.getUUID();
            if (!localUUID.equals(payload.grabberUUID()) && !localUUID.equals(payload.grabbedUUID())) return;
            localGrabberUUID = payload.grabberUUID();
            localGrabbedUUID = payload.grabbedUUID();
            weAreGrabber = localUUID.equals(localGrabberUUID);
            weAreGrabbed = localUUID.equals(localGrabbedUUID);
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(SpinYeetCameraPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (weAreGrabbed) cameraRollDegrees = payload.rollDegrees();
      }));
      ClientPlayNetworking.registerGlobalReceiver(SpinYeetEndPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (payload.grabbedUUID().equals(localGrabbedUUID)) clear();
      }));
      com.cooptest.platform.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player != null && client.level != null) {
            if (com.cooptest.platform.ClientAccess.screen(client) == null) {
               long windowHandle = client.getWindow().handle();
               boolean isHeld = spinYeetKey.isDown();
               if (isHeld && !wasHeld) {
                  System.out.println("[SpinYeet-DEBUG] M pressed");
                  onMPressed(client);
               } else if (!isHeld && wasHeld) {
                  System.out.println("[SpinYeet-DEBUG] M released, weAreGrabber=" + weAreGrabber);
                  onMReleased();
               }

               wasHeld = isHeld;
            }
         }
      });
   }

   private static void onMPressed(Minecraft client) {
      if (client.player != null && client.level != null) {
         AABB searchBox = client.player.getBoundingBox().inflate(2.0);
         List<LivingEntity> nearby = client.level.getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != client.player && e.isAlive());
         System.out.println("[SpinYeet-DEBUG] M pressed — nearby entities in 2-block box: " + nearby.size());
         if (nearby.isEmpty()) {
            System.out.println("[SpinYeet-DEBUG] No target found, aborting grab");
         } else {
            nearby.sort(Comparator.comparingDouble(e -> e.distanceToSqr(client.player)));
            Entity target = (Entity)nearby.get(0);
            System.out
               .println(
                  "[SpinYeet-DEBUG] Sending grab for target="
                     + target.getName().getString()
                     + " dist="
                     + String.format("%.2f", Math.sqrt(target.distanceToSqr(client.player)))
               );
            ClientPlayNetworking.send(new SpinYeetGrabPayload(target.getUUID()));
         }
      }
   }

   private static void onMReleased() {
      if (weAreGrabber) {
         ClientPlayNetworking.send(new SpinYeetReleasePayload());
      }
   }

   public static float getCameraRoll() {
      return cameraRollDegrees;
   }

   private static void clear() {
      cameraRollDegrees = 0.0F;
      weAreGrabber = false;
      weAreGrabbed = false;
      localGrabberUUID = null;
      localGrabbedUUID = null;
      wasHeld = false;
   }
}
