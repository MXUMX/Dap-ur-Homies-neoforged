package com.cooptest.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

public final class ServerPlayConnectionEvents {
   public static final Event<ServerPlayConnectionEvents.Join> JOIN = new Event<>();
   public static final Event<ServerPlayConnectionEvents.Disconnect> DISCONNECT = new Event<>();

   private ServerPlayConnectionEvents() {
   }

   @FunctionalInterface
   public interface Disconnect {
      void onPlayDisconnect(ServerGamePacketListenerImpl var1, MinecraftServer var2);
   }

   @FunctionalInterface
   public interface Join {
      void onPlayReady(ServerGamePacketListenerImpl var1, PacketSender var2, MinecraftServer var3);
   }
}
