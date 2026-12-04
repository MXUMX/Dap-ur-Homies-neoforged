package com.cooptest.platform;

import net.minecraft.server.MinecraftServer;

public final class ServerTickEvents {
   public static final Event<ServerTickEvents.EndTick> END_SERVER_TICK = new Event<>();
   public static final Event<ServerTickEvents.StartTick> START_SERVER_TICK = new Event<>();

   private ServerTickEvents() {
   }

   @FunctionalInterface
   public interface EndTick {
      void onEndTick(MinecraftServer var1);
   }

   @FunctionalInterface
   public interface StartTick {
      void onStartTick(MinecraftServer var1);
   }
}
