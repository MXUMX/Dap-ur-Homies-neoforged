package com.cooptest.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

public final class ClientPlayConnectionEvents {
   public static final Event<ClientPlayConnectionEvents.Join> JOIN = new Event<>();
   public static final Event<ClientPlayConnectionEvents.Disconnect> DISCONNECT = new Event<>();

   private ClientPlayConnectionEvents() {
   }

   @FunctionalInterface
   public interface Disconnect {
      void onPlayDisconnect(ClientPacketListener var1, Minecraft var2);
   }

   @FunctionalInterface
   public interface Join {
      void onPlayReady(ClientPacketListener var1, PacketSender var2, Minecraft var3);
   }
}
