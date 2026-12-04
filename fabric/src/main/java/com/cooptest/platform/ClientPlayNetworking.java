package com.cooptest.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class ClientPlayNetworking {
    private static final java.util.Map<net.minecraft.resources.Identifier, PlayPayloadHandler<?>> HANDLERS = new java.util.concurrent.ConcurrentHashMap<>();
    public static <T extends CustomPacketPayload> boolean registerGlobalReceiver(CustomPacketPayload.Type<T> id, PlayPayloadHandler<T> handler) {
        boolean registered = net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(id, (payload, context) ->
                handler.receive(payload, new Context() {
                    public Minecraft client() { return context.client(); }
                    public LocalPlayer player() { return context.player(); }
                    public PacketSender responseSender() { return ClientPlayNetworking::send; }
                }));
        if (registered) HANDLERS.put(id.id(), handler);
        return registered;
    }
    public static void send(CustomPacketPayload payload) { net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(payload); }
    public interface Context {
        Minecraft client();
        LocalPlayer player();
        PacketSender responseSender();
    }
    @FunctionalInterface public interface PlayPayloadHandler<T extends CustomPacketPayload> { void receive(T payload, Context context); }
    private ClientPlayNetworking() {}
}
