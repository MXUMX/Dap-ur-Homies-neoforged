package com.cooptest.client;

import com.cooptest.BonkHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;

public class BonkClientHandler {
   private static KeyMapping keyBonk;
   private static boolean movementLocked = false;
   private static float pendingYawDelta = 0.0F;
   private static float pendingPitchDelta = 0.0F;
   private static boolean jerkPending = false;

   public static void register() {
      keyBonk = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.cooptest.bonk", com.cooptest.platform.ClientInputs.KEYBOARD, com.mojang.blaze3d.platform.InputConstants.KEY_L, com.cooptest.platform.KeyBindingHelper.CATEGORY));
      ClientPlayNetworking.registerGlobalReceiver(
         BonkHandler.BonkMoveLockPayload.ID, (payload, context) -> context.client().execute(() -> movementLocked = payload.locked())
      );
      ClientPlayNetworking.registerGlobalReceiver(BonkHandler.BonkCameraPayload.ID, (payload, context) -> context.client().execute(() -> {
         pendingYawDelta = payload.deltaYaw();
         pendingPitchDelta = payload.deltaPitch();
         jerkPending = true;
      }));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player != null) {
            while (keyBonk.consumeClick()) {
               ClientPlayNetworking.send(new BonkHandler.BonkLKeyPayload());
            }

            if (movementLocked) {
               client.player.setDeltaMovement(0.0, client.player.getDeltaMovement().y, 0.0);
            }

            if (jerkPending && client.player != null) {
               jerkPending = false;
               client.player.setYRot(client.player.getYRot() + pendingYawDelta);
               client.player.setXRot(Math.max(-90.0F, Math.min(90.0F, client.player.getXRot() + pendingPitchDelta)));
            }
         }
      });
   }

   public static boolean isMovementLocked() {
      return movementLocked;
   }

   public static void reset() {
      movementLocked = false;
      jerkPending = false;
   }
}
