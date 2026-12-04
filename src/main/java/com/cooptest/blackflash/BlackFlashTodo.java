package com.cooptest.blackflash;

import com.cooptest.HighFiveHandler;
import com.cooptest.ModEffects;
import com.cooptest.PoseNetworking;
import com.cooptest.platform.AttackEntityCallback;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.PlayerLookup;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.platform.ServerLivingEntityEvents;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class BlackFlashTodo {
   private static final long SAFE_FALL_AFTER_MS = 2000L;
   private static final int TRAIL_RED = 14684202;
   private static final int TRAIL_BLACK = 394758;
   private static final long KICK_IMPACT_MS = 330L;
   private static final long KICK_ANIM_MS = 1750L;
   private static final double KICK_LUNGE = 0.9;
   private static final double KICK_MAX_REACH = 6.0;
   private static final double KICK_KNOCKBACK = 3.5;
   private static final double KICK_KNOCKUP = 0.9;
   private static final int ANIM_NONE = 0;
   private static final int ANIM_DROP_KICK = 62;
   private static final int ANIM_TODO_POSE = 136;
   private static final double TEST_YEET_FORWARD = 0.9;
   private static final double TEST_YEET_UP = 1.1;
   private static final double TEST_DUMMY_DIST = 9.0;
   private static final long TEST_LIFETIME_MS = 60000L;
   private static final Identifier STEP_ID = Identifier.fromNamespaceAndPath("testcoop", "black_flash_slide_step");
   private static final List<BlackFlashTodo.PendingKick> KICKS = new ArrayList<>();
   private static final Map<UUID, BlackFlashTodo.Slide> SLIDES = new HashMap<>();
   private static final Map<UUID, Long> SAFE_FALL = new HashMap<>();
   private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
   private static final Map<UUID, Vec3> MEASURED_V = new HashMap<>();
   private static final Map<UUID, List<BlackFlashTodo.TestSpawn>> TEST_SPAWNS = new HashMap<>();

   static void registerPayloads() {
      PayloadTypeRegistry.playS2C().register(BlackFlashTodo.KickCameraPayload.ID, BlackFlashTodo.KickCameraPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(BlackFlashTodo.SlidePayload.ID, BlackFlashTodo.SlidePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(BlackFlashTodo.SlideAuraPayload.ID, BlackFlashTodo.SlideAuraPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(BlackFlashTodo.SlideMissPayload.ID, BlackFlashTodo.SlideMissPayload.CODEC);
   }

   static void register() {
      BlackFlashConfig.load();
      ServerTickEvents.END_SERVER_TICK.register(BlackFlashTodo::tick);
      AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
         if (world.isClientSide()) {
            return InteractionResult.PASS;
         }

         if (player instanceof ServerPlayer sp) {
            if (entity instanceof LivingEntity target && target.isAlive()) {
               BlackFlashTodo.Slide sl = SLIDES.get(sp.getUUID());
               if (sl == null) {
                  return InteractionResult.PASS;
               }

               startKick(sp, target, sl.partner());
               return InteractionResult.SUCCESS;
            } else {
               return InteractionResult.PASS;
            }
         } else {
            return InteractionResult.PASS;
         }
      });
      ServerPlayNetworking.registerGlobalReceiver(BlackFlashTodo.SlideMissPayload.ID, (payload, ctx) -> ctx.server().execute(() -> {
         if (SLIDES.containsKey(ctx.player().getUUID())) {
            endSlide(ctx.player(), true);
         }
      }));
      ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
         if (!(entity instanceof ServerPlayer p)) {
            return true;
         } else {
            if (source.is(DamageTypeTags.IS_FIRE) && BlackFlashConfig.get().slideFireImmune && SLIDES.containsKey(p.getUUID())) {
               return false;
            }

            if (!source.is(DamageTypeTags.IS_FALL)) {
               return true;
            }

            Long until = SAFE_FALL.get(p.getUUID());
            return until == null || System.currentTimeMillis() > until;
         }
      });
      ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
         forget(handler.getPlayer());
         clearTestSpawns(handler.getPlayer().getUUID());
      });
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
         SLIDES.clear();
         SAFE_FALL.clear();
         LAST_POS.clear();
         MEASURED_V.clear();
         KICKS.clear();

         for (UUID id : new ArrayList<>(TEST_SPAWNS.keySet())) {
            clearTestSpawns(id);
         }
      });
   }

   private static void forget(ServerPlayer p) {
      UUID id = p.getUUID();
      if (SLIDES.remove(id) != null) {
         removeStep(p);
      }

      SAFE_FALL.remove(id);
      LAST_POS.remove(id);
      MEASURED_V.remove(id);
      KICKS.removeIf(k -> k.kicker().getUUID().equals(id));
   }

   public static void cleanup(ServerPlayer player) {
      if (player == null) return;
      endSlide(player, true);
      forget(player);
   }

   public static boolean canWalkOnFluid(Entity entity, net.minecraft.world.level.material.FluidState fluid) {
      Slide slide = SLIDES.get(entity.getUUID());
      BlackFlashConfig cfg = BlackFlashConfig.get();
      return cfg.todoSlideEnabled && slide != null && System.currentTimeMillis() < slide.untilMs()
         && (cfg.slideWalkOnWater && fluid.is(FluidTags.WATER) || cfg.slideWalkOnLava && fluid.is(FluidTags.LAVA));
   }

   public static Vec3 velocityOf(Entity e) {
      return e instanceof ServerPlayer p ? MEASURED_V.getOrDefault(p.getUUID(), Vec3.ZERO) : e.getDeltaMovement();
   }

   public static boolean onSwap(ServerPlayer swapper, Entity target, boolean targetAirborne, Vec3 targetVelocity) {
      BlackFlashConfig cfg = BlackFlashConfig.get();
      if (!cfg.todoSlideEnabled) {
         return false;
      }

      boolean yeetedPlayer = target instanceof ServerPlayer && targetAirborne;
      if (cfg.slideRequiresYeetedPlayer && !yeetedPlayer && !isTestPartner(swapper, target)) {
         return false;
      }

      long now = System.currentTimeMillis();
      UUID partner = target instanceof ServerPlayer tp ? tp.getUUID() : null;
      SLIDES.put(swapper.getUUID(), new BlackFlashTodo.Slide(now + cfg.slideDurationMs, partner));
      addStep(swapper);
      SAFE_FALL.put(swapper.getUUID(), now + cfg.slideDurationMs + 2000L);
      if (partner != null) {
         SAFE_FALL.put(partner, now + 2000L);
      }

      PoseNetworking.broadcastAnimState(swapper, 136);
      ServerPlayNetworking.send(
         swapper,
         new BlackFlashTodo.SlidePayload(
            true, cfg.slideDurationMs, cfg.slideStartSpeed, cfg.slideFadePower, cfg.slideWalkOnWater, cfg.slideWalkOnLava, cfg.slideFovKick
         )
      );
      if (cfg.slideAura || cfg.slideAfterimages) {
         broadcastAura(
            swapper,
            new BlackFlashTodo.SlideAuraPayload(
               swapper.getUUID(), true, cfg.slideDurationMs, cfg.slideFadePower, cfg.slideAura, cfg.slideAura && cfg.slideAuraFirstPerson, cfg.slideAfterimages
            )
         );
      }

      ServerLevel w = (ServerLevel)swapper.level();
      w.sendParticles(ParticleTypes.CLOUD, swapper.getX(), swapper.getY() + 0.5, swapper.getZ(), 12, 0.3, 0.2, 0.3, 0.08);
      return true;
   }

   private static void endSlide(ServerPlayer p, boolean clearPose) {
      if (SLIDES.remove(p.getUUID()) != null) {
         removeStep(p);
         if (!p.isRemoved()) {
            ServerPlayNetworking.send(p, new BlackFlashTodo.SlidePayload(false, 0L, 0.0F, 1.0F, false, false, 0.0F));
            broadcastAura(p, new BlackFlashTodo.SlideAuraPayload(p.getUUID(), false, 0L, 1.0F, false, false, false));
            if (BlackFlashConfig.get().slideFireImmune) {
               p.clearFire();
            }

            if (clearPose) {
               PoseNetworking.broadcastAnimState(p, 0);
            }
         }
      }
   }

   private static void broadcastAura(ServerPlayer p, BlackFlashTodo.SlideAuraPayload payload) {
      for (ServerPlayer other : PlayerLookup.around((ServerLevel)p.level(), p.position(), 128.0)) {
         ServerPlayNetworking.send(other, payload);
      }
   }

   private static void addStep(ServerPlayer p) {
      AttributeInstance attr = p.getAttribute(Attributes.STEP_HEIGHT);
      if (attr != null) {
         attr.removeModifier(STEP_ID);
         attr.addTransientModifier(new AttributeModifier(STEP_ID, BlackFlashConfig.get().slideStepBonus, Operation.ADD_VALUE));
      }
   }

   private static void removeStep(ServerPlayer p) {
      AttributeInstance attr = p.getAttribute(Attributes.STEP_HEIGHT);
      if (attr != null) {
         attr.removeModifier(STEP_ID);
      }
   }

   private static void startKick(ServerPlayer kicker, LivingEntity target, UUID partner) {
      endSlide(kicker, false);
      PoseNetworking.broadcastAnimState(kicker, 62);
      ServerPlayNetworking.send(kicker, new BlackFlashTodo.KickCameraPayload(1750L));
      Vec3 to = target.position().subtract(kicker.position());
      Vec3 dir = new Vec3(to.x, 0.0, to.z);
      dir = dir.lengthSqr() < 1.0E-6 ? HighFiveHandler.horizontalForward(kicker) : dir.normalize();
      kicker.setDeltaMovement(dir.x * 0.9, 0.35, dir.z * 0.9);
      com.cooptest.platform.EntityActions.motionSync(kicker, true);
      SAFE_FALL.put(kicker.getUUID(), System.currentTimeMillis() + 1750L + 2000L);
      KICKS.add(new BlackFlashTodo.PendingKick(kicker, target, partner, System.currentTimeMillis() + 330L));
   }

   private static void landKick(MinecraftServer server, BlackFlashTodo.PendingKick k) {
      ServerPlayer kicker = k.kicker();
      LivingEntity target = k.target();
      if (!kicker.isRemoved() && kicker.isAlive()) {
         if (!target.isRemoved() && target.isAlive()) {
            if (kicker.level() == target.level()) {
               if (!(kicker.position().distanceTo(target.position()) > 6.0)) {
                  ServerLevel world = (ServerLevel)kicker.level();
                  Vec3 kp = kicker.position();
                  Vec3 tp = target.position();
                  Vec3 dir = new Vec3(tp.x - kp.x, 0.0, tp.z - kp.z);
                  dir = dir.lengthSqr() < 1.0E-6 ? HighFiveHandler.horizontalForward(kicker) : dir.normalize();
                  Vec3 impact = target.getBoundingBox().getCenter();
                  BlackFlashHandler.fire(world, impact, Math.min(kp.y, tp.y), dir);
                  float dmg = target instanceof Player ? BlackFlashConfig.get().kickDamagePlayer : BlackFlashConfig.get().kickDamageMob;
                  target.hurt(world.damageSources().playerAttack(kicker), dmg);
                  target.setDeltaMovement(dir.x * 3.5, 0.9, dir.z * 3.5);
                  com.cooptest.platform.EntityActions.motionSync(target, true);
                  BlackFlashDap.showLabel(kicker);
                  BlackFlashRewards.grant(kicker);
                  if (k.partner() != null) {
                     BlackFlashRewards.grant(server.getPlayerList().getPlayer(k.partner()));
                  }

                  BlackFlashDap.enterZone(kicker);
               }
            }
         }
      }
   }

   public static void testSetup(ServerPlayer p) {
      ServerLevel w = (ServerLevel)p.level();
      clearTestSpawns(p.getUUID());
      if (!p.hasEffect(ModEffects.TODO)) {
         p.addEffect(new MobEffectInstance(ModEffects.TODO, 1200, 0, false, true, true));
      }

      Vec3 fwd = HighFiveHandler.horizontalForward(p);
      float yawBack = p.getYRot() + 180.0F;
      long expires = System.currentTimeMillis() + 60000L;
      List<BlackFlashTodo.TestSpawn> mine = new ArrayList<>();
      ArmorStand stand = new ArmorStand(com.cooptest.platform.MinecraftTypes.ARMOR_STAND, w);
      stand.setPosRaw(p.getX() + fwd.x * 2.0, p.getY() + 0.2, p.getZ() + fwd.z * 2.0);
      stand.setYRot(yawBack);
      com.cooptest.platform.EntityActions.invulnerable(stand, true);
      stand.setCustomName(Component.literal("Yeeted Partner"));
      stand.setCustomNameVisible(true);
      w.addFreshEntity(stand);
      stand.setDeltaMovement(fwd.x * 0.9, 1.1, fwd.z * 0.9);
      mine.add(new BlackFlashTodo.TestSpawn(stand, expires));
      Entity dummy = com.cooptest.platform.MinecraftTypes.COW.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      if (dummy != null) {
         dummy.snapTo(p.getX() + fwd.x * 9.0, p.getY(), p.getZ() + fwd.z * 9.0, yawBack, 0.0F);
         com.cooptest.platform.EntityActions.invulnerable(dummy, true);
         dummy.setCustomName(Component.literal("Black Flash Dummy"));
         dummy.setCustomNameVisible(true);
         w.addFreshEntity(dummy);
         mine.add(new BlackFlashTodo.TestSpawn(dummy, expires));
      }

      TEST_SPAWNS.put(p.getUUID(), mine);
      p.sendSystemMessage(
         Component.literal(
            "§3§lTODO TEST §r§7— clap §f(V)§7 aiming at the §fflying armor stand§7 to swap and slide. Steer with the camera, hit the §fcow§7 — one punch. Run it again to relaunch."
         ),
         false
      );
   }

   private static boolean isTestPartner(ServerPlayer p, Entity target) {
      List<BlackFlashTodo.TestSpawn> list = TEST_SPAWNS.get(p.getUUID());
      if (list == null) {
         return false;
      }

      for (BlackFlashTodo.TestSpawn t : list) {
         if (t.entity() == target) {
            return true;
         }
      }

      return false;
   }

   private static void clearTestSpawns(UUID id) {
      List<BlackFlashTodo.TestSpawn> list = TEST_SPAWNS.remove(id);
      if (list != null) {
         for (BlackFlashTodo.TestSpawn t : list) {
            if (!t.entity().isRemoved()) {
               t.entity().discard();
            }
         }
      }
   }

   private static void spawnTrail(ServerPlayer p) {
      BlackFlashConfig cfg = BlackFlashConfig.get();
      ServerLevel w = (ServerLevel)p.level();
      Vec3 back = HighFiveHandler.horizontalForward(p).scale(-0.5);
      if (cfg.slideFireImmune) {
         p.clearFire();
      }

      if (cfg.slideWaterParticles) {
         BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
         if (w.getFluidState(below).is(FluidTags.WATER)) {
            double sy = p.getY() + 0.05;
            w.sendParticles(ParticleTypes.SPLASH, p.getX(), sy, p.getZ(), 10, 0.35, 0.05, 0.35, 0.15);
            w.sendParticles(ParticleTypes.FISHING, p.getX() + back.x * 2.0, sy, p.getZ() + back.z * 2.0, 6, 0.25, 0.0, 0.25, 0.02);
            w.sendParticles(ParticleTypes.BUBBLE_POP, p.getX(), sy, p.getZ(), 3, 0.3, 0.05, 0.3, 0.02);
         }
      }

      if (cfg.slideGroundScrape && p.onGround()) {
         BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
         BlockState ground = w.getBlockState(under);
         if (!ground.isAir() && ground.getFluidState().isEmpty()) {
            double gx = p.getX() + back.x * 0.6;
            double gz = p.getZ() + back.z * 0.6;
            double gy = p.getY() + 0.05;
            w.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), gx, gy, gz, 8, 0.25, 0.03, 0.25, 0.15);
            w.sendParticles(ParticleTypes.CRIT, gx, gy + 0.1, gz, 2, 0.2, 0.05, 0.2, 0.25);
         }
      }

      if (!cfg.slideAura && cfg.slideTrailParticles) {
         double x = p.getX() + back.x;
         double y = p.getY() + 0.5;
         double z = p.getZ() + back.z;
         w.sendParticles(new DustParticleOptions(14684202, 1.5F), x, y, z, 3, 0.18, 0.25, 0.18, 0.0);
         w.sendParticles(new DustParticleOptions(394758, 1.8F), x, y, z, 3, 0.18, 0.25, 0.18, 0.0);
         w.sendParticles(ParticleTypes.SQUID_INK, x, y, z, 1, 0.1, 0.1, 0.1, 0.0);
      }
   }

   private static void tick(MinecraftServer server) {
      long now = System.currentTimeMillis();

      for (ServerPlayer p : server.getPlayerList().getPlayers()) {
         Vec3 pos = p.position();
         Vec3 last = LAST_POS.put(p.getUUID(), pos);
         if (last != null) {
            MEASURED_V.put(p.getUUID(), pos.subtract(last));
         }
      }

      Iterator<BlackFlashTodo.PendingKick> ki = KICKS.iterator();
      List<BlackFlashTodo.PendingKick> due = new ArrayList<>();

      while (ki.hasNext()) {
         BlackFlashTodo.PendingKick k = ki.next();
         if (now >= k.atMs()) {
            ki.remove();
            due.add(k);
         }
      }

      for (BlackFlashTodo.PendingKick k : due) {
         landKick(server, k);
      }

      if (!SLIDES.isEmpty()) {
         for (UUID id : new ArrayList<>(SLIDES.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
               SLIDES.remove(id);
            } else if (now <= SLIDES.get(id).untilMs() && p.isAlive() && !p.isSpectator()) {
               spawnTrail(p);
            } else {
               endSlide(p, true);
            }
         }
      }

      SAFE_FALL.values().removeIf(until -> now > until);
      if (!TEST_SPAWNS.isEmpty()) {
         for (UUID id : new ArrayList<>(TEST_SPAWNS.keySet())) {
            List<BlackFlashTodo.TestSpawn> list = TEST_SPAWNS.get(id);
            if (list.isEmpty() || now > list.get(0).expiresMs()) {
               clearTestSpawns(id);
            }
         }
      }
   }

   private BlackFlashTodo() {
   }

   public record KickCameraPayload(long durationMs) implements CustomPacketPayload {
      public static final Type<BlackFlashTodo.KickCameraPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_kick_camera"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashTodo.KickCameraPayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> buf.writeLong(p.durationMs()), buf -> new BlackFlashTodo.KickCameraPayload(buf.readLong())
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private record PendingKick(ServerPlayer kicker, LivingEntity target, UUID partner, long atMs) {
   }

   private record Slide(long untilMs, UUID partner) {
   }

   public record SlideAuraPayload(UUID player, boolean active, long durationMs, float fadePower, boolean aura, boolean firstPerson, boolean afterimages)
      implements CustomPacketPayload {
      public static final Type<BlackFlashTodo.SlideAuraPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_slide_aura"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashTodo.SlideAuraPayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> {
            buf.writeUUID(p.player());
            buf.writeBoolean(p.active());
            buf.writeLong(p.durationMs());
            buf.writeFloat(p.fadePower());
            buf.writeBoolean(p.aura());
            buf.writeBoolean(p.firstPerson());
            buf.writeBoolean(p.afterimages());
         },
         buf -> new BlackFlashTodo.SlideAuraPayload(
            buf.readUUID(), buf.readBoolean(), buf.readLong(), buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()
         )
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record SlideMissPayload() implements CustomPacketPayload {
      public static final Type<BlackFlashTodo.SlideMissPayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_slide_miss"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashTodo.SlideMissPayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> {}, buf -> new BlackFlashTodo.SlideMissPayload()
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record SlidePayload(boolean active, long durationMs, float startSpeed, float fadePower, boolean onWater, boolean onLava, float fovKick)
      implements CustomPacketPayload {
      public static final Type<BlackFlashTodo.SlidePayload> ID = new Type(Identifier.fromNamespaceAndPath("testcoop", "black_flash_slide"));
      public static final StreamCodec<FriendlyByteBuf, BlackFlashTodo.SlidePayload> CODEC = StreamCodec.ofMember(
         (p, buf) -> {
            buf.writeBoolean(p.active());
            buf.writeLong(p.durationMs());
            buf.writeFloat(p.startSpeed());
            buf.writeFloat(p.fadePower());
            buf.writeBoolean(p.onWater());
            buf.writeBoolean(p.onLava());
            buf.writeFloat(p.fovKick());
         },
         buf -> new BlackFlashTodo.SlidePayload(
            buf.readBoolean(), buf.readLong(), buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readFloat()
         )
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private record TestSpawn(Entity entity, long expiresMs) {
   }
}
