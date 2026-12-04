package com.cooptest.platform;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public final class PayloadTypeRegistry {
   private static final PayloadTypeRegistry S2C = new PayloadTypeRegistry();
   private static final PayloadTypeRegistry C2S = new PayloadTypeRegistry();
   final List<PayloadTypeRegistry.Entry> entries = new ArrayList<>();

   public static PayloadTypeRegistry playS2C() {
      return S2C;
   }

   public static PayloadTypeRegistry playC2S() {
      return C2S;
   }

   public <T extends CustomPacketPayload> void register(Type<T> id, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
      for (PayloadTypeRegistry.Entry e : this.entries) {
         if (e.id().id().equals(id.id())) {
            return;
         }
      }

      this.entries.add(new PayloadTypeRegistry.Entry(id, codec));
   }

   static List<PayloadTypeRegistry.Entry> s2c() {
      return S2C.entries;
   }

   static List<PayloadTypeRegistry.Entry> c2s() {
      return C2S.entries;
   }

   private PayloadTypeRegistry() {
   }

   public record Entry(Type<? extends CustomPacketPayload> id, StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload> codec) {
   }
}
