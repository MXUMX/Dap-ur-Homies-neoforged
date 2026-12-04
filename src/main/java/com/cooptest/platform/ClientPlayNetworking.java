package com.cooptest.platform;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClientPlayNetworking {
   static final Map<Identifier, ClientPlayNetworking.PlayPayloadHandler<?>> HANDLERS = new ConcurrentHashMap<>();

   public static <T extends CustomPacketPayload> boolean registerGlobalReceiver(Type<T> id, ClientPlayNetworking.PlayPayloadHandler<T> handler) {
      HANDLERS.put(id.id(), handler);
      return true;
   }

   public static void send(CustomPacketPayload payload) {
      if (Minecraft.getInstance().getConnection() != null) {
         net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload, new CustomPacketPayload[0]);
      }
   }

   static <T extends CustomPacketPayload> void dispatch(T payload) {
      ClientPlayNetworking.PlayPayloadHandler<T> h = (ClientPlayNetworking.PlayPayloadHandler<T>)HANDLERS.get(payload.type().id());
      if (h != null) {
         final Minecraft mc = Minecraft.getInstance();
         h.receive(payload, new ClientPlayNetworking.Context() {
            @Override
            public Minecraft client() {
               return mc;
            }

            @Override
            public LocalPlayer player() {
               return mc.player;
            }

            @Override
            public PacketSender responseSender() {
               return ClientPlayNetworking::send;
            }
         });
      }
   }

   private ClientPlayNetworking() {
   }

   public interface Context {
      Minecraft client();

      LocalPlayer player();

      PacketSender responseSender();
   }

   @FunctionalInterface
   public interface PlayPayloadHandler<T extends CustomPacketPayload> {
      void receive(T var1, ClientPlayNetworking.Context var2);
   }
}
