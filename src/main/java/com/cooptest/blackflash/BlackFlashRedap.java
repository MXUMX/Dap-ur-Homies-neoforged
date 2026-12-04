package com.cooptest.blackflash;

import com.cooptest.HighFiveHandler;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class BlackFlashRedap {
   public static final int MAX_LINKS = 4;
   private static final long OPEN_DELAY_MS = 130L;
   private static final long[] WINDOW_MS = new long[]{600L, 500L, 400L};
   private static final long[] SYNC_MS = new long[]{150L, 120L, 90L};
   private static final long PING_GRACE_MS = 100L;
   private static final long SPARK_EVERY_MS = 300L;
   private static final Map<UUID, BlackFlashRedap.Window> WINDOWS = new HashMap<>();

   static void registerPayloads() {
      PayloadTypeRegistry.playS2C().register(BlackFlashRedap.WindowPayload.ID, BlackFlashRedap.WindowPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(BlackFlashRedap.PressPayload.ID, BlackFlashRedap.PressPayload.CODEC);
   }

   static void register() {
      ServerPlayNetworking.registerGlobalReceiver(BlackFlashRedap.PressPayload.ID, (payload, ctx) -> ctx.server().execute(() -> onPress(ctx.player())));
      ServerTickEvents.END_SERVER_TICK.register(BlackFlashRedap::tick);
      ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
         BlackFlashRedap.Window w = WINDOWS.get(h.getPlayer().getUUID());
         if (w != null) {
            close(w);
         }
      });
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> WINDOWS.clear());
   }

   static void open(ServerPlayer a, ServerPlayer b, int landed, boolean counted) {
      if (landed < 4) {
         int i = Math.min(landed - 1, WINDOW_MS.length - 1);
         long now = System.currentTimeMillis();
         long opens = now + 130L;
         BlackFlashRedap.Window w = new BlackFlashRedap.Window(a, b, landed, counted, opens, opens + WINDOW_MS[i] + 100L, SYNC_MS[i]);
         WINDOWS.put(a.getUUID(), w);
         if (b != null) {
            WINDOWS.put(b.getUUID(), w);
         }

         BlackFlashRedap.WindowPayload payload = new BlackFlashRedap.WindowPayload(130L, WINDOW_MS[i]);
         ServerPlayNetworking.send(a, payload);
         if (b != null) {
            ServerPlayNetworking.send(b, payload);
         }
      }
   }

   private static void onPress(ServerPlayer p) {
      BlackFlashRedap.Window w = WINDOWS.get(p.getUUID());
      if (w != null) {
         long now = System.currentTimeMillis();
         if (now >= w.opensAt - 100L && now <= w.closesAt) {
            w.pressedAt.putIfAbsent(p.getUUID(), now);
            if (w.b == null) {
               go(w);
            } else {
               Long ta = w.pressedAt.get(w.a.getUUID());
               Long tb = w.pressedAt.get(w.b.getUUID());
               if (ta != null && tb != null) {
                  if (Math.abs(ta - tb) <= w.syncMs) {
                     go(w);
                  } else {
                     close(w);
                  }
               }
            }
         }
      }
   }

   private static void go(BlackFlashRedap.Window w) {
      close(w);
      BlackFlashDap.redapNext(w.a, w.b, w.landed + 1, w.counted);
   }

   private static void close(BlackFlashRedap.Window w) {
      WINDOWS.remove(w.a.getUUID());
      if (w.b != null) {
         WINDOWS.remove(w.b.getUUID());
      }
   }

   private static void tick(MinecraftServer server) {
      if (!WINDOWS.isEmpty()) {
         long now = System.currentTimeMillis();

         for (BlackFlashRedap.Window w : new HashSet<>(WINDOWS.values())) {
            if (now <= w.closesAt && !w.a.isRemoved() && (w.b == null || !w.b.isRemoved())) {
               if (now >= w.opensAt && now >= w.nextSparkAt) {
                  w.nextSparkAt = now + 300L;
                  sparkAtHands(w);
               }
            } else {
               close(w);
            }
         }
      }
   }

   private static void sparkAtHands(BlackFlashRedap.Window w) {
      ServerPlayer a = w.a;
      ServerLevel world = (ServerLevel)a.level();
      Vec3 center;
      Vec3 axis;
      double groundY;
      if (w.b == null) {
         Vec3 fwd = HighFiveHandler.horizontalForward(a);
         center = a.position().add(fwd.scale(1.5)).add(0.0, 1.2, 0.0);
         axis = fwd;
         groundY = a.getY();
      } else {
         if (a.level() != w.b.level()) {
            return;
         }

         Vec3 pa = a.position();
         Vec3 pb = w.b.position();
         center = pa.add(pb).scale(0.5).add(0.0, 1.2, 0.0);
         axis = new Vec3(pb.x - pa.x, 0.0, pb.z - pa.z);
         groundY = Math.min(pa.y, pb.y);
      }

      BlackFlashHandler.fire(world, center, groundY, axis, 2);
   }

   private BlackFlashRedap() {
   }

   public record PressPayload() implements CustomPacketPayload {
      public static final Type<BlackFlashRedap.PressPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_redap_press"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashRedap.PressPayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> {}, buf -> new BlackFlashRedap.PressPayload()
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private static final class Window {
      final ServerPlayer a;
      final ServerPlayer b;
      final int landed;
      final boolean counted;
      final long opensAt;
      final long closesAt;
      final long syncMs;
      final Map<UUID, Long> pressedAt = new HashMap<>();
      long nextSparkAt;

      Window(ServerPlayer a, ServerPlayer b, int landed, boolean counted, long opensAt, long closesAt, long syncMs) {
         this.a = a;
         this.b = b;
         this.landed = landed;
         this.counted = counted;
         this.opensAt = opensAt;
         this.closesAt = closesAt;
         this.syncMs = syncMs;
         this.nextSparkAt = opensAt;
      }

      boolean has(UUID id) {
         return this.a.getUUID().equals(id) || this.b != null && this.b.getUUID().equals(id);
      }
   }

   public record WindowPayload(long openInMs, long windowMs) implements CustomPacketPayload {
      public static final Type<BlackFlashRedap.WindowPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_redap_window"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashRedap.WindowPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
         buf.writeLong(p.openInMs());
         buf.writeLong(p.windowMs());
      }, buf -> new BlackFlashRedap.WindowPayload(buf.readLong(), buf.readLong()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }
}
