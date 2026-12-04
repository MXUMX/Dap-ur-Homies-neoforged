package com.cooptest.client;

import com.cooptest.SitHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

public class SitClientHandler {
   private static boolean wasFHeld = false;

   public static void register() {
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player != null && com.cooptest.platform.ClientAccess.screen(client) == null) {
            boolean fHeld = com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_F);
            if (fHeld != wasFHeld) {
               wasFHeld = fHeld;
               ClientPlayNetworking.send(new SitHandler.SitFHoldPayload(fHeld));
            }
         }
      });
   }
}
