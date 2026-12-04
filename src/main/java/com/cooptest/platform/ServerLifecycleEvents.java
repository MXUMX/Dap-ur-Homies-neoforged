package com.cooptest.platform;

import net.minecraft.server.MinecraftServer;

public final class ServerLifecycleEvents {
   public static final Event<ServerLifecycleEvents.ServerStarting> SERVER_STARTING = new Event<>();
   public static final Event<ServerLifecycleEvents.ServerStarted> SERVER_STARTED = new Event<>();
   public static final Event<ServerLifecycleEvents.ServerStopping> SERVER_STOPPING = new Event<>();
   public static final Event<ServerLifecycleEvents.ServerStopped> SERVER_STOPPED = new Event<>();

   private ServerLifecycleEvents() {
   }

   @FunctionalInterface
   public interface ServerStarted {
      void onServerStarted(MinecraftServer var1);
   }

   @FunctionalInterface
   public interface ServerStarting {
      void onServerStarting(MinecraftServer var1);
   }

   @FunctionalInterface
   public interface ServerStopped {
      void onServerStopped(MinecraftServer var1);
   }

   @FunctionalInterface
   public interface ServerStopping {
      void onServerStopping(MinecraftServer var1);
   }
}
