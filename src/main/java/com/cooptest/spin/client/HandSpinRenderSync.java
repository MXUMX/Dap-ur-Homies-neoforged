package com.cooptest.spin.client;

import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.WorldRenderEvents;
import com.cooptest.spin.HandSpinHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class HandSpinRenderSync {
   private static final int OBSERVER_STALE_TICKS = 6;
   private static final Map<UUID, Track> tracks = new HashMap<>();

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(HandSpinHandler.HandSpinSyncPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (ctx.client().player == null || !Double.isFinite(payload.angle()) || !Double.isFinite(payload.angularVel())) return;
         UUID local = ctx.client().player.getUUID();
         for (var track : tracks.values()) {
            if (local.equals(track.p1Id) || local.equals(track.p2Id)) {
               track.correctionRemaining = payload.angle() - track.angle;
               track.angularVel = payload.angularVel();
               track.ticksSinceSync = 0;
               HandSpinClientHandler.noteServerSignal();
            }
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(HandSpinHandler.HandSpinObserverPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         var track = tracks.computeIfAbsent(payload.p1(), id -> new Track(payload.p1(), payload.p2(), payload.angle()));
         track.center = new Vec3(payload.centerX(), payload.centerY(), payload.centerZ());
         track.p1Lift = payload.p1Lift();
         track.p2Lift = payload.p2Lift();
         track.correctionRemaining = payload.angle() - track.angle;
         track.angularVel = payload.angularVel();
         track.ticksSinceSync = 0;
         if (ctx.client().player != null && (ctx.client().player.getUUID().equals(payload.p1())
               || ctx.client().player.getUUID().equals(payload.p2()))) HandSpinClientHandler.noteServerSignal();
      }));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         var iterator = tracks.values().iterator();
         while (iterator.hasNext()) {
            var track = iterator.next();
            if (++track.ticksSinceSync > OBSERVER_STALE_TICKS) iterator.remove();
            else {
               double step = track.correctionRemaining * 0.5 / 3;
               track.correctionRemaining -= step;
               track.angle += track.angularVel + step;
               apply(client, track, 0, true);
            }
         }
      });
      WorldRenderEvents.START.register(ctx -> {
         var client = Minecraft.getInstance();
         float delta = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
         for (var track : tracks.values()) apply(client, track, delta, false);
      });
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
   }

   public static void clear() { tracks.clear(); }

   private static void apply(Minecraft client, Track track, float tickDelta, boolean isTick) {
      if (client == null || client.level == null || track.center == null) return;
      double angle = track.angle + track.angularVel * tickDelta;
      Player p1 = client.level.getPlayerByUUID(track.p1Id);
      Player p2 = client.level.getPlayerByUUID(track.p2Id);
      if (p1 != null) place(client, track, p1, angle, track.p1Lift, isTick);
      if (p2 != null) place(client, track, p2, angle + Math.PI, track.p2Lift, isTick);
   }

   private static void place(Minecraft client, Track track, Player player, double angle, double lift, boolean isTick) {
      double x = track.center.x + Math.cos(angle) * 0.75;
      double z = track.center.z + Math.sin(angle) * 0.75;
      double y = track.center.y + lift;
      float yaw = (float)Math.toDegrees(Math.atan2(Math.cos(angle), -Math.sin(angle)));
      if (player == client.player) {
         if (isTick) {
            player.setPos(x, y, z);
            if (track.lastLocalPos != null) {
               player.xo = player.xOld = track.lastLocalPos.x;
               player.yo = player.yOld = track.lastLocalPos.y;
               player.zo = player.zOld = track.lastLocalPos.z;
            }
            track.lastLocalPos = new Vec3(x, y, z);
         }
      } else {
         if (isTick) player.snapTo(x, y, z, yaw, player.getXRot());
         player.setPos(x, y, z);
         player.xo = player.xOld = x;
         player.yo = player.yOld = y;
         player.zo = player.zOld = z;
         HandSpinClientHandler.applyLockedYaw(player, yaw);
      }
   }

   public static boolean isActive() { return !tracks.isEmpty(); }

   private static final class Track {
      final UUID p1Id, p2Id;
      Vec3 center, lastLocalPos;
      double angle, angularVel, p1Lift, p2Lift, correctionRemaining;
      int ticksSinceSync;
      Track(UUID p1Id, UUID p2Id, double angle) {
         this.p1Id = p1Id; this.p2Id = p2Id; this.angle = angle;
      }
   }
}
