package com.cooptest.highfive;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.CoopMovesConfig;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.PlayerLookup;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.spin.HandSpinHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class ReadyFiveHandler {
   public static final long PAIR_WINDOW_MS = 400L;
   public static final double REACH_FORWARD_OFFSET = 0.7;
   public static final double REACH_RADIUS = 0.9;
   public static final double MAX_REPOSITION = 2.0;
   public static final double MEET_SEPARATION = 1.1;
   public static final double PUSH_BACK = 0.5;
   public static final long SLIDE_START_MS = 170L;
   public static final long IMPACT_MS = 420L;
   public static final long PUSH_BACK_MS = 500L;
   public static final long ANIM_END_MS = 667L;
   public static final int SLIDE_TICKS = 5;
   public static final int PUSH_BACK_TICKS = 4;
   public static final int YAW_LERP_TICKS = 4;
   public static final long COOLDOWN_MS = 300L;
   public static final float SHAKE_GROUND = 0.35F;
   public static final float SHAKE_AIR = 0.55F;
   public static final long SHAKE_MS = 120L;
   public static final int ANIM_JUMP_HIGH = 127;
   private static final int ANIM_NONE = 0;
   private static final Map<UUID, Arm> handRaised = new HashMap<>();
   private static final Map<UUID, Session> active = new HashMap<>();
   private static final Map<UUID, Long> cooldowns = new HashMap<>();
   private static final List<ReadyFiveHandler.PendingRepos> pendingRepos = new ArrayList<>();

   public static void registerPayloads() {
      PayloadTypeRegistry.playS2C().register(ReadyFiveHandler.ReadyFiveImpactPayload.ID, ReadyFiveHandler.ReadyFiveImpactPayload.CODEC);
   }

   public static boolean onHandRaise(ServerPlayer player) {
      if (!CoopMovesConfig.get().enableHighFive) return false;
      UUID id = player.getUUID();
      if (active.containsKey(id)) {
         return true;
      }

      PoseState pose = PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE);
      if (pose != PoseState.GRAB_READY) {
         return false;
      }

      long now = System.currentTimeMillis();
      Long cd = cooldowns.get(id);
      if (cd != null && now < cd) {
         return true;
      }

      if (HandSpinHandler.isInSession(id)) {
         return true;
      }

      handRaised.put(id, new Arm(player, player.level(), now));
      return true;
   }

   public static void register() {
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         tickSessions(server);
         drainPendingRepos();
         expireStale(server);
         tryPair(server);
      });
      ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
         for (Session session : new HashSet<>(active.values())) if (session.server == server) detach(session);
         handRaised.entrySet().removeIf(entry -> entry.getValue().world.getServer() == server);
         cooldowns.clear();
      });
   }

   private static void expireStale(MinecraftServer server) {
      long now = System.currentTimeMillis();
      handRaised.entrySet().removeIf(e -> e.getValue().world.getServer() == server
         && (!CoopMovesConfig.get().enableHighFive || now - e.getValue().time > PAIR_WINDOW_MS || !valid(e.getValue().player, e.getValue().world, server)));
      cooldowns.entrySet().removeIf(e -> now >= e.getValue());
   }

   private static void tryPair(MinecraftServer server) {
      if (!CoopMovesConfig.get().enableHighFive) return;
      if (handRaised.size() >= 2) {
         long now = System.currentTimeMillis();
         List<UUID> ids = new ArrayList<>(handRaised.keySet());

         for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
               UUID a = ids.get(i);
               UUID b = ids.get(j);
               if (!active.containsKey(a) && !active.containsKey(b)) {
                  ServerPlayer p1 = server.getPlayerList().getPlayer(a);
                  ServerPlayer p2 = server.getPlayerList().getPlayer(b);
                  if (p1 != null && p2 != null && p1.level() == p2.level()) {
                     Arm t1 = handRaised.get(a);
                     Arm t2 = handRaised.get(b);
                     if (t1 != null && t2 != null && t1.player == p1 && t2.player == p2
                           && valid(p1, t1.world, server) && valid(p2, t2.world, server)
                           && now - t1.time <= PAIR_WINDOW_MS && now - t2.time <= PAIR_WINDOW_MS
                           && Math.abs(t1.time - t2.time) <= PAIR_WINDOW_MS) {
                        Vec3 r1 = reachPoint(p1);
                        Vec3 r2 = reachPoint(p2);
                        double reachDist = Math.hypot(r1.x - r2.x, r1.z - r2.z);
                        if (!(reachDist > 0.9)) {
                           handRaised.remove(a);
                           handRaised.remove(b);
                           start(p1, p2, now);
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void start(ServerPlayer p1, ServerPlayer p2, long now) {
      if (p1.getUUID().compareTo(p2.getUUID()) > 0) {
         ServerPlayer tmp = p1;
         p1 = p2;
         p2 = tmp;
      }

      ServerPlayer a = p1;
      ServerPlayer b = p2;
      UUID ida = a.getUUID();
      UUID idb = b.getUUID();
      MinecraftServer server = a.level().getServer();
      if (server != null) {
         Session session = new Session(a, b);
         active.put(ida, session);
         active.put(idb, session);
         PoseNetworking.broadcastAnimState(a, 127);
         PoseNetworking.broadcastAnimState(b, 127);
         if (session.air) {
            equalizeArcs(a, b);
         }
      }
   }

   private static void tickSessions(MinecraftServer server) {
      for (Session session : new HashSet<>(active.values())) {
         if (session.server != server) continue;
         if (!session.current()) { cancel(session); continue; }
         long elapsed = (System.nanoTime() - session.startedAt) / 1_000_000;
         int yawStep = (int)Math.min(YAW_LERP_TICKS, elapsed / 50);
         if (yawStep > session.yawStep) {
            session.yawStep = yawStep;
            lerpYaw(session.a, session.startYawA, session.targetYawA, yawStep);
            lerpYaw(session.b, session.startYawB, session.targetYawB, yawStep);
         }
         if (!session.slid && elapsed >= SLIDE_START_MS) {
            session.slid = true;
            Vec3[] deltas = computeMeetDeltas(session.a, session.b, session.air);
            if (deltas != null) {
               pendingRepos.add(new PendingRepos(session, session.a, deltas[0], SLIDE_TICKS));
               pendingRepos.add(new PendingRepos(session, session.b, deltas[1], SLIDE_TICKS));
            }
         }
         if (!session.impacted && elapsed >= IMPACT_MS) {
            session.impacted = true;
            impact(session.a, session.b, session.air);
         }
         if (!session.current()) { cancel(session); continue; }
         if (!session.pushed && elapsed >= PUSH_BACK_MS) {
            session.pushed = true;
            Vec3 dir = horizontalBetween(session.a, session.b);
            if (dir != null) {
               pendingRepos.add(new PendingRepos(session, session.a, dir.scale(-PUSH_BACK), PUSH_BACK_TICKS));
               pendingRepos.add(new PendingRepos(session, session.b, dir.scale(PUSH_BACK), PUSH_BACK_TICKS));
            }
         }
         if (!session.finished && elapsed >= ANIM_END_MS) {
            session.finished = true;
            long end = System.currentTimeMillis();
            cooldowns.put(session.a.getUUID(), end + COOLDOWN_MS);
            cooldowns.put(session.b.getUUID(), end + COOLDOWN_MS);
            restore(session, session.a);
            restore(session, session.b);
         }
         if (session.finished && pendingRepos.stream().noneMatch(r -> r.session == session)) detach(session);
      }
   }

   private static void equalizeArcs(ServerPlayer a, ServerPlayer b) {
      double avgY = (a.getY() + b.getY()) / 2.0;
      double avgVY = (a.getDeltaMovement().y + b.getDeltaMovement().y) / 2.0;
      com.cooptest.neoforge.PlayerActions.teleport(a, a.getX(), avgY, a.getZ());
      com.cooptest.neoforge.PlayerActions.teleport(b, b.getX(), avgY, b.getZ());
      a.setDeltaMovement(a.getDeltaMovement().x, avgVY, a.getDeltaMovement().z);
      b.setDeltaMovement(b.getDeltaMovement().x, avgVY, b.getDeltaMovement().z);
      a.needsSync = true;
      b.needsSync = true;
   }

   private static Vec3[] computeMeetDeltas(ServerPlayer a, ServerPlayer b, boolean air) {
      Vec3 dir = horizontalBetween(a, b);
      if (dir == null) {
         return null;
      }

      double dist = Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
      double step = Mth.clamp((dist - 1.1) / 2.0, 0.0, 0.55);
      Vec3 d1 = dir.scale(step);
      Vec3 d2 = dir.scale(-step);
      return Math.hypot(d1.x, d1.z) > 2.0 ? null : new Vec3[]{d1, d2};
   }

   private static void impact(ServerPlayer a, ServerPlayer b, boolean air) {
      ServerLevel world = a.level();
      double x = (a.getX() + b.getX()) / 2.0;
      double y = (a.getY() + b.getY()) / 2.0 + 1.5;
      double z = (a.getZ() + b.getZ()) / 2.0;
      if (air) {
         world.playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.3F, 1.2F);
         world.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.7F, 1.6F);
         world.sendParticles(ParticleTypes.END_ROD, x, y, z, 24, 0.35, 0.35, 0.35, 0.12);
         world.sendParticles(ParticleTypes.FIREWORK, x, y, z, 16, 0.25, 0.25, 0.25, 0.08);
         world.sendParticles(ParticleTypes.CLOUD, x, y, z, 12, 0.3, 0.2, 0.3, 0.04);
      } else {
         world.playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.2F, 1.0F);
         world.sendParticles(ParticleTypes.CRIT, x, y, z, 14, 0.25, 0.25, 0.25, 0.1);
         world.sendParticles(ParticleTypes.ENCHANTED_HIT, x, y, z, 10, 0.2, 0.2, 0.2, 0.06);
      }

      ReadyFiveHandler.ReadyFiveImpactPayload payload = new ReadyFiveHandler.ReadyFiveImpactPayload(air ? 0.55F : 0.35F, 120, air);
      ServerPlayNetworking.send(a, payload);
      ServerPlayNetworking.send(b, payload);

      for (ServerPlayer near : PlayerLookup.tracking(a)) {
         if (near != a && near != b) {
            ServerPlayNetworking.send(near, payload);
         }
      }
   }

   private static void restore(Session session, ServerPlayer p) {
      Session owner = active.get(p.getUUID());
      if (present(p, session.world, session.server) && (owner == null || owner == session)) {
         if (PoseNetworking.poseStates.getOrDefault(p.getUUID(), PoseState.NONE) == PoseState.GRAB_READY && session.ownsAnimation(p)) {
            PoseNetworking.broadcastAnimState(p, 0);
            PoseState pose = p.isPassenger() || p.isVehicle() ? PoseState.NONE : PoseState.GRAB_READY;
            PoseNetworking.poseStates.put(p.getUUID(), pose);
            PoseNetworking.broadcastPoseChange(session.server, p.getUUID(), pose);
         }
      }
   }

   public static Vec3 horizontalForward(ServerPlayer p) {
      double yaw = Math.toRadians(p.getYRot());
      return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw)).normalize();
   }

   public static Vec3 reachPoint(ServerPlayer p) {
      Vec3 fwd = horizontalForward(p);
      Vec3 pos = p.position();
      return new Vec3(pos.x + fwd.x * 0.7, pos.y + 1.3, pos.z + fwd.z * 0.7);
   }

   private static Vec3 horizontalBetween(ServerPlayer a, ServerPlayer b) {
      double dx = b.getX() - a.getX();
      double dz = b.getZ() - a.getZ();
      double len = Math.hypot(dx, dz);
      return len < 1.0E-4 ? null : new Vec3(dx / len, 0.0, dz / len);
   }

   private static void lerpYaw(ServerPlayer player, float start, float target, int step) {
      float yaw = start + Mth.wrapDegrees(target - start) * ((float)step / YAW_LERP_TICKS);
      player.setYRot(yaw);
      player.setYHeadRot(yaw);
      player.setYBodyRot(yaw);
   }

   private static boolean present(ServerPlayer player, ServerLevel world, MinecraftServer server) {
      return player.level() == world && server.getPlayerList().getPlayer(player.getUUID()) == player
         && player.isAlive() && !player.isRemoved() && !player.isSpectator();
   }

   private static boolean valid(ServerPlayer player, ServerLevel world, MinecraftServer server) {
      return present(player, world, server) && !player.isPassenger() && !player.isVehicle()
         && PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) == PoseState.GRAB_READY;
   }

   private static void detach(Session session) {
      active.remove(session.a.getUUID(), session);
      active.remove(session.b.getUUID(), session);
      pendingRepos.removeIf(r -> r.session == session);
   }

   private static void cancel(Session session) {
      if (active.get(session.a.getUUID()) != session && active.get(session.b.getUUID()) != session) return;
      detach(session);
      restore(session, session.a);
      restore(session, session.b);
   }

   private static void drainPendingRepos() {
      Iterator<ReadyFiveHandler.PendingRepos> it = pendingRepos.iterator();

      while (it.hasNext()) {
         ReadyFiveHandler.PendingRepos r = it.next();
         if (r.session.current() && r.remainingTicks > 0) {
            Vec3 step = r.remainingDelta.scale(1.0 / r.remainingTicks);
            Vec3 pos = r.player.position();
            com.cooptest.neoforge.PlayerActions.teleport(r.player, pos.x + step.x, pos.y, pos.z + step.z);
            r.remainingDelta = r.remainingDelta.subtract(step);
            r.remainingTicks--;
            if (r.remainingTicks <= 0) {
               it.remove();
            }
         } else {
            it.remove();
         }
      }
   }

   public static boolean isActive(UUID id) {
      Session session = active.get(id);
      return session != null && !session.finished;
   }

   public static void cleanup(UUID id) {
      handRaised.remove(id);
      Session session = active.get(id);
      if (session != null) cancel(session);
      cooldowns.remove(id);
   }

   private static final class PendingRepos {
      final Session session;
      final ServerPlayer player;
      Vec3 remainingDelta;
      int remainingTicks;

      PendingRepos(Session session, ServerPlayer player, Vec3 delta, int ticks) {
         this.session = session;
         this.player = player;
         this.remainingDelta = delta;
         this.remainingTicks = Math.max(1, ticks);
      }
   }

   private record Arm(ServerPlayer player, ServerLevel world, long time) {}

   private static final class Session {
      final ServerPlayer a, b;
      final ServerLevel world;
      final MinecraftServer server;
      final long startedAt = System.nanoTime();
      final boolean air;
      final float startYawA, startYawB, targetYawA, targetYawB;
      int yawStep;
      boolean slid, impacted, pushed, finished;

      Session(ServerPlayer a, ServerPlayer b) {
         this.a = a; this.b = b; world = a.level(); server = world.getServer();
         air = !a.onGround() && !b.onGround();
         startYawA = a.getYRot(); startYawB = b.getYRot();
         Vec3 difference = b.position().subtract(a.position());
         targetYawA = (float)Math.toDegrees(Math.atan2(-difference.x, difference.z));
         Vec3 reverse = a.position().subtract(b.position());
         targetYawB = (float)Math.toDegrees(Math.atan2(-reverse.x, reverse.z));
      }
      boolean current() {
         return CoopMovesConfig.get().enableHighFive && active.get(a.getUUID()) == this && active.get(b.getUUID()) == this
            && valid(a, world, server) && valid(b, world, server) && ownsAnimation(a) && ownsAnimation(b);
      }
      boolean ownsAnimation(ServerPlayer player) {
         int animation = PoseNetworking.serverAnimation(player.getUUID());
         return animation == ANIM_NONE || animation == ANIM_JUMP_HIGH
            || finished && (animation == AnimState.GRAB_READY.ordinal() || animation == AnimState.GRAB_READY_IDLE.ordinal());
      }
   }

   public record ReadyFiveImpactPayload(float amount, int durationMs, boolean air) implements CustomPacketPayload {
      public static final Type<ReadyFiveHandler.ReadyFiveImpactPayload> ID = new Type(Identifier.fromNamespaceAndPath("cooptest", "readyfive_impact"));
      public static final StreamCodec<FriendlyByteBuf, ReadyFiveHandler.ReadyFiveImpactPayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
         buf.writeFloat(payload.amount);
         buf.writeInt(payload.durationMs);
         buf.writeBoolean(payload.air);
      }, buf -> new ReadyFiveHandler.ReadyFiveImpactPayload(buf.readFloat(), buf.readInt(), buf.readBoolean()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }
}
