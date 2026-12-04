package com.cooptest;

import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class HuddleLook {
   public static void register() {
      PayloadTypeRegistry.playC2S().register(HuddleLook.LookPayload.ID, HuddleLook.LookPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(HuddleLook.LookSyncPayload.ID, HuddleLook.LookSyncPayload.CODEC);
      ServerPlayNetworking.registerGlobalReceiver(HuddleLook.LookPayload.ID, (payload, ctx) -> ctx.server().execute(() -> {
         ServerPlayer from = ctx.player();
         if (from != null && HuddleHandler.isInHuddle(from.getUUID())) {
            float yaw = clamp(payload.yaw(), -180.0F, 180.0F);
            float pitch = clamp(payload.pitch(), -90.0F, 90.0F);
            HuddleLook.LookSyncPayload out = new HuddleLook.LookSyncPayload(from.getUUID(), yaw, pitch);

            for (ServerPlayer p : ctx.server().getPlayerList().getPlayers()) {
               if (p != from) {
                  ServerPlayNetworking.send(p, out);
               }
            }
         }
      }));
   }

   private static float clamp(float v, float lo, float hi) {
      return Float.isNaN(v) ? 0.0F : Math.max(lo, Math.min(hi, v));
   }

   private HuddleLook() {
   }

   public record LookPayload(float yaw, float pitch) implements CustomPacketPayload {
      public static final Type<HuddleLook.LookPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "huddle_look"));
      public static final StreamCodec<FriendlyByteBuf, HuddleLook.LookPayload> CODEC = StreamCodec.ofMember((v, buf) -> {
         buf.writeFloat(v.yaw());
         buf.writeFloat(v.pitch());
      }, buf -> new HuddleLook.LookPayload(buf.readFloat(), buf.readFloat()));

      public Type<HuddleLook.LookPayload> type() {
         return ID;
      }
   }

   public record LookSyncPayload(UUID player, float yaw, float pitch) implements CustomPacketPayload {
      public static final Type<HuddleLook.LookSyncPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "huddle_look_sync"));
      public static final StreamCodec<FriendlyByteBuf, HuddleLook.LookSyncPayload> CODEC = StreamCodec.ofMember((v, buf) -> {
         buf.writeUUID(v.player());
         buf.writeFloat(v.yaw());
         buf.writeFloat(v.pitch());
      }, buf -> new HuddleLook.LookSyncPayload(buf.readUUID(), buf.readFloat(), buf.readFloat()));

      public Type<HuddleLook.LookSyncPayload> type() {
         return ID;
      }
   }
}
