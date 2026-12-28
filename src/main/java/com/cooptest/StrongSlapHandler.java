package com.cooptest;

import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.platform.UseItemCallback;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import com.cooptest.platform.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class StrongSlapHandler {
   private static final double RANGE = 2.5;
   private static final double AIM_DOT = 0.78;
   private static final double BACK_DOT = 0.65;
   private static final double SNAP_DIST = 0.8;
   private static final int TP_TICKS = 5;
   private static final long START_ANIM_MS = 958L;
   private static final long CHARGE_LOOP_MS = 5708L;
   private static final long STAGE_GAP_MS = 250L;
   private static final long TOTAL_STAGES = 6L;
   private static final long CHARGE_SWING_1_MS = 830L;
   private static final long CHARGE_SWING_2_MS = 3790L;
   private static final long FIRE_BEGIN_MS = 2667L;
   private static final long EXPLOSION_MS = 4083L;
   private static final long IMPACT_MS = 4200L;
   private static final long GREEN_START = 600L;
   private static final long GREEN_END = 1050L;
   private static final long NECK_BROKEN_MS = 180000L;
   public static final int ANIM_STRONG_START = 91;
   public static final int ANIM_STRONG_CHARGE = 92;
   public static final int ANIM_STRONG_HIT = 93;
   public static final int ANIM_NONE = 0;
   private static final Map<UUID, StrongSlapHandler.SlapSession> sessions = new HashMap<>();
   private static final Map<UUID, UUID> victimToAtk = new HashMap<>();
   private static final Map<UUID, Long> neckBroken = new HashMap<>();
   private static final Map<UUID, MinecraftServer> neckServers = new HashMap<>();
   private static final Map<UUID, Long> lastTortureMs = new HashMap<>();
   private static final Map<UUID, Long> lastResistDamageMs = new HashMap<>();
   private static final Random TORTURE_RNG = new Random();
   private static final long TORTURE_INTERVAL_MS = 2000L;
   private static final long RESIST_DAMAGE_COOLDOWN_MS = 600L;

   public static void registerPayloads() {
      PayloadTypeRegistry.playS2C().register(StrongSlapHandler.NeckBrokenPayload.ID, StrongSlapHandler.NeckBrokenPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(StrongSlapHandler.MoveFreezePayload.ID, StrongSlapHandler.MoveFreezePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(StrongSlapHandler.TortureTickPayload.ID, StrongSlapHandler.TortureTickPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(StrongSlapHandler.LookLockPayload.ID, StrongSlapHandler.LookLockPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(StrongSlapHandler.NeckResistPayload.ID, StrongSlapHandler.NeckResistPayload.CODEC);
   }

   public static void register() {
      ServerPlayNetworking.registerGlobalReceiver(StrongSlapHandler.NeckResistPayload.ID, (payload, ctx) -> {
         ServerPlayer victim = ctx.player();
         UUID id = victim.getUUID();
         if (ctx.server().getPlayerList().getPlayer(id) == victim && neckServers.get(id) == ctx.server() && neckBroken.containsKey(id)) {
            long now = System.currentTimeMillis();
            if (now - lastResistDamageMs.getOrDefault(id, 0L) >= 600L) {
               lastResistDamageMs.put(id, now);
               victim.hurt(victim.level().damageSources().generic(), 1.0F);
            }
         }
      });
      ServerTickEvents.END_SERVER_TICK.register(StrongSlapHandler::tick);
      ServerLifecycleEvents.SERVER_STOPPING.register(StrongSlapHandler::clearServerState);
      ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
         UUID id = handler.getPlayer().getUUID();
         Long expiry = neckBroken.get(id);
         if (expiry != null && neckServers.get(id) == server) {
            long remaining = expiry - System.currentTimeMillis();
            if (remaining > 0L) {
               ServerPlayNetworking.send(handler.getPlayer(), new StrongSlapHandler.NeckBrokenPayload(id, remaining));
            } else {
               neckBroken.remove(id);
               neckServers.remove(id);
               lastTortureMs.remove(id);
               lastResistDamageMs.remove(id);
            }
         }
      });
      UseItemCallback.EVENT.register((player, world, hand) -> {
         if (world.isClientSide()) {
            return InteractionResultHolder.pass(player.getItemInHand(hand));
         }

         ItemStack stack = player.getItemInHand(hand);
         boolean isGoldenApple = stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE);
         if (isGoldenApple && neckServers.get(player.getUUID()) == world.getServer() && neckBroken.containsKey(player.getUUID())) {
            cureNeckBroken((ServerPlayer)player);
         }

         return InteractionResultHolder.pass(player.getItemInHand(hand));
      });
   }

   public static boolean tryStrongSlap(ServerPlayer attacker, long chargeDurationMs) {
      if (attacker == null || chargeDurationMs < 300L || !CoopMovesConfig.get().enableSlap || !available(attacker)) {
         return false;
      }

      if (occupied(attacker.getUUID())) {
         return false;
      }

      ServerPlayer victim = findBackVictim(attacker);
      if (victim == null) {
         return false;
      }

      if (!available(victim) || occupied(victim.getUUID())) {
         return false;
      }

      Vec3 victimFwd = victim.getViewVector(1.0F);
      Vec3 victimFwdH = new Vec3(victimFwd.x, 0.0, victimFwd.z);
      if (victimFwdH.lengthSqr() > 0.001) {
         victimFwdH = victimFwdH.normalize();
      } else {
         victimFwdH = new Vec3(1.0, 0.0, 0.0);
      }

      Vec3 tpTarget = victim.position().subtract(victimFwdH.scale(0.8));
      StrongSlapHandler.SlapSession session = new StrongSlapHandler.SlapSession(attacker, victim, attacker.position(), tpTarget);
      sessions.put(attacker.getUUID(), session);
      victimToAtk.put(victim.getUUID(), attacker.getUUID());
      com.cooptest.platform.EntityActions.swing(attacker, InteractionHand.MAIN_HAND, true);
      sendFreeze(attacker, true);
      if (!CoopMovesConfig.get().enableStrongSlapSmoothTp) {
         session.tpTick = 5;
         Vec3 diff = victim.position().subtract(attacker.position());
         float yaw = (float)Math.toDegrees(Math.atan2(-diff.x, diff.z));
         attacker.setYRot(yaw);
         attacker.setYBodyRot(yaw);
         attacker.setYHeadRot(yaw);
         sendLookLock(attacker, true);
         sendLookLock(victim, true);
         PoseNetworking.broadcastAnimState(attacker, 91);
         scheduleChargeStart(session);
      }

      return true;
   }

   public static boolean onButtonPress(ServerPlayer presser, String button) {
      StrongSlapHandler.SlapSession session = sessions.get(presser.getUUID());
      if (session != null && session.attacker == presser && current(session) && session.qteOpen && button != null) {
         session.qteOpen = false;
         closeQTE(session);
         if (!button.equals("G")) {
            cancelSession(presser.level().getServer(), session, "§c✗ Wrong button — slap cancelled!");
            return true;
         }

         session.currentStage++;
         if (session.currentStage >= 6L) {
            launchHitAnim(presser, session);
         } else {
            after(session, STAGE_GAP_MS, () -> openQTEStage(presser, session));
         }

         return true;
      } else {
         return false;
      }
   }

   private static void tick(MinecraftServer server) {
      long now = System.currentTimeMillis();

      for (StrongSlapHandler.SlapSession s : new ArrayList<>(sessions.values())) {
         if (s.cancelled) {
            if (sessions.remove(s.attackerId, s)) victimToAtk.remove(s.victimId, s.attackerId);
         } else {
            ServerPlayer atk = s.attacker;
            ServerPlayer vic = s.victim;
            if (s.server == server && current(s)) {
               atk.setDeltaMovement(Vec3.ZERO);
               com.cooptest.platform.EntityActions.motionSync(atk, true);
               if (s.tpTick < 5) {
                  s.tpTick++;
                  float frac = s.tpTick / 5.0F;
                  Vec3 cur = s.tpStart;
                  Vec3 tgt = s.tpTarget;
                  double nx = cur.x + (tgt.x - cur.x) * frac;
                  double ny = cur.y + (tgt.y - cur.y) * frac;
                  double nz = cur.z + (tgt.z - cur.z) * frac;
                  com.cooptest.neoforge.PlayerActions.teleport(atk, nx, ny, nz);
                  if (s.tpTick == 5) {
                     Vec3 diff = vic.position().subtract(atk.position());
                     float yaw = (float)Math.toDegrees(Math.atan2(-diff.x, diff.z));
                     atk.setYRot(yaw);
                     atk.setYBodyRot(yaw);
                     atk.setYHeadRot(yaw);
                     sendLookLock(atk, true);
                     sendLookLock(vic, true);
                     PoseNetworking.broadcastAnimState(atk, 91);
                     scheduleChargeStart(s);
                  }
               }

               if (s.qteOpen && now - s.stageStart > 2600L) {
                  cancelSession(server, s, "§c✗ QTE timed out!");
               }
               drain(s);
            } else {
               cancelSession(s.server, s, null);
            }
         }
      }

      List<UUID> cured = new ArrayList<>();

      for (Entry<UUID, Long> entry : neckBroken.entrySet()) {
         UUID id = entry.getKey();
         if (neckServers.get(id) != server) continue;
         if (now >= entry.getValue()) {
            cured.add(id);
         } else {
            Long last = lastTortureMs.getOrDefault(id, 0L);
            if (now - last >= 2000L) {
               lastTortureMs.put(id, now);
               ServerPlayer victim = server.getPlayerList().getPlayer(id);
               if (victim != null) {
                  victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 1, false, false));
                  victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 3, false, false));
                  victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
                  int r = 100 + TORTURE_RNG.nextInt(155);
                  int g = TORTURE_RNG.nextInt(200);
                  int b = 100 + TORTURE_RNG.nextInt(155);
                  int color = r << 16 | g << 8 | b;
                  ServerPlayNetworking.send(victim, new StrongSlapHandler.TortureTickPayload(id, color));
               }
            }
         }
      }

      cured.forEach(idx -> {
         neckBroken.remove(idx);
         neckServers.remove(idx);
         lastTortureMs.remove(idx);
         lastResistDamageMs.remove(idx);
         ServerPlayer p = server.getPlayerList().getPlayer(idx);
         if (p != null) {
            sendLookLock(p, false);
            ServerPlayNetworking.send(p, new StrongSlapHandler.NeckBrokenPayload(idx, 0L));
         }
      });
   }

   private static void openQTEStage(ServerPlayer attacker, StrongSlapHandler.SlapSession session) {
      if (!current(session) || session.hitAnimStarted) return;
      session.qteOpen = true;
      session.qteVisible = true;
      session.stageStart = System.currentTimeMillis();
      DapFusionHandler.FusionQTEPayload qte = new DapFusionHandler.FusionQTEPayload(attacker.getUUID(), "G", session.currentStage, 600L, 1050L, true, 1);
      ServerPlayNetworking.send(attacker, qte);
   }

   private static void closeQTE(StrongSlapHandler.SlapSession session) {
      if (!session.qteVisible) return;
      session.qteVisible = false;
      if (session.server.getPlayerList().getPlayer(session.attackerId) == session.attacker)
         ServerPlayNetworking.send(session.attacker, new DapFusionHandler.FusionQTEPayload(session.attackerId,
            "G", session.currentStage, 0L, 0L, false, 1));
   }

   private static void launchHitAnim(ServerPlayer attacker, StrongSlapHandler.SlapSession session) {
      session.hitAnimStarted = true;
      long elapsed = System.currentTimeMillis() - session.chargeAnimStartMs;
      long waitMs = CHARGE_LOOP_MS - Math.floorMod(elapsed, CHARGE_LOOP_MS);
      after(session, waitMs, () -> {
         PoseNetworking.broadcastAnimState(attacker, ANIM_STRONG_HIT);
         after(session, FIRE_BEGIN_MS, () -> spawnFireBuildup(session));
         after(session, EXPLOSION_MS, () -> {
            spawnBigExplosion(attacker, session.victimId);
            Vec3 pos = session.victim.position().add(0.0, 1.5, 0.0);
            session.world.playSound(null, pos.x, pos.y, pos.z, ModSounds.FAHH, SoundSource.PLAYERS, 4.0F, 1.0F);
         });
         after(session, IMPACT_MS, () -> applyVictimEffects(session));
      });
   }

   private static void scheduleChargeStart(StrongSlapHandler.SlapSession session) {
      after(session, START_ANIM_MS, () -> {
         session.chargeAnimStartMs = System.currentTimeMillis();
         PoseNetworking.broadcastAnimState(session.attacker, ANIM_STRONG_CHARGE);
         openQTEStage(session.attacker, session);
         scheduleChargeSounds(session);
      });
   }

   private static void scheduleChargeSounds(StrongSlapHandler.SlapSession session) {
      after(session, CHARGE_SWING_1_MS, () -> playSwingSound(session));
      after(session, CHARGE_SWING_2_MS, () -> playSwingSound(session));
      after(session, CHARGE_LOOP_MS, () -> {
         if (!session.hitAnimStarted) scheduleChargeSounds(session);
      });
   }

   private static void playSwingSound(StrongSlapHandler.SlapSession session) {
      if (!session.hitAnimStarted) {
         Vec3 pos = session.attacker.position();
         session.world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.0F);
      }
   }

   private static void spawnFireBuildup(StrongSlapHandler.SlapSession session) {
      for (int i = 0; i < 5; i++) {
         int burst = i;
         after(session, burst * 280L, () -> {
            ServerPlayer attacker = session.attacker;
            Vec3 look = attacker.getViewVector(1.0F);
            Vec3 right = new Vec3(-look.z, 0.0, look.x).normalize();
            Vec3 tip = attacker.getEyePosition().add(look.scale(0.7)).add(right.scale(0.45));
            session.world.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 6, 0.1, 0.1, 0.1, 0.04);
            session.world.sendParticles(ParticleTypes.LAVA, tip.x, tip.y, tip.z, 2, 0.05, 0.05, 0.05, 0.0);
            session.world.playSound(null, tip.x, tip.y, tip.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.4F, 1.4F + burst * 0.1F);
         });
      }
   }

   private static void spawnBigExplosion(ServerPlayer attacker, UUID vicId) {
      ServerLevel world = attacker.level();
      ServerPlayer victim = attacker.level().getServer().getPlayerList().getPlayer(vicId);
      if (victim != null) {
         Vec3 hitPos = victim.position().add(0.0, 1.6, 0.0);
         world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, hitPos.x, hitPos.y, hitPos.z, 3, 0.2, 0.2, 0.2, 0.0);
         world.sendParticles(ParticleTypes.FLAME, hitPos.x, hitPos.y, hitPos.z, 40, 0.3, 0.3, 0.3, 0.12);
         world.sendParticles(ParticleTypes.LAVA, hitPos.x, hitPos.y, hitPos.z, 20, 0.2, 0.2, 0.2, 0.0);
         world.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 25, 0.3, 0.3, 0.3, 0.2);
         world.sendParticles(ParticleTypes.ENCHANTED_HIT, hitPos.x, hitPos.y, hitPos.z, 20, 0.2, 0.2, 0.2, 0.1);
         world.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, hitPos.y, hitPos.z, 8, 0.15, 0.1, 0.15, 0.05);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hitPos.x, hitPos.y, hitPos.z, 15, 0.25, 0.25, 0.25, 0.08);
         world.playSound(null, hitPos.x, hitPos.y, hitPos.z, ModSounds.SLAP, SoundSource.PLAYERS, 2.0F, 0.5F);
         world.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5F, 0.8F);
         world.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.4F);
      }
   }

   private static void applyVictimEffects(StrongSlapHandler.SlapSession session) {
      ServerPlayer victim = session.victim;
      victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 7, false, false));
      victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
      victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 3600, 1, false, false));
      victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
      ServerPlayNetworking.send(victim, new SlapHandler.ScreenClosePayload(session.victimId));
      neckBroken.put(session.victimId, System.currentTimeMillis() + NECK_BROKEN_MS);
      neckServers.put(session.victimId, session.server);
      sendLookLock(victim, false);
      session.victimLookReleased = true;
      ServerPlayNetworking.send(victim, new StrongSlapHandler.NeckBrokenPayload(session.victimId, NECK_BROKEN_MS));
      session.recovering = true;
      after(session, 800L, () -> {
         cancelSession(session.server, session, null);
         StrongSlapCommand.disarm(session.attackerId);
      });
   }

   private static void cancelSession(MinecraftServer server, StrongSlapHandler.SlapSession session, String reason) {
      if (session.cancelled) return;
      session.cancelled = true;
      session.pending.clear();
      session.qteOpen = false;
      boolean owned = sessions.remove(session.attackerId, session);
      if (!owned) return;
      victimToAtk.remove(session.victimId, session.attackerId);
      closeQTE(session);
      ServerPlayer atk = session.attacker, vic = session.victim;
      if (server.getPlayerList().getPlayer(session.attackerId) == atk) {
         if (ownedAnimation(atk)) PoseNetworking.broadcastAnimState(atk, ANIM_NONE);
         sendFreeze(atk, false);
         sendLookLock(atk, false);
         if (reason != null) com.cooptest.neoforge.PlayerActions.message(atk, Component.literal(reason), true);
      }
      if (!session.victimLookReleased && server.getPlayerList().getPlayer(session.victimId) == vic) {
         sendFreeze(vic, false);
         sendLookLock(vic, false);
      }
   }

   private static void cureNeckBroken(ServerPlayer player) {
      UUID id = player.getUUID();
      if (neckServers.get(id) != player.level().getServer()) return;
      neckBroken.remove(id);
      neckServers.remove(id);
      lastTortureMs.remove(id);
      lastResistDamageMs.remove(id);
      sendFreeze(player, false);
      sendLookLock(player, false);
      ServerPlayNetworking.send(player, new StrongSlapHandler.NeckBrokenPayload(id, 0L));
   }

   private static void clearServerState(MinecraftServer server) {
      for (SlapSession session : new ArrayList<>(sessions.values())) {
         if (session.server == server) cancelSession(server, session, null);
      }
      for (UUID id : new ArrayList<>(neckServers.keySet())) {
         if (neckServers.get(id) == server) {
            neckServers.remove(id);
            neckBroken.remove(id);
            lastTortureMs.remove(id);
            lastResistDamageMs.remove(id);
         }
      }
   }

   public static void onPlayerLeave(UUID id) {
      SlapSession session = sessions.get(id);
      if (session == null) session = sessions.get(victimToAtk.get(id));
      if (session != null) cancelSession(session.server, session, null);
      lastResistDamageMs.remove(id);
   }

   private static boolean occupied(UUID id) {
      return sessions.containsKey(id) || victimToAtk.containsKey(id);
   }

   private static boolean available(ServerPlayer player) {
      return player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player
         && player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle()
         && PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) == PoseState.NONE
         && !ChargedDapHandler.isPerfectDapFrozen(player.getUUID()) && !ChargedDapHandler.isFireDapFrozen(player.getUUID());
   }

   private static boolean ownedAnimation(ServerPlayer player) {
      int state = PoseNetworking.serverAnimation(player.getUUID());
      return state == ANIM_NONE || state == ANIM_STRONG_START || state == ANIM_STRONG_CHARGE || state == ANIM_STRONG_HIT
         || state == com.cooptest.client.CoopAnimationHandler.AnimState.DAP_CHARGING.ordinal()
         || state == com.cooptest.client.CoopAnimationHandler.AnimState.DAP_CHARGE_IDLE.ordinal();
   }

   private static boolean current(SlapSession session) {
      return !session.cancelled && CoopMovesConfig.get().enableSlap && sessions.get(session.attackerId) == session
         && session.attackerId.equals(victimToAtk.get(session.victimId))
         && session.attacker.level() == session.world && session.victim.level() == session.world
         && available(session.attacker) && available(session.victim) && ownedAnimation(session.attacker)
         && PoseNetworking.serverAnimation(session.victimId) == ANIM_NONE;
   }

   private static void after(SlapSession session, long delayMs, Runnable action) {
      session.pending.add(new Cue(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delayMs), action));
      session.pending.sort(Comparator.comparingLong(Cue::atNanos));
   }

   private static void drain(SlapSession session) {
      long now = System.nanoTime();
      for (Cue cue : new ArrayList<>(session.pending)) {
         if (cue.atNanos > now) break;
         if (!current(session)) { cancelSession(session.server, session, null); break; }
         session.pending.remove(cue);
         cue.action.run();
      }
   }

   private record Cue(long atNanos, Runnable action) {}

   private static void sendFreeze(ServerPlayer player, boolean frozen) {
      ServerPlayNetworking.send(player, new StrongSlapHandler.MoveFreezePayload(player.getUUID(), frozen));
   }

   private static void sendLookLock(ServerPlayer player, boolean locked) {
      SlapHandler.onLookLockChanged(player);
      float yaw = locked ? player.getYRot() : 0.0F;
      ServerPlayNetworking.send(player, new StrongSlapHandler.LookLockPayload(player.getUUID(), locked, yaw));
   }

   public static void sendLookLockPublic(ServerPlayer player, boolean locked) {
      sendLookLock(player, locked);
   }

   public static void sendLookLockAtYaw(ServerPlayer player, float targetYaw) {
      SlapHandler.onLookLockChanged(player);
      ServerPlayNetworking.send(player, new StrongSlapHandler.LookLockPayload(player.getUUID(), true, targetYaw));
   }

   private static ServerPlayer findBackVictim(ServerPlayer attacker) {
      Vec3 eye = attacker.getEyePosition();
      Vec3 look = attacker.getViewVector(1.0F);
      ServerPlayer best = null;
      double closest = 2.501;

      for (ServerPlayer p : attacker.level().players()) {
         if (!p.equals(attacker)) {
            double dist = attacker.position().distanceTo(p.position());
            if (!(dist >= closest)) {
               double lookDot = look.dot(p.getViewVector(1.0F));
               if (!(lookDot < 0.65)) {
                  Vec3 toHead = p.position().add(0.0, 1.6, 0.0).subtract(eye);
                  if (!(toHead.length() < 0.01) && !(toHead.normalize().dot(look) < 0.78)) {
                     best = p;
                     closest = dist;
                  }
               }
            }
         }
      }

      return best;
   }

   public static boolean isAttackerInSession(UUID id) {
      return sessions.containsKey(id);
   }

   public static boolean isVictimInSession(UUID id) {
      return victimToAtk.containsKey(id);
   }

   public record LookLockPayload(UUID playerId, boolean locked, float targetYaw) implements CustomPacketPayload {
      public static final Type<StrongSlapHandler.LookLockPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "look_lock"));
      public static final StreamCodec<FriendlyByteBuf, StrongSlapHandler.LookLockPayload> CODEC = StreamCodec.ofMember((v, buf) -> {
         buf.writeUUID(v.playerId());
         buf.writeBoolean(v.locked());
         buf.writeFloat(v.targetYaw());
      }, buf -> new StrongSlapHandler.LookLockPayload(buf.readUUID(), buf.readBoolean(), buf.readFloat()));

      public Type<StrongSlapHandler.LookLockPayload> type() {
         return ID;
      }
   }

   public record MoveFreezePayload(UUID playerId, boolean frozen) implements CustomPacketPayload {
      public static final Type<StrongSlapHandler.MoveFreezePayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "strong_slap_freeze"));
      public static final StreamCodec<FriendlyByteBuf, StrongSlapHandler.MoveFreezePayload> CODEC = StreamCodec.ofMember((v, buf) -> {
         buf.writeUUID(v.playerId());
         buf.writeBoolean(v.frozen());
      }, buf -> new StrongSlapHandler.MoveFreezePayload(buf.readUUID(), buf.readBoolean()));

      public Type<StrongSlapHandler.MoveFreezePayload> type() {
         return ID;
      }
   }

   public record NeckBrokenPayload(UUID playerId, long durationMs) implements CustomPacketPayload {
      public static final Type<StrongSlapHandler.NeckBrokenPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "neck_broken"));
      public static final StreamCodec<FriendlyByteBuf, StrongSlapHandler.NeckBrokenPayload> CODEC = StreamCodec.ofMember((v, buf) -> {
         buf.writeUUID(v.playerId());
         buf.writeLong(v.durationMs());
      }, buf -> new StrongSlapHandler.NeckBrokenPayload(buf.readUUID(), buf.readLong()));

      public Type<StrongSlapHandler.NeckBrokenPayload> type() {
         return ID;
      }
   }

   public record NeckResistPayload(UUID playerId) implements CustomPacketPayload {
      public static final Type<StrongSlapHandler.NeckResistPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "neck_resist"));
      public static final StreamCodec<FriendlyByteBuf, StrongSlapHandler.NeckResistPayload> CODEC = StreamCodec.ofMember(
         (v, buf) -> buf.writeUUID(v.playerId()), buf -> new StrongSlapHandler.NeckResistPayload(buf.readUUID())
      );

      public Type<StrongSlapHandler.NeckResistPayload> type() {
         return ID;
      }
   }

   private static class SlapSession {
      final UUID attackerId;
      final UUID victimId;
      final ServerPlayer attacker;
      final ServerPlayer victim;
      final MinecraftServer server;
      final ServerLevel world;
      final ArrayList<Cue> pending = new ArrayList<>();
      Vec3 tpStart;
      Vec3 tpTarget;
      int tpTick = 0;
      int currentStage = 0;
      boolean qteOpen = false;
      long stageStart = 0L;
      long chargeAnimStartMs = 0L;
      boolean hitAnimStarted = false;
      boolean cancelled = false;
      boolean qteVisible;
      boolean victimLookReleased;
      boolean recovering;

      SlapSession(ServerPlayer attacker, ServerPlayer victim, Vec3 tpStart, Vec3 tpTarget) {
         this.attacker = attacker;
         this.victim = victim;
         this.attackerId = attacker.getUUID();
         this.victimId = victim.getUUID();
         this.server = attacker.level().getServer();
         this.world = attacker.level();
         this.tpStart = tpStart;
         this.tpTarget = tpTarget;
      }
   }

   public record TortureTickPayload(UUID playerId, int randomColor) implements CustomPacketPayload {
      public static final Type<StrongSlapHandler.TortureTickPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "torture_tick"));
      public static final StreamCodec<FriendlyByteBuf, StrongSlapHandler.TortureTickPayload> CODEC = StreamCodec.ofMember((v, buf) -> {
         buf.writeUUID(v.playerId());
         buf.writeInt(v.randomColor());
      }, buf -> new StrongSlapHandler.TortureTickPayload(buf.readUUID(), buf.readInt()));

      public Type<StrongSlapHandler.TortureTickPayload> type() {
         return ID;
      }
   }
}
