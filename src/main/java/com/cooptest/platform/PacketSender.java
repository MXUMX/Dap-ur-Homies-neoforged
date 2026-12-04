package com.cooptest.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface PacketSender {
   void sendPacket(CustomPacketPayload var1);
}
