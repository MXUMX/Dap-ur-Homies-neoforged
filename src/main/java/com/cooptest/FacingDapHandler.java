package com.cooptest;

import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public class FacingDapHandler {
   private static final double FACING_DOT = 0.97;
   private static final long ANIM_P1_MS = 3958L;
   private static final long ANIM_P2_MS = 4083L;
   private static final long IMPACT_MS = 670L;
   private static final long IMPACT_FRAME_MS = 750L;
   private static final long AURA_END_MS = 3500L;
   private static final long AURA_TICK_MS = 60L;
   private static final double START_DIST = 2.5;
   private static final double TARGET_DIST = 1.3;
   private static final long APPROACH_MS = 420L;
   private static final int ANIM_P1 = 75;
   private static final int ANIM_P2 = 76;
   private static final int ANIM_NONE = 0;
   private static final Map<UUID, FacingDapHandler.FacingSession> sessions = new HashMap<>();

   public static void register() {
      ServerTickEvents.END_SERVER_TICK.register(FacingDapHandler::tick);
   }

   public static boolean areFacingEachOther(ServerPlayer p1, ServerPlayer p2) {
      Vec3 eyes1 = p1.getEyePosition();
      Vec3 eyes2 = p2.getEyePosition();
      Vec3 look1 = p1.getViewVector(1.0F);
      Vec3 look2 = p2.getViewVector(1.0F);
      Vec3 to2 = eyes2.subtract(eyes1).normalize();
      Vec3 to1 = eyes1.subtract(eyes2).normalize();
      double dot1 = look1.dot(to2);
      double dot2 = look2.dot(to1);
      return dot1 >= 0.97 && dot2 >= 0.97;
   }

   public static void start(ServerPlayer p1, ServerPlayer p2) {
      if (p1 == null || p2 == null || p1.getUUID().equals(p2.getUUID()) || p1.level() != p2.level()
            || !CoopMovesConfig.get().enableDap || !canStart(p1) || !canStart(p2)) return;
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      if (!sessions.containsKey(id1) && !sessions.containsKey(id2)) {
         FacingDapHandler.FacingSession s = new FacingDapHandler.FacingSession(p1, p2);
         sessions.put(id1, s);
         sessions.put(id2, s);
         ServerLevel world = p1.level();
         Vec3 mid = p1.position().add(p2.position()).scale(0.5);
         Vec3 flatDir = horizontalDirection(p1, p2);
         Vec3 startPos1 = mid.subtract(flatDir.scale(1.25));
         Vec3 startPos2 = mid.add(flatDir.scale(1.25));
         float yaw1 = (float)(-Math.toDegrees(Math.atan2(flatDir.x, flatDir.z)));
         float yaw2 = yaw1 + 180.0F;
         com.cooptest.neoforge.PlayerActions.teleport(p1, world, startPos1.x, p1.getY(), startPos1.z, Set.of(), yaw1, 0.0F);
         com.cooptest.neoforge.PlayerActions.teleport(p2, world, startPos2.x, p2.getY(), startPos2.z, Set.of(), yaw2, 0.0F);
         PoseNetworking.broadcastAnimState(p1, 75);
         PoseNetworking.broadcastAnimState(p2, 76);
         if (!s.owner.isCurrent()) { s.owner.cancel(); return; }
         ChargedDapHandler.freezeForSequence(p1, s.owner, ANIM_P2_MS);
         ChargedDapHandler.freezeForSequence(p2, s.owner, ANIM_P2_MS);
         s.owner.after(ANIM_P2_MS, () -> {
            s.owner.releaseFreeze();
            s.owner.resetAnimations();
         });
         s.owner.positioned();
         world.playSound(null, mid.x, mid.y + 1.0, mid.z, (SoundEvent)SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.2F, 1.8F);
         world.playSound(null, mid.x, mid.y + 1.0, mid.z, ModSounds.DAP_HIT, SoundSource.PLAYERS, 1.0F, 1.5F);
      }
   }

   private static boolean canStart(ServerPlayer player) {
      return player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player
         && player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle()
         && PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) == PoseState.NONE;
   }

   private static Vec3 horizontalDirection(ServerPlayer first, ServerPlayer second) {
      Vec3 delta = second.position().subtract(first.position());
      Vec3 flat = new Vec3(delta.x, 0, delta.z);
      return flat.lengthSqr() < 1.0E-8 ? new Vec3(1, 0, 0) : flat.normalize();
   }

   private static void tick(MinecraftServer server) {
      Set<FacingDapHandler.FacingSession> seen = Collections.newSetFromMap(new IdentityHashMap<>());

      for (FacingDapHandler.FacingSession s : new ArrayList<>(sessions.values())) {
         if (seen.add(s)) {
            tickSession(s, server);
         }
      }
   }

   private static void tickSession(FacingDapHandler.FacingSession s, MinecraftServer server) {
      ServerPlayer p1 = s.first;
      ServerPlayer p2 = s.second;
      if (p1.level().getServer() == server && s.owner.isCurrent()) {
         long elapsed = s.elapsed();
         ServerLevel world = p1.level();
         if (!s.approachComplete) {
            double t = Math.min(1.0, elapsed / (double)APPROACH_MS);
            double currentDist = 2.5 + -1.2 * t;
            Vec3 mid2 = p1.position().add(p2.position()).scale(0.5);
            Vec3 fd = horizontalDirection(p1, p2);
            double halfDist = currentDist * 0.5;
            Vec3 np1 = mid2.subtract(fd.scale(halfDist));
            Vec3 np2 = mid2.add(fd.scale(halfDist));
            com.cooptest.neoforge.PlayerActions.teleport(p1, world, np1.x, p1.getY(), np1.z, Set.of(), p1.getYRot(), 0.0F);
            com.cooptest.neoforge.PlayerActions.teleport(p2, world, np2.x, p2.getY(), np2.z, Set.of(), p2.getYRot(), 0.0F);
            s.approachComplete = t == 1.0;
         }

         if (!s.impactFired && elapsed >= 670L) {
            s.impactFired = true;
            s.auraActive = true;
            Vec3 mid = p1.position().add(p2.position()).scale(0.5).add(0.0, 1.2, 0.0);
            world.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 20, 0.4, 0.4, 0.4, 0.15);
            world.sendParticles(ParticleTypes.ENCHANTED_HIT, mid.x, mid.y, mid.z, 15, 0.3, 0.3, 0.3, 0.12);
            world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), mid.x, mid.y, mid.z, 2, 0.0, 0.0, 0.0, 0.0);
            world.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 12, 0.3, 0.3, 0.3, 0.1);
         }

         if (!s.impactFrameFired && elapsed >= 750L) {
            s.impactFrameFired = true;
            Vec3 mid = p1.position().add(p2.position()).scale(0.5).add(0.0, 1.2, 0.0);
            world.playSound(null, mid.x, mid.y, mid.z, ModSounds.PERFECT_DAP, SoundSource.PLAYERS, 1.5F, 1.0F);
            int ringPoints = 16;
            double ringRadius = 0.2;

            for (int pass = 0; pass < 3; pass++) {
               double r = ringRadius + pass * 1.2;

               for (int i = 0; i < ringPoints; i++) {
                  double angle = (Math.PI * 2) * i / ringPoints;
                  double px = mid.x + r * Math.cos(angle);
                  double pz = mid.z + r * Math.sin(angle);
                  world.sendParticles(ParticleTypes.END_ROD, px, mid.y, pz, 1, 0.0, 0.1, 0.0, 0.02);
                  world.sendParticles(ParticleTypes.CRIT, px, mid.y, pz, 1, 0.0, 0.05, 0.0, 0.01);
               }
            }

            world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), mid.x, mid.y, mid.z, 3, 0.05, 0.05, 0.05, 0.0);
            world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
            ServerPlayNetworking.send(p1, new ChargedDapHandler.FacingDapImpactPayload());
            ServerPlayNetworking.send(p2, new ChargedDapHandler.FacingDapImpactPayload());
         }

         if (s.auraActive && elapsed < 3500L) {
            long nowMs = System.currentTimeMillis();
            if (nowMs - s.lastAuraTick >= 60L) {
               s.lastAuraTick = nowMs;
               s.auraAngle += 0.3;
               float alpha = Math.max(0.0F, 1.0F - (float)(elapsed - 670L) / 2830.0F);
               int orbCount = Math.max(3, (int)(8.0F * alpha));
               double orbRadius = 0.65 + 0.1 * Math.sin(elapsed / 400.0);

               for (ServerPlayer tgt : new ServerPlayer[]{p1, p2}) {
                  Vec3 pp = tgt.position().add(0.0, 1.0, 0.0);

                  for (int i = 0; i < orbCount; i++) {
                     double a = s.auraAngle + (Math.PI * 2) * i / orbCount;
                     world.sendParticles(ParticleTypes.END_ROD, pp.x + Math.cos(a) * orbRadius, pp.y, pp.z + Math.sin(a) * orbRadius, 1, 0.0, 0.02, 0.0, 0.0);
                     if (alpha > 0.5F) {
                        double a2 = -s.auraAngle * 1.6 + (Math.PI * 2) * i / orbCount;
                        world.sendParticles(
                           ParticleTypes.ENCHANTED_HIT,
                           pp.x + Math.cos(a2) * orbRadius * 0.5,
                           pp.y + 0.3,
                           pp.z + Math.sin(a2) * orbRadius * 0.5,
                           1,
                           0.0,
                           0.0,
                           0.0,
                           0.0
                        );
                     }
                  }
               }
            }
         }

      } else {
         s.owner.cancel();
      }
   }

   private static void cleanup(FacingDapHandler.FacingSession s) {
      sessions.remove(s.p1, s);
      sessions.remove(s.p2, s);
   }

   public static void cleanup(UUID player) {
      var session = sessions.get(player);
      if (session != null) session.owner.cancel();
   }

   public static boolean isActive(UUID id) {
      return sessions.containsKey(id);
   }

   private static class FacingSession {
      final UUID p1;
      final UUID p2;
      final ServerPlayer first;
      final ServerPlayer second;
      final DapImpactTimeline.Sequence owner;
      final long startMs;
      boolean approachComplete;
      boolean impactFired = false;
      boolean impactFrameFired = false;
      boolean auraActive = false;
      long lastAuraTick = 0L;
      double auraAngle = 0.0;

      FacingSession(ServerPlayer first, ServerPlayer second) {
         this.first = first;
         this.second = second;
         this.p1 = first.getUUID();
         this.p2 = second.getUUID();
         this.owner = DapImpactTimeline.startFacing(first, second);
         this.owner.whenRetired(() -> cleanup(this));
         this.startMs = System.currentTimeMillis();
      }

      long elapsed() {
         return System.currentTimeMillis() - this.startMs;
      }
   }
}
