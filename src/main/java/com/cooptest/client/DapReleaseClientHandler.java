package com.cooptest.client;

import com.cooptest.DapPositioning;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import net.minecraft.client.Minecraft;


public class DapReleaseClientHandler {
   private static final long RESEND_GAP_MS = 250L;
   private static long lastSentMs = 0L;

   public static void register() {
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player != null) {
            if (isInDapHit(client)) {
               long now = System.currentTimeMillis();
               if (now - lastSentMs >= 250L) {
                  if (wantsOut(client)) {
                     ClientPlayNetworking.send(new DapPositioning.DapReleasePayload());
                     lastSentMs = now;
                  }
               }
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> lastSentMs = 0L);
   }

   private static boolean isInDapHit(Minecraft client) {
      CoopAnimationHandler.AnimState s = CoopAnimationHandler.getAnimState(client.player.getUUID());
      return s == CoopAnimationHandler.AnimState.DAP_HIT
         || s == CoopAnimationHandler.AnimState.DAP_HIT_WEAK
         || s == CoopAnimationHandler.AnimState.PERFECT_DAP_HIT
         || s == CoopAnimationHandler.AnimState.FIRE_DAP_HIT;
   }

   private static boolean wantsOut(Minecraft client) {
      long win = client.getWindow().handle();
      return com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_W)
         || com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_A)
         || com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_S)
         || com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_D)
         || com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
   }
}
