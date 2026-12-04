package com.cooptest.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Captures transport only for explicitly watched fixture players. */
final class TestPackets {
    private static final Map<UUID, List<Packet<?>>> watched = new HashMap<>();
    private static final Map<UUID, java.util.function.Consumer<Packet<?>>> observers = new HashMap<>();

    static void watch(UUID id) { watched.put(id, new ArrayList<>()); }
    static void forget(UUID id) { watched.remove(id); observers.remove(id); }
    static void observe(UUID id, java.util.function.Consumer<Packet<?>> observer) { observers.put(id, observer); }
    static void capture(UUID id, Packet<?> packet) {
        var packets = watched.get(id);
        if (packets != null) packets.add(packet);
        var observer = observers.get(id);
        if (observer != null) observer.accept(packet);
    }
    static <T extends CustomPacketPayload> List<T> received(UUID id, Class<T> type) {
        return watched.getOrDefault(id, List.of()).stream().filter(ClientboundCustomPayloadPacket.class::isInstance)
            .map(ClientboundCustomPayloadPacket.class::cast).map(ClientboundCustomPayloadPacket::payload)
            .filter(type::isInstance).map(type::cast).toList();
    }
    static <T extends Packet<?>> List<T> packets(UUID id, Class<T> type) {
        return watched.getOrDefault(id, List.of()).stream().filter(type::isInstance).map(type::cast).toList();
    }
    private TestPackets() {}
}
