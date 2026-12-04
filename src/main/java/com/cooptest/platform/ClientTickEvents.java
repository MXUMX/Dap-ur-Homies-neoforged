package com.cooptest.platform;

import net.minecraft.client.Minecraft;

public final class ClientTickEvents {
   public static final Event<ClientTickEvents.EndTick> END_CLIENT_TICK = new Event<>();
   public static final Event<ClientTickEvents.StartTick> START_CLIENT_TICK = new Event<>();

   private ClientTickEvents() {
   }

   @FunctionalInterface
   public interface EndTick {
      void onEndTick(Minecraft var1);
   }

   @FunctionalInterface
   public interface StartTick {
      void onStartTick(Minecraft var1);
   }
}
