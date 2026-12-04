package com.cooptest.platform;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class PlayerLookup {
   public static Collection<ServerPlayer> all(MinecraftServer server) {
      return server == null ? List.of() : new ArrayList<>(server.getPlayerList().getPlayers());
   }

   public static Collection<ServerPlayer> world(ServerLevel world) {
      return world == null ? List.of() : new ArrayList<>(world.players());
   }

   public static Collection<ServerPlayer> tracking(Entity entity) {
      if (entity != null && entity.level() instanceof ServerLevel sw) {
         double var7 = (sw.getServer().getPlayerList().getViewDistance() + 1) * 16.0;
         ArrayList out = new ArrayList();

         for (ServerPlayer p : sw.players()) {
            if (p != entity && p.distanceToSqr(entity) <= var7 * var7) {
               out.add(p);
            }
         }

         return out;
      } else {
         return List.of();
      }
   }

   public static Collection<ServerPlayer> around(ServerLevel world, Vec3 pos, double radius) {
      if (world != null && pos != null) {
         List<ServerPlayer> out = new ArrayList<>();

         for (ServerPlayer p : world.players()) {
            if (p.distanceToSqr(pos) <= radius * radius) {
               out.add(p);
            }
         }

         return out;
      } else {
         return List.of();
      }
   }

   private PlayerLookup() {
   }
}
