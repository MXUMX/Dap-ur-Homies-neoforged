package com.cooptest.blackflash;

import com.cooptest.HighFiveHandler;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.PlayerLookup;
import com.cooptest.platform.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class BlackFlashHandler {
   public static final double HAND_HEIGHT = 1.2;
   static final double SOLO_DISTANCE = 1.5;
   private static final double BROADCAST_RADIUS = 96.0;
   private static final int INK_RAYS = 18;
   private static final double INK_SPEED = 0.55;
   private static final double SILENCE_RADIUS = 10.0;

   public static void silenceAround(ServerLevel world, Vec3 center, long durationMs) {
      if (BlackFlashConfig.get().blackFlashSilence) {
         BlackFlashHandler.SilencePayload payload = new BlackFlashHandler.SilencePayload(durationMs);

         for (ServerPlayer p : PlayerLookup.around(world, center, 10.0)) {
            ServerPlayNetworking.send(p, payload);
         }
      }
   }

   public static void registerPayloads() {
      PayloadTypeRegistry.playS2C().register(BlackFlashHandler.BlackFlashPayload.ID, BlackFlashHandler.BlackFlashPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(BlackFlashHandler.SilencePayload.ID, BlackFlashHandler.SilencePayload.CODEC);
      BlackFlashRedap.registerPayloads();
      BlackFlashTodo.registerPayloads();
   }

   public static void register() {
      BlackFlashDap.register();
      BlackFlashTodo.register();
      BlackFlashStats.register();
      BlackFlashRedap.register();
   }

   private static void testSparks(ServerPlayer player) {
      Vec3 fwd = HighFiveHandler.horizontalForward(player);
      Vec3 feet = player.position();
      Vec3 center = feet.add(fwd.scale(1.5)).add(0.0, 1.2, 0.0);
      fire((ServerLevel)player.level(), center, feet.y, fwd, 2);
   }

   private static int testSolo(CommandSourceStack source) {
      ServerPlayer player = source.getPlayer();
      if (player == null) {
         source.sendFailure(Component.literal("Run this as a player."));
         return 0;
      } else {
         BlackFlashDap.executeSolo(player);
         return 1;
      }
   }

   private static int testPair(CommandSourceStack source, ServerPlayer partner) {
      ServerPlayer player = source.getPlayer();
      if (player == null) {
         source.sendFailure(Component.literal("Run this as a player."));
         return 0;
      } else if (partner == player) {
         source.sendFailure(Component.literal("Pick someone else — or use /testblackflash on its own."));
         return 0;
      } else if (partner.level() != player.level()) {
         source.sendFailure(Component.literal("You're not in the same dimension."));
         return 0;
      } else {
         BlackFlashDap.execute(player, partner);
         return 1;
      }
   }

   public static void fire(ServerLevel world, Vec3 center, double groundY, Vec3 axis) {
      fire(world, center, groundY, axis, 0);
   }

   public static void fire(ServerLevel world, Vec3 center, double groundY, Vec3 axis, boolean flashOnly) {
      fire(world, center, groundY, axis, flashOnly ? 1 : 0);
   }

   public static void fire(ServerLevel world, Vec3 center, double groundY, Vec3 axis, int kind) {
      boolean flashOnly = kind == 1 || kind == 2;
      Vec3 a = new Vec3(axis.x, 0.0, axis.z);
      a = a.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : a.normalize();
      long seed = world.getRandom().nextLong();
      BlackFlashHandler.BlackFlashPayload payload = new BlackFlashHandler.BlackFlashPayload(
         center.x, center.y, center.z, groundY, (float)a.x, (float)a.z, seed, kind
      );

      for (ServerPlayer p : PlayerLookup.around(world, center, 96.0)) {
         ServerPlayNetworking.send(p, payload);
      }

      if (!flashOnly) {
         playSounds(world, center, kind);
      }

      if (kind != 2) {
         spawnParticles(world, center, a, kind);
      }
   }

   private static void playSounds(ServerLevel w, Vec3 c, int kind) {
      if (kind != 3 && kind != 4) {
         if (kind == 5) {
            w.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.2F);
         }

         w.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.6F, 0.9F);
         w.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.7F);
         w.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 2.0F, 0.7F);
         w.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.5F, 1.3F);
      } else {
         float pitch = kind == 3 ? 1.1F : 1.3F;
         w.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.2F, pitch);
         w.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.6F, pitch);
      }
   }

   private static void spawnParticles(ServerLevel w, Vec3 c, Vec3 axis, int kind) {
      boolean light = kind == 3 || kind == 4;
      int rays = light ? 6 : 18;
      Vec3 u = new Vec3(0.0, 1.0, 0.0);
      Vec3 v = new Vec3(-axis.z, 0.0, axis.x);

      for (int i = 0; i < rays; i++) {
         double t = (Math.PI * 2) * i / rays;
         Vec3 dir = u.scale(Math.cos(t)).add(v.scale(Math.sin(t)));
         w.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 0, dir.x, dir.y, dir.z, 0.55);
      }

      w.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, light ? 10 : 30, 0.15, 0.15, 0.15, 0.7);
      if (!light) {
         w.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 4, 0.1, 0.1, 0.1, 0.02);
      }
   }

   private BlackFlashHandler() {
   }

   public record BlackFlashPayload(double x, double y, double z, double groundY, float axisX, float axisZ, long seed, int kind) implements CustomPacketPayload {
      public static final int FULL = 0;
      public static final int FLASH_ONLY = 1;
      public static final int SPARKS = 2;
      public static final int CHAIN_2 = 3;
      public static final int CHAIN_3 = 4;
      public static final int CHAIN_4 = 5;
      public static final Type<BlackFlashHandler.BlackFlashPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashHandler.BlackFlashPayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> {
            buf.writeDouble(p.x());
            buf.writeDouble(p.y());
            buf.writeDouble(p.z());
            buf.writeDouble(p.groundY());
            buf.writeFloat(p.axisX());
            buf.writeFloat(p.axisZ());
            buf.writeLong(p.seed());
            buf.writeByte(p.kind());
         },
         buf -> new BlackFlashHandler.BlackFlashPayload(
            buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readLong(), buf.readByte()
         )
      );

      public static int forLink(int link) {
         return switch (link) {
            case 2 -> 3;
            case 3 -> 4;
            case 4 -> 5;
            default -> 0;
         };
      }

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record SilencePayload(long durationMs) implements CustomPacketPayload {
      public static final Type<BlackFlashHandler.SilencePayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_silence"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashHandler.SilencePayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> buf.writeLong(p.durationMs()), buf -> new BlackFlashHandler.SilencePayload(buf.readLong())
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }
}
