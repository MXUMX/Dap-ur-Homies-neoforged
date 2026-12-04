package com.cooptest.platform;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class PayloadTypeRegistry {
    private static final PayloadTypeRegistry S2C = new PayloadTypeRegistry(true), C2S = new PayloadTypeRegistry(false);
    private final boolean clientbound;
    final List<Entry> entries = new ArrayList<>();
    private PayloadTypeRegistry(boolean clientbound) { this.clientbound = clientbound; }
    public static PayloadTypeRegistry playS2C() { return S2C; }
    public static PayloadTypeRegistry playC2S() { return C2S; }
    public <T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T> id, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        if (entries.stream().anyMatch(entry -> entry.id().equals(id))) return;
        var registry = clientbound ? net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
                : net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay();
        registry.register(id, codec);
        entries.add(new Entry(id, codec));
    }
    public record Entry(CustomPacketPayload.Type<? extends CustomPacketPayload> id,
                        StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload> codec) {}
}
