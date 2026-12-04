package com.cooptest.platform;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ServerPlayNetworking {
   static final Map<Identifier, ServerPlayNetworking.PlayPayloadHandler<?>> HANDLERS = new ConcurrentHashMap<>();

   public static <T extends CustomPacketPayload> boolean registerGlobalReceiver(Type<T> id, ServerPlayNetworking.PlayPayloadHandler<T> handler) {
      HANDLERS.put(id.id(), handler);
      return true;
   }

   public static void send(ServerPlayer player, CustomPacketPayload payload) {
      if (player != null && player.connection != null) {
         PacketDistributor.sendToPlayer(player, payload, new CustomPacketPayload[0]);
      }
   }

   static <T extends CustomPacketPayload> void dispatch(T payload, ServerPlayer player) {
      ServerPlayNetworking.PlayPayloadHandler<T> h = (ServerPlayNetworking.PlayPayloadHandler<T>)HANDLERS.get(payload.type().id());
      if (h != null && player != null) {
         final MinecraftServer server = player.level().getServer();
         h.receive(payload, new ServerPlayNetworking.Context() {
            @Override
            public ServerPlayer player() {
               return player;
            }

            @Override
            public MinecraftServer server() {
               return server;
            }

            @Override
            public PacketSender responseSender() {
               return p -> ServerPlayNetworking.send(player, p);
            }
         });
      }
   }

   private ServerPlayNetworking() {
   }

   public interface Context {
      ServerPlayer player();

      MinecraftServer server();

      PacketSender responseSender();
   }

   @FunctionalInterface
   public interface PlayPayloadHandler<T extends CustomPacketPayload> {
      void receive(T var1, ServerPlayNetworking.Context var2);
   }
}
