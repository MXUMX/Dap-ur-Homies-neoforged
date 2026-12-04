package com.cooptest;

import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.PlayerLookup;
import com.cooptest.platform.ServerPlayNetworking;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class HuddleFx {
   public static final int STATE = 0;
   public static final int TAP = 1;
   public static final int SUCCESS = 2;
   public static final int FAIL = 3;
   public static final int END = 4;
   public static final int BEACON_ON = 5;
   public static final int BEACON_OFF = 6;
   public static final int SYNC = 7;
   public static final int BREAK = 8;
   public static final double RANGE = 96.0;

   public static void registerPayloads() {
      PayloadTypeRegistry.playS2C().register(HuddleFx.FxPayload.ID, HuddleFx.FxPayload.CODEC);
   }

   public static void send(ServerLevel world, Vec3 pos, int kind, long id, int arg) {
      send(world, pos, kind, id, arg, null);
   }

   public static void send(ServerLevel world, Vec3 pos, int kind, long id, int arg, UUID who) {
      if (world != null && pos != null) {
         HuddleFx.FxPayload p = new HuddleFx.FxPayload(
            kind, id, pos.x, pos.y, pos.z, arg, who == null ? 0L : who.getMostSignificantBits(), who == null ? 0L : who.getLeastSignificantBits()
         );

         for (ServerPlayer pl : PlayerLookup.around(world, pos, 96.0)) {
            ServerPlayNetworking.send(pl, p);
         }
      }
   }

   private HuddleFx() {
   }

   public record FxPayload(int kind, long id, double x, double y, double z, int arg, long whoMost, long whoLeast) implements CustomPacketPayload {
      public static final Type<HuddleFx.FxPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "huddle_fx"));
      public static final StreamCodec<FriendlyByteBuf, HuddleFx.FxPayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> {
            buf.writeByte(p.kind());
            buf.writeLong(p.id());
            buf.writeDouble(p.x());
            buf.writeDouble(p.y());
            buf.writeDouble(p.z());
            buf.writeVarInt(p.arg());
            buf.writeLong(p.whoMost());
            buf.writeLong(p.whoLeast());
         },
         buf -> new HuddleFx.FxPayload(
            buf.readByte(), buf.readLong(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readLong(), buf.readLong()
         )
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }
}
