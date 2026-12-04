package com.cooptest.client;

import com.cooptest.DivineFlamCombo;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;

public class DivineFlamComboClient {
   private static KeyMapping divineFlameKey;
   private static long divineFlameEndTime = 0L;

   public static void register() {
      divineFlameKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.cooptest.divine_flame", com.cooptest.platform.ClientInputs.KEYBOARD, com.mojang.blaze3d.platform.InputConstants.KEY_J, com.cooptest.platform.KeyBindingHelper.CATEGORY));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (divineFlameKey.consumeClick()) {
            ClientPlayNetworking.send(new DivineFlamCombo.DivineJPressPayload());
            divineFlameEndTime = System.currentTimeMillis() + 3000L;
         }
      });
      ClientPlayNetworking.registerGlobalReceiver(
         DivineFlamCombo.DivineStartPayload.ID, (payload, context) -> context.client().execute(() -> divineFlameEndTime = System.currentTimeMillis() + 1460L)
      );
   }

   public static boolean isLocalPlayerInCombo() {
      return System.currentTimeMillis() < divineFlameEndTime;
   }

   public static boolean onHighFivePress() {
      return false;
   }
}
