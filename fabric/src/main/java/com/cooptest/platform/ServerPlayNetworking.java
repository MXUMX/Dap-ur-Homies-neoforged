package com.cooptest.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ServerPlayNetworking {
    public static <T extends CustomPacketPayload> boolean registerGlobalReceiver(CustomPacketPayload.Type<T> id, PlayPayloadHandler<T> handler) {
        return net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(id, (payload, context) ->
                handler.receive(payload, new Context() {
                    public MinecraftServer server() { return context.server(); }
                    public ServerPlayer player() { return context.player(); }
                    public PacketSender responseSender() { return reply -> send(context.player(), reply); }
                }));
    }
    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player != null && player.connection != null) net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
    }
    public interface Context {
        MinecraftServer server();
        ServerPlayer player();
        PacketSender responseSender();
    }
    @FunctionalInterface public interface PlayPayloadHandler<T extends CustomPacketPayload> { void receive(T payload, Context context); }
    private ServerPlayNetworking() {}
}
