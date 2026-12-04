package com.cooptest;

import com.cooptest.blackflash.BlackFlashDap;
import com.cooptest.bully.BullyDapHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.PlayerLookup;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.UseEntityCallback;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ChargedDapHandler {
   public static final float DAP_RANGE = 1.6F;
   public static volatile boolean heavenRecMode = false;
   public static final float REC_DAP_RANGE = 4.0F;
   public static final long REC_PERFECT_WINDOW_MS = 400L;
   public static final long REC_RELEASE_WINDOW_MS = 1500L;
   public static final long REC_FIRE_DELAY_MS = 500L;
   public static final long REC_FIRE_BUILD_TIME_MS = 500L;
   public static final long REC_HEAVEN_READY_TIME_MS = 1000L;
   public static final double REC_MIN_MOVEMENT_SPEED = 0.0;
   public static final double REC_HEAVEN_MIN_SPEED = 0.0;
   public static final long CHARGE_TIME_MS = 250L;
   public static final long MID_DAP_IMPACT_AT_MS = 210L;
   public static final long MID_DAP_SHAKE_END_MS = 700L;
   public static final float MID_DAP_SHAKE_AMOUNT = 1.05F;
   public static final long RELEASE_WINDOW_MS = 500L;
   public static final long PERFECT_WINDOW_MS = 85L;
   public static final long GOOD_SYNC_MS = 300L;
   public static final long COOLDOWN_MS = 1500L;
   public static final long WHIFF_COOLDOWN_MS = 800L;
   public static final long FIRE_DELAY_MS = 2000L;
   public static final long FIRE_BUILD_TIME_MS = 2000L;
   public static final long MID_WINDOW_MS = 200L;
   public static final long MID_DAP_FREEZE_MS = 880L;
   private static final long PERFECT_DAP_IMPACT_FREEZE_MS = 1210L;
   private static final long PERFECT_DAP_BLOCK_MS = 1210L;
   public static final double MIN_MOVEMENT_SPEED = 1.5;
   public static final long FIRE_GRACE_PERIOD_MS = 500L;
   public static final double SPEED_BONUS_THRESHOLD = 8.0;
   public static final double SPEED_TIER_4_THRESHOLD = 25.0;
   public static final double PERFECT_LEGENDARY_MIN_INDIVIDUAL_SPEED = 10.0;
   public static final int SPEED_HISTORY_TICKS = 40;
   public static final Map<UUID, Long> chargeStartTime = new HashMap<>();
   private static final Map<UUID, SlapCharge> slapOnlyCharges = new HashMap<>();
   private record SlapCharge(ServerPlayer player, ServerLevel world) {}
   public static final Map<UUID, Long> releaseTime = new HashMap<>();
   public static final Map<UUID, UUID> waitingForPartner = new HashMap<>();
   public static final Map<UUID, Long> cooldowns = new HashMap<>();
   public static final Map<UUID, Long> fireStartTime = new HashMap<>();
   public static final Map<UUID, Long> fireGraceTime = new HashMap<>();
   public static final Map<UUID, Float> fireLevel = new HashMap<>();
   public static final Map<UUID, Long> fireMaxedStartTime = new HashMap<>();
   public static final Set<UUID> heavenReady = new HashSet<>();
   public static final long HEAVEN_READY_TIME_MS = 5000L;
   private static final List<ChargedDapHandler.HeavenParticleSpawner> activeHeavenParticles = new ArrayList<>();
   public static final Map<UUID, LinkedList<Double>> speedHistory = new HashMap<>();
   public static final Map<UUID, Integer> impactFreezeTicks = new HashMap<>();
   private static final Map<UUID, DapFreeze> perfectDapFreezeEnd = new HashMap<>();
   private static final Map<UUID, Long> comboCooldown = new HashMap<>();
   private static final Map<UUID, Boolean> fireComboActive = new HashMap<>();
   private static final Map<UUID, Long> underwaterRemovalStart = new HashMap<>();
   private static final Map<UUID, Vec3> underwaterRemovalPos = new HashMap<>();
   private static final Map<UUID, ServerLevel> underwaterRemovalWorld = new HashMap<>();
   private static final long FIRE_DAP_HIT_LENGTH = 2292L;
   private static final long FIRE_IMPACT_TIME = 210L;
   private static final long FIRE_COMBO_QTE_OPEN_MS = 830L;
   private static final long FIRE_COMBO_QTE_CLOSE_MS = 1650L;
   private static final long FIRE_COMBO_FREEZE_MS = 4000L;
   private static final long FIRE_COMBO_ARM_IMPACT = 1330L;
   private static final long FIRE_COMBO_TORNADO = 1460L;
   private static final Map<UUID, Long> fireDapStartTime = new HashMap<>();
   private static final Map<UUID, UUID> fireDapPartner = new HashMap<>();
   private static final Map<UUID, Boolean> inFireDapHit = new HashMap<>();
   private static final Map<UUID, Boolean> fireCircleSpawned = new HashMap<>();
   private static final Map<UUID, Long> fireDapComboRequestTime = new HashMap<>();
   private static final Map<UUID, Long> fireDapComboFreezeEnd = new HashMap<>();
   private static final Map<UUID, ChargedDapHandler.HeavenDapData> heavenPlayers = new HashMap<>();
   private static final List<ChargedDapHandler.TornadoSwirlEntity> activeTornadoSwirls = new ArrayList<>();
   private static long tornadoStartTime = 0L;
   private static boolean tornadoActive = false;
   private static Vec3 tornadoCenter = null;
   private static ServerLevel tornadoWorld = null;
   private static long auraBeamStartTime = 0L;
   private static boolean auraBeamsActive = false;
   private static UUID auraBeamPlayer1 = null;
   private static UUID auraBeamPlayer2 = null;
   private static final Map<UUID, Vec3> smoothTPTarget = new HashMap<>();
   private static final Map<UUID, Integer> smoothTPProgress = new HashMap<>();
   private static final Map<UUID, ArmorStand> fireDapArmorStands = new HashMap<>();
   private static final Map<UUID, ChargedDapHandler.FireDapScheduledEvent> pendingFireArmImpacts = new HashMap<>();
   private static final Map<UUID, ChargedDapHandler.FireDapScheduledEvent> pendingFireTornadoSpawns = new HashMap<>();
   private static final Map<UUID, ChargedDapHandler.FireComboQTE> fireComboQTEs = new HashMap<>();
   private static MinecraftServer serverRef = null;
   private static final List<ChargedDapHandler.SaturnRing> activeSaturnRings = new ArrayList<>();
   private static final Map<UUID, Long> impactFreezeEnd = new HashMap<>();
   private static final long IMPACT_FREEZE_MS = 90L;
   public static final Map<UUID, Long> blockingAnimEndTime = new HashMap<>();
   private static final List<ChargedDapHandler.ScheduledParticles> scheduledParticles = new ArrayList<>();
   private static final Set<UUID> highFivePartners = new HashSet<>();
   private static final Map<UUID, Long> perfectFriendshipLevitation = new HashMap<>();
   private static final Map<UUID, UUID> perfectFriendshipPartner = new HashMap<>();
   public static final Identifier CHARGE_START_ID = Identifier.fromNamespaceAndPath("cooptest", "charged_dap_start");
   public static final Identifier CHARGE_RELEASE_ID = Identifier.fromNamespaceAndPath("cooptest", "charged_dap_release");
   public static final Identifier CHARGE_SYNC_ID = Identifier.fromNamespaceAndPath("cooptest", "charged_dap_sync");
   public static final Identifier DAP_RESULT_ID = Identifier.fromNamespaceAndPath("cooptest", "charged_dap_result");
   public static final Identifier WHIFF_COOLDOWN_ID = Identifier.fromNamespaceAndPath("cooptest", "whiff_cooldown");
   public static final Identifier IMPACT_FRAME_ID = Identifier.fromNamespaceAndPath("cooptest", "impact_frame");
   public static final Identifier PERFECT_DAP_FREEZE_ID = Identifier.fromNamespaceAndPath("cooptest", "perfect_dap_freeze");
   public static final Identifier PERFECT_DAP_IMPACT_FRAME_ID = Identifier.fromNamespaceAndPath("cooptest", "perfect_dap_impact_frame");
   public static final Identifier FACING_DAP_IMPACT_ID = Identifier.fromNamespaceAndPath("cooptest", "facing_dap_impact");
   public static final Identifier FIRE_DAP_J_PRESS_ID = Identifier.fromNamespaceAndPath("cooptest", "fire_dap_j_press");
   public static final Identifier FIRE_DAP_WINDOW_ID = Identifier.fromNamespaceAndPath("cooptest", "fire_dap_window");
   public static final Identifier FIRE_DAP_FREEZE_ID = Identifier.fromNamespaceAndPath("cooptest", "fire_dap_freeze");
   public static final Identifier FIRE_DAP_FP_ID = Identifier.fromNamespaceAndPath("cooptest", "fire_dap_fp");
   public static final double DAP_REACH_FORWARD_OFFSET = 0.7;
   public static final double DAP_REACH_RADIUS = 0.7;
   private static long tickSpeedRestoreTime = 0L;
   private static final Set<UUID> heavenFlightGranted = new HashSet<>();
   private static final float FIRE_COMBO_SHAKE_PLAYERS = 1.3F;
   private static final float FIRE_COMBO_SHAKE_NEARBY = 0.9F;
   private static final double FIRE_COMBO_SHAKE_RADIUS = 32.0;
   private static final int FIRE_COMBO_SHAKE_MS = 650;

   public static float dapRange() {
      return heavenRecMode ? 4.0F : 1.6F;
   }

   public static double minMovementSpeed() {
      return heavenRecMode ? 0.0 : 1.5;
   }

   public static long heavenReadyTimeMs() {
      return heavenRecMode ? 1000L : 5000L;
   }

   public static double heavenMinSpeed() {
      return heavenRecMode ? 0.0 : 10.0;
   }

   public static void applyDapCooldown(ServerPlayer player) {
      if (player != null) {
         long ms = CoopMovesConfig.get().dapCooldownMs;
         cooldowns.put(player.getUUID(), System.currentTimeMillis() + ms);

         try {
            ServerPlayNetworking.send(player, new ChargedDapHandler.WhiffCooldownPayload(ms));
         } catch (Throwable var4) {
         }
      }
   }

   public static long chargeTimeMs() {
      return CoopMovesConfig.get().dapChargeWindowMs;
   }

   public static long releaseWindowMs() {
      return heavenRecMode ? 1500L : CoopMovesConfig.get().dapReleaseWindowMs;
   }

   public static long perfectWindowMs() {
      return heavenRecMode ? 400L : CoopMovesConfig.get().dapPerfectWindowMs;
   }

   public static long cooldownMs() {
      return CoopMovesConfig.get().dapCooldownMs;
   }

   public static long whiffCooldownMs() {
      return CoopMovesConfig.get().dapWhiffCooldownMs;
   }

   public static long fireDelayMs() {
      return heavenRecMode ? 500L : CoopMovesConfig.get().dapFireDelayMs;
   }

   public static long fireBuildTimeMs() {
      return heavenRecMode ? 500L : CoopMovesConfig.get().dapFireBuildTimeMs;
   }

   public static void freezeOnImpact(UUID playerId) {
      long now = System.currentTimeMillis();
      impactFreezeEnd.put(playerId, now + 90L);
   }

   public static boolean isInImpactFreeze(UUID playerId) {
      Long freezeEnd = impactFreezeEnd.get(playerId);
      if (freezeEnd == null) {
         return false;
      } else if (System.currentTimeMillis() >= freezeEnd) {
         impactFreezeEnd.remove(playerId);
         return false;
      } else {
         return true;
      }
   }

   private static void broadcastHeavenReadyStatus(MinecraftServer server, UUID playerId, boolean ready) {
      ChargedDapHandler.HeavenReadyPayload payload = new ChargedDapHandler.HeavenReadyPayload(playerId, ready);

      for (ServerPlayer p : server.getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(p, payload);
      }
   }

   public static void registerPayloads() {
      PayloadTypeRegistry.playC2S().register(ChargedDapHandler.ChargeStartPayload.ID, ChargedDapHandler.ChargeStartPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(ChargedDapHandler.ChargeReleasePayload.ID, ChargedDapHandler.ChargeReleasePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.HeavenReadyPayload.ID, ChargedDapHandler.HeavenReadyPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.ChargeSyncPayload.ID, ChargedDapHandler.ChargeSyncPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.DapResultPayload.ID, ChargedDapHandler.DapResultPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.WhiffCooldownPayload.ID, ChargedDapHandler.WhiffCooldownPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.ImpactFramePayload.ID, ChargedDapHandler.ImpactFramePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.PerfectDapFreezePayload.ID, ChargedDapHandler.PerfectDapFreezePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.PerfectDapImpactFramePayload.ID, ChargedDapHandler.PerfectDapImpactFramePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.FacingDapImpactPayload.ID, ChargedDapHandler.FacingDapImpactPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(ChargedDapHandler.FireDapJPressPayload.ID, ChargedDapHandler.FireDapJPressPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.FireDapWindowPayload.ID, ChargedDapHandler.FireDapWindowPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.FireDapFreezePayload.ID, ChargedDapHandler.FireDapFreezePayload.CODEC);
      PayloadTypeRegistry.playS2C().register(ChargedDapHandler.FireDapFirstPersonPayload.ID, ChargedDapHandler.FireDapFirstPersonPayload.CODEC);
   }

   public static void registerChargeReceivers() {
      ServerTickEvents.END_SERVER_TICK.register(ChargedDapHandler::tickSlapCharges);
      com.cooptest.platform.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
         for (SlapCharge intent : new ArrayList<>(slapOnlyCharges.values())) {
            if (intent.world().getServer() == server && slapOnlyCharges.get(intent.player().getUUID()) == intent)
               clearCharge(intent.player().getUUID(), null);
         }
      });
      ServerPlayNetworking.registerGlobalReceiver(ChargedDapHandler.ChargeStartPayload.ID, (payload, context) -> {
         ServerPlayer player = context.player();
         context.server().execute(() -> {
            if (context.server().getPlayerList().getPlayer(player.getUUID()) != player) return;
            if (CoopMovesConfig.get().enableDap || CoopMovesConfig.get().enableSlap) {
               onChargeStart(player);
            } else {
               cancelCharge(player);
            }
         });
      });
      ServerPlayNetworking.registerGlobalReceiver(ChargedDapHandler.ChargeReleasePayload.ID, (payload, context) -> {
         ServerPlayer player = context.player();
         context.server().execute(() -> {
            if (context.server().getPlayerList().getPlayer(player.getUUID()) != player) return;
            if (CoopMovesConfig.get().enableDap || CoopMovesConfig.get().enableSlap) {
               onChargeRelease(player);
            } else {
               cancelCharge(player);
            }
         });
      });
   }

   public static void register() {
      HeavenCrater.register();
      ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> revokeHeavenFlight(handler.player));
      ServerPlayNetworking.registerGlobalReceiver(ChargedDapHandler.FireDapJPressPayload.ID, (payload, context) -> {
         ServerPlayer player = context.player();
         context.server().execute(() -> onFireComboPress(player));
      });
      UseEntityCallback.EVENT
         .register(
            (player, world, hand, entity, hitResult) -> {
               if (world.isClientSide()) {
                  return InteractionResult.PASS;
               } else if (!(player instanceof ServerPlayer sp)) {
                  return InteractionResult.PASS;
               } else if (entity instanceof ServerPlayer target) {
                  if (!canUseDapInput(sp) || !canUseDapInput(target)) return InteractionResult.PASS;
                  if (sp.isShiftKeyDown()) {
                     return InteractionResult.PASS;
                  }

                  if (getChargePercent(sp.getUUID()) < 0.95F) {
                     return InteractionResult.PASS;
                  }

                  if (getChargePercent(target.getUUID()) < 0.95F) {
                     NormalFacingDapHandler.recordRightClick(sp, target);
                     return InteractionResult.PASS;
                  }

                  if (!NormalFacingDapHandler.isConfirmed(sp.getUUID(), target.getUUID())
                     && !NormalFacingDapHandler.isConfirmedOneSide(target.getUUID(), sp.getUUID())) {
                     NormalFacingDapHandler.recordRightClick(sp, target);
                  } else {
                     NormalFacingDapHandler.clearConfirm(sp.getUUID(), target.getUUID());
                     chargeStartTime.remove(sp.getUUID());
                     chargeStartTime.remove(target.getUUID());
                     broadcastChargeCancel(sp);
                     broadcastChargeCancel(target);
                     NormalFacingDapHandler.start(sp, target);
                  }

                  return InteractionResult.PASS;
               } else {
                  return InteractionResult.PASS;
               }
            }
         );
      ServerTickEvents.END_SERVER_TICK
         .register(
            server -> {
               long now = System.currentTimeMillis();
               serverRef = server;
               Iterator<ChargedDapHandler.ScheduledParticles> particleIt = scheduledParticles.iterator();

               while (particleIt.hasNext()) {
                  ChargedDapHandler.ScheduledParticles sp = particleIt.next();
                  if (now >= sp.spawnTime()) {
                     sp.world().sendParticles(ParticleTypes.CRIT, sp.x(), sp.y(), sp.z(), 15, 0.3, 0.3, 0.3, 0.15);
                     sp.world().sendParticles(ParticleTypes.ENCHANT, sp.x(), sp.y(), sp.z(), 10, 0.2, 0.2, 0.2, 0.1);
                     particleIt.remove();
                  }
               }

               Iterator<Entry<UUID, Long>> underwaterIt = underwaterRemovalStart.entrySet().iterator();

               while (underwaterIt.hasNext()) {
                  Entry<UUID, Long> entry = underwaterIt.next();
                  UUID trackId = entry.getKey();
                  long startTime = entry.getValue();
                  long elapsed = now - startTime;
                  if (elapsed >= 5000L) {
                     underwaterIt.remove();
                     underwaterRemovalPos.remove(trackId);
                     underwaterRemovalWorld.remove(trackId);
                  } else {
                     Vec3 pos = underwaterRemovalPos.get(trackId);
                     ServerLevel world = underwaterRemovalWorld.get(trackId);
                     if (pos != null && world != null && !CoopMovesConfig.get().noGriefMode) {
                        BlockPos centerPos = BlockPos.containing(pos);
                        double radius = 3.0;
                        int radiusInt = (int)Math.ceil(radius);

                        for (int x = -radiusInt; x <= radiusInt; x++) {
                           for (int y = -radiusInt; y <= radiusInt; y++) {
                              for (int z = -radiusInt; z <= radiusInt; z++) {
                                 double distance = Math.sqrt(x * x + y * y + z * z);
                                 if (distance <= radius) {
                                    BlockPos blockPos = centerPos.offset(x, y, z);
                                    if (world.getBlockState(blockPos).is(Blocks.WATER)) {
                                       world.setBlockAndUpdate(blockPos, Blocks.AIR.defaultBlockState());
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }

               Iterator<ChargedDapHandler.HeavenParticleSpawner> heavenParticleIt = activeHeavenParticles.iterator();

               while (heavenParticleIt.hasNext()) {
                  ChargedDapHandler.HeavenParticleSpawner spawner = heavenParticleIt.next();
                  if (now >= spawner.endTime) {
                     heavenParticleIt.remove();
                  } else {
                     ServerLevel world = spawner.world;
                     Vec3 pos = spawner.pos;
                     world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 2, 3.0, 3.0, 3.0, 0.0);
                     world.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y, pos.z, 10, 5.0, 5.0, 5.0, 0.3);
                     world.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 5, 4.0, 4.0, 4.0, 0.2);
                     world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
                  }
               }

               Iterator<Entry<UUID, ChargedDapHandler.HeavenDapData>> heavenIt = heavenPlayers.entrySet().iterator();

               while (heavenIt.hasNext()) {
                  Entry<UUID, ChargedDapHandler.HeavenDapData> entry = heavenIt.next();
                  UUID playerId = entry.getKey();
                  ChargedDapHandler.HeavenDapData data = entry.getValue();
                  long elapsed = now - data.startTime;
                  ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                  if (player == null) {
                     heavenIt.remove();
                  } else {
                     if (elapsed >= 3000L && elapsed <= 9000L) {
                        Vec3 pos = player.position();
                        data.world.sendParticles(ParticleTypes.WHITE_ASH, pos.x, pos.y + 1.0, pos.z, 5, 1.0, 1.0, 1.0, 0.02);
                        data.world.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 3, 0.5, 0.5, 0.5, 0.01);
                     }

                     if (elapsed >= 9500L && elapsed < 9600L) {
                        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 40, 0, false, false));
                     }

                     if (elapsed >= 11500L) {
                        Vec3 returnPos = data.originalMidpoint;
                        UUID partnerId = data.partnerId;
                        ServerPlayer partner = server.getPlayerList().getPlayer(partnerId);
                        if (partner != null) {
                           double dx = partner.getX() - player.getX();
                           double dz = partner.getZ() - player.getZ();
                           float yawTowardsPartner = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                           float yawAwayFromPartner = yawTowardsPartner + 180.0F;
                           revokeHeavenFlight(player);
                           com.cooptest.neoforge.PlayerActions.teleport(player, data.world, returnPos.x, returnPos.y, returnPos.z, yawAwayFromPartner, 0.0F);
                           player.stopFallFlying();
                           player.setDeltaMovement(Vec3.ZERO);
                           com.cooptest.platform.EntityActions.motionSync(player, true);
                           ServerPlayNetworking.send(player, new ChargedDapHandler.PerfectDapFreezePayload(false));
                           PoseNetworking.broadcastAnimState(player, 0);
                           player.removeEffect(MobEffects.NAUSEA);
                           if (partner != null && heavenPlayers.containsKey(partnerId)) {
                              player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 255, false, false));
                              partner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 255, false, false));
                              HeavenCrater.returnBlast(data.world, returnPos);
                           }

                           data.world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), returnPos.x, returnPos.y + 1.0, returnPos.z, 5, 0.5, 0.5, 0.5, 0.0);
                           data.world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, returnPos.x, returnPos.y, returnPos.z, 10, 3.0, 3.0, 3.0, 0.5);
                           ServerPlayer finalPlayer = player;
                           new Thread(() -> {
                              try {
                                 Thread.sleep(3000L);
                                 finalPlayer.level().getServer().execute(() -> ServerPlayNetworking.send(finalPlayer, new HeavenDapPayloads.RestoreVolumePayload()));
                              } catch (InterruptedException e) {
                                 e.printStackTrace();
                              }
                           }).start();
                           if (partner != null && heavenPlayers.containsKey(partnerId)) {
                              for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                                 p.sendSystemMessage(
                                    Component.literal(
                                       "§d§l✨ "
                                          + player.getName().getString()
                                          + " §7and §d§l"
                                          + partner.getName().getString()
                                          + " §7have achieved §d§lPERFECT FRIENDSHIP! ✨"
                                    ),
                                    false
                                 );
                              }

                              server.overworld()
                                 .playSound(
                                    null, returnPos.x, returnPos.y, returnPos.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 3.0F, 1.0F
                                 );
                              server.overworld()
                                 .playSound(null, returnPos.x, returnPos.y, returnPos.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 2.0F, 1.5F);
                           }
                        }

                        heavenIt.remove();
                     }
                  }
               }

               tickFireComboQTEs(server, now);
               Iterator<Entry<UUID, Long>> fireDapIt = fireDapStartTime.entrySet().iterator();

               while (fireDapIt.hasNext()) {
                  Entry<UUID, Long> entry = fireDapIt.next();
                  UUID playerId = entry.getKey();
                  long startTime = entry.getValue();
                  long elapsed = now - startTime;
                  ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                  if (player == null) {
                     fireDapIt.remove();
                     inFireDapHit.remove(playerId);
                     fireDapPartner.remove(playerId);
                  } else if (!inFireDapHit.getOrDefault(playerId, false) && elapsed >= 2292L) {
                     fireDapIt.remove();
                     fireCircleSpawned.remove(playerId);
                  } else {
                     if (elapsed >= 210L && !fireCircleSpawned.getOrDefault(playerId, true) && inFireDapHit.getOrDefault(playerId, false)) {
                        UUID partnerId = fireDapPartner.get(playerId);
                        if (partnerId != null && fireDapStartTime.containsKey(partnerId)) {
                           ServerPlayer partner = server.getPlayerList().getPlayer(partnerId);
                           if (partner != null && !fireCircleSpawned.getOrDefault(partnerId, true)) {
                              spawnFireCircle(player, partner);
                              long freezeEnd = now + (2292L - elapsed);
                              fireDapComboFreezeEnd.put(playerId, freezeEnd);
                              fireDapComboFreezeEnd.put(partnerId, freezeEnd);

                              for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                                 ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFreezePayload(playerId, true));
                                 ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFreezePayload(partnerId, true));
                              }

                              fireCircleSpawned.put(playerId, true);
                              fireCircleSpawned.put(partnerId, true);
                           }
                        }
                     }

                     if (elapsed >= 210L && inFireDapHit.getOrDefault(playerId, false)) {
                        UUID partnerId = fireDapPartner.get(playerId);
                        if (partnerId != null) {
                           ServerPlayer partner = server.getPlayerList().getPlayer(partnerId);
                           if (partner != null) {
                              ArmorStand stand = fireDapArmorStands.get(playerId);
                              if (stand != null && !stand.isRemoved()) {
                                 Vec3 p1Hand = player.position().add(0.0, 1.4, 0.0);
                                 Vec3 p2Hand = partner.position().add(0.0, 1.4, 0.0);
                                 Vec3 handMid = p1Hand.add(p2Hand).scale(0.5);
                                 stand.setPos(handMid.x, handMid.y, handMid.z);
                                 stand.setRemainingFireTicks(0);
                                 smoothDapDescent(player, stand);
                                 smoothDapDescent(partner, stand);
                              }
                           }
                        }
                     }

                     if (elapsed >= 2292L && inFireDapHit.getOrDefault(playerId, false)) {
                        fireDapIt.remove();
                        inFireDapHit.remove(playerId);
                        fireDapComboRequestTime.remove(playerId);
                        DapSessionManager.removeSessionForPlayer(playerId);
                        fireDapComboFreezeEnd.remove(playerId);

                        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                           ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFreezePayload(playerId, false));
                           ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFirstPersonPayload(playerId, false));
                        }

                        PoseNetworking.broadcastAnimState(player, 0);
                        releaseFireDapLeftovers(playerId);
                     }
                  }
               }

               for (Entry<UUID, Long> entry : new HashMap<>(fireDapComboFreezeEnd).entrySet()) {
                  UUID playerId = entry.getKey();
                  ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                  if (player != null && !inFireDapHit.getOrDefault(playerId, false)) {
                     UUID partnerId = fireDapPartner.get(playerId);
                     if (partnerId != null) {
                        ServerPlayer partner = server.getPlayerList().getPlayer(partnerId);
                        if (partner != null) {
                           teleportFireDapFacingEachOther(player, partner, 1.2);
                        }
                     }
                  }
               }

               Iterator<Entry<UUID, ChargedDapHandler.FireDapScheduledEvent>> armIt = pendingFireArmImpacts.entrySet().iterator();

               while (armIt.hasNext()) {
                  Entry<UUID, ChargedDapHandler.FireDapScheduledEvent> entry = armIt.next();
                  ChargedDapHandler.FireDapScheduledEvent event = entry.getValue();
                  if (now >= event.executeTime) {
                     executeFireArmImpact(event.p1, event.p2);
                     armIt.remove();
                  }
               }

               Iterator<Entry<UUID, ChargedDapHandler.FireDapScheduledEvent>> tornadoIt = pendingFireTornadoSpawns.entrySet().iterator();

               while (tornadoIt.hasNext()) {
                  Entry<UUID, ChargedDapHandler.FireDapScheduledEvent> entry = tornadoIt.next();
                  ChargedDapHandler.FireDapScheduledEvent event = entry.getValue();
                  if (now >= event.executeTime) {
                     spawnFireTornado(event.p1, event.p2);
                     tornadoIt.remove();
                  }
               }

               if (auraBeamsActive && server != null) {
                  long elapsed = now - auraBeamStartTime;
                  if (elapsed < 4000L) {
                     ServerPlayer p1 = server.getPlayerList().getPlayer(auraBeamPlayer1);
                     ServerPlayer p2 = server.getPlayerList().getPlayer(auraBeamPlayer2);
                     if (p1 != null && p2 != null) {
                        spawnAnimatedAuraBeam(p1, elapsed);
                        spawnAnimatedAuraBeam(p2, elapsed);
                     }
                  } else {
                     auraBeamsActive = false;
                  }
               }

               Iterator<Entry<UUID, Vec3>> tpIt = smoothTPTarget.entrySet().iterator();

               while (tpIt.hasNext()) {
                  Entry<UUID, Vec3> entry = tpIt.next();
                  UUID playerId = entry.getKey();
                  Vec3 target = entry.getValue();
                  ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                  if (player == null) {
                     tpIt.remove();
                     smoothTPProgress.remove(playerId);
                  } else {
                     int progress = smoothTPProgress.getOrDefault(playerId, 0);
                     if (progress < 10) {
                        Vec3 current = player.position();
                        double t = (progress + 1) / 10.0;
                        Vec3 newPos = new Vec3(
                           current.x + (target.x - current.x) * t, current.y + (target.y - current.y) * t, current.z + (target.z - current.z) * t
                        );
                        UUID partnerId = fireDapPartner.get(playerId);
                        if (partnerId != null) {
                           ServerPlayer partner = server.getPlayerList().getPlayer(partnerId);
                           if (partner != null) {
                              double dx = partner.position().x - newPos.x;
                              double dz = partner.position().z - newPos.z;
                              float yaw = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                              com.cooptest.neoforge.PlayerActions.teleport(player, player.level(), newPos.x, newPos.y, newPos.z, yaw, player.getXRot());
                           }
                        }

                        smoothTPProgress.put(playerId, progress + 1);
                     } else {
                        tpIt.remove();
                        smoothTPProgress.remove(playerId);
                     }
                  }
               }

               if (tornadoActive && tornadoCenter != null && tornadoWorld != null) {
                  long elapsed = now - tornadoStartTime;
                  if (elapsed < 5000L) {
                     if (elapsed % 40L == 0L) {
                        for (int i = 0; i < 12; i++) {
                           double startAngle = i * 30;
                           double startRadius = 3.0 + Math.random() * 2.0;
                           ChargedDapHandler.TornadoSwirlEntity swirl = new ChargedDapHandler.TornadoSwirlEntity(
                              tornadoWorld, tornadoCenter, startAngle, startRadius
                           );
                           activeTornadoSwirls.add(swirl);
                        }
                     }
                  } else {
                     tornadoActive = false;
                     activeTornadoSwirls.clear();
                  }

                  Iterator<ChargedDapHandler.TornadoSwirlEntity> swirlIt = activeTornadoSwirls.iterator();

                  while (swirlIt.hasNext()) {
                     ChargedDapHandler.TornadoSwirlEntity swirl = swirlIt.next();
                     boolean stillAlive = swirl.tick();
                     if (!stillAlive) {
                        swirlIt.remove();
                     }
                  }

                  if (tornadoCenter != null && tornadoWorld != null) {
                     double tornadoRadius = 30.0;
                     UUID shieldPlayer1 = auraBeamPlayer1;
                     UUID shieldPlayer2 = auraBeamPlayer2;
                     AABB searchBox = new AABB(
                        tornadoCenter.x - tornadoRadius,
                        tornadoCenter.y,
                        tornadoCenter.z - tornadoRadius,
                        tornadoCenter.x + tornadoRadius,
                        tornadoCenter.y + 70.0,
                        tornadoCenter.z + tornadoRadius
                     );

                     for (Entity entity : tornadoWorld.getEntities(null, searchBox)) {
                        if (!entity.getUUID().equals(shieldPlayer1) && !entity.getUUID().equals(shieldPlayer2)) {
                           Vec3 entityPos = entity.position();
                           double dx = entityPos.x - tornadoCenter.x;
                           double dz = entityPos.z - tornadoCenter.z;
                           double distanceToCenter = Math.sqrt(dx * dx + dz * dz);
                           if (distanceToCenter >= tornadoRadius - 2.0 && distanceToCenter <= tornadoRadius + 2.0) {
                              Vec3 direction = new Vec3(dx, 0.0, dz).normalize();
                              entity.setDeltaMovement(direction.x * 2.0, 0.5, direction.z * 2.0);
                              com.cooptest.platform.EntityActions.motionSync(entity, true);
                              if (entity instanceof LivingEntity living) {
                                 living.hurt(living.damageSources().magic(), 5.0F);
                              }
                           }

                           if (entity instanceof Projectile && distanceToCenter >= tornadoRadius - 3.0) {
                              entity.discard();
                           }
                        }
                     }
                  }
               }

               Iterator<Entry<UUID, Long>> freezeIt = fireDapComboFreezeEnd.entrySet().iterator();

               while (freezeIt.hasNext()) {
                  Entry<UUID, Long> entry = freezeIt.next();
                  if (now >= entry.getValue()) {
                     UUID playerId = entry.getKey();

                     for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFreezePayload(playerId, false));
                     }

                     freezeIt.remove();
                     fireDapPartner.remove(playerId);
                     ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                     if (player != null) {
                        PoseNetworking.broadcastAnimState(player, 0);
                     }

                     if (!inFireDapHit.getOrDefault(playerId, false)) {
                        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                           ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFirstPersonPayload(playerId, false));
                        }

                        releaseFireDapLeftovers(playerId);
                     }
                  }
               }

               Iterator<ChargedDapHandler.SaturnRing> ringIt = activeSaturnRings.iterator();

               while (ringIt.hasNext()) {
                  ChargedDapHandler.SaturnRing ring = ringIt.next();
                  if (now >= ring.endTime) {
                     ringIt.remove();
                  } else {
                     long elapsed = now - ring.startTime;
                     double rotationAngle = elapsed / 100.0 * 360.0;
                     double radius = 50.0;
                     ServerLevel world = server.overworld();

                     for (double angle = 0.0; angle < 360.0; angle += 5.0) {
                        double rad = Math.toRadians(angle + rotationAngle);
                        double x = ring.center.x + Math.cos(rad) * radius;
                        double z = ring.center.z + Math.sin(rad) * radius;
                        double y = ring.center.y;
                        world.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.1, 0.1, 0.1, 0.01);
                        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.5, z, 1, 0.05, 0.05, 0.05, 0.0);
                     }
                  }
               }

               for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                  UUID id = player.getUUID();
                  if (impactFreezeTicks.containsKey(id)) {
                     int remaining = impactFreezeTicks.get(id);
                     if (remaining > 0) {
                        player.setDeltaMovement(0.0, Math.min(0.0, player.getDeltaMovement().y), 0.0);
                        com.cooptest.platform.EntityActions.motionSync(player, true);
                        impactFreezeTicks.put(id, remaining - 1);
                     } else {
                        impactFreezeTicks.remove(id);
                     }
                  }

                  Vec3 velocity = getEffectiveVelocity(player);
                  double speed = velocity.length() * 20.0;
                  LinkedList<Double> history = speedHistory.computeIfAbsent(id, k -> new LinkedList<>());
                  history.addLast(speed);

                  while (history.size() > 40) {
                     history.removeFirst();
                  }

                  if (slapOnlyCharges.containsKey(id)) continue;
                  if (waitingForPartner.containsKey(id)) {
                     // A released hand keeps its charge/fire at release, not at the partner's later release.
                     continue;
                  }
                  if (chargeStartTime.containsKey(id)) {
                     float charge = getChargePercent(id);
                     double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z) * 20.0;
                     if (charge >= 0.99F) {
                        boolean isMoving = horizontalSpeed >= minMovementSpeed();
                        if (isMoving) {
                           fireGraceTime.remove(id);
                           if (!CoopMovesConfig.get().enableFireDap) {
                              fireStartTime.remove(id);
                              fireLevel.put(id, 0.0F);
                           } else {
                              if (!fireStartTime.containsKey(id)) {
                                 fireStartTime.put(id, now);
                              }

                              long timeAtFullCharge = now - fireStartTime.get(id);
                              if (timeAtFullCharge >= fireDelayMs()) {
                                 long fireBuildTime = timeAtFullCharge - fireDelayMs();
                                 float fire = Math.min(1.0F, (float)fireBuildTime / (float)fireBuildTimeMs());
                                 fireLevel.put(id, fire);
                                 spawnFireHandParticles(player, fire);
                                 if (fire >= 0.99F) {
                                    if (!fireMaxedStartTime.containsKey(id)) {
                                       fireMaxedStartTime.put(id, now);
                                    }

                                    long timeAtMaxFire = now - fireMaxedStartTime.get(id);
                                    if (timeAtMaxFire >= heavenReadyTimeMs() && !heavenReady.contains(id)) {
                                       heavenReady.add(id);
                                       player.level()
                                          .playSound(
                                             null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F
                                          );
                                       com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§d§l✨ HEAVEN READY! ✨ §7(Fire UI broken!)"), true);
                                       ChargedDapHandler.HeavenReadyPayload payload = new ChargedDapHandler.HeavenReadyPayload(id, true);

                                       for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                                          ServerPlayNetworking.send(p, payload);
                                       }
                                    }
                                 } else {
                                    fireMaxedStartTime.remove(id);
                                 }
                              } else {
                                 fireLevel.put(id, 0.0F);
                              }
                           }
                        } else {
                           if (!fireGraceTime.containsKey(id)) {
                              fireGraceTime.put(id, now);
                           }

                           long graceDuration = now - fireGraceTime.get(id);
                           if (graceDuration > 500L) {
                              fireStartTime.remove(id);
                              fireLevel.put(id, 0.0F);
                              fireMaxedStartTime.remove(id);
                              if (heavenReady.remove(id)) {
                                 broadcastHeavenReadyStatus(server, id, false);
                              }
                           }
                        }
                     } else {
                        fireStartTime.remove(id);
                        fireGraceTime.remove(id);
                        fireLevel.put(id, 0.0F);
                        fireMaxedStartTime.remove(id);
                        if (heavenReady.remove(id)) {
                           broadcastHeavenReadyStatus(server, id, false);
                        }
                     }
                  } else {
                     fireStartTime.remove(id);
                     fireGraceTime.remove(id);
                     fireLevel.remove(id);
                     fireMaxedStartTime.remove(id);
                     if (heavenReady.remove(id)) {
                        broadcastHeavenReadyStatus(server, id, false);
                     }
                  }
               }

               for (Entry<UUID, UUID> entry : new ArrayList<>(waitingForPartner.entrySet())) {
                  UUID waiterId = entry.getKey();
                  Long releaseT = releaseTime.get(waiterId);
                  ServerPlayer waiter = server.getPlayerList().getPlayer(waiterId);
                  ServerPlayer partner = server.getPlayerList().getPlayer(entry.getValue());
                  boolean expired = releaseT == null || now - releaseT > releaseWindowMs();
                  if (expired || waiter == null || partner == null || waiter.level() != partner.level()
                        || !canParticipateInCharge(waiter) || !canParticipateInCharge(partner)) {
                     cancelPendingDap(waiterId, server, expired);
                  }
               }

               for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                  if (chargeStartTime.containsKey(player.getUUID()) && !slapOnlyCharges.containsKey(player.getUUID())) {
                     float charge = getChargePercent(player.getUUID());
                     float fire = fireLevel.getOrDefault(player.getUUID(), 0.0F);
                     ChargedDapHandler.ChargeSyncPayload syncPayload = new ChargedDapHandler.ChargeSyncPayload(player.getUUID(), charge, fire, true);

                     for (ServerPlayer other : PlayerLookup.tracking(player)) {
                        ServerPlayNetworking.send(other, syncPayload);
                     }

                     ServerPlayNetworking.send(player, syncPayload);
                  }
               }
            }
         );
   }

   private static void spawnFireHandParticles(ServerPlayer player, float fireLevel) {
      if (!(Math.random() > 0.33)) {
         ServerLevel world = player.level();
         Vec3 pos = player.position();
         float yaw = player.getYRot();
         double yawRad = Math.toRadians(yaw);
         double rightX = -Math.cos(yawRad) * 0.4;
         double rightZ = -Math.sin(yawRad) * 0.4;
         double handX = pos.x + rightX;
         double handY = pos.y + 1.3;
         double handZ = pos.z + rightZ;
         world.sendParticles(ParticleTypes.FLAME, handX, handY, handZ, 1, 0.06, 0.06, 0.06, 0.005);
         if (fireLevel > 0.6F) {
            world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, handX, handY, handZ, 1, 0.05, 0.05, 0.05, 0.003);
         }
      }
   }

   private static boolean canUseDapInput(ServerPlayer player) {
      UUID id = player.getUUID();
      return CoopMovesConfig.get().enableDap && !slapOnlyCharges.containsKey(id)
         && !(chargeStartTime.containsKey(id) && SlapHandler.isSlapFish(player.getMainHandItem()));
   }

   private static void tickSlapCharges(MinecraftServer server) {
      serverRef = server;
      for (UUID id : new ArrayList<>(chargeStartTime.keySet())) {
         ServerPlayer player = server.getPlayerList().getPlayer(id);
         if (player == null) continue;
         if (!slapOnlyCharges.containsKey(id)) {
            if (!CoopMovesConfig.get().enableDap) { cancelCharge(player); continue; }
            if (CoopMovesConfig.get().enableSlap && SlapHandler.isSlapFish(player.getMainHandItem()))
               slapOnlyCharges.put(id, new SlapCharge(player, player.level()));
         }
      }
      for (SlapCharge intent : new ArrayList<>(slapOnlyCharges.values())) {
         if (intent.world().getServer() != server) continue;
         ServerPlayer player = intent.player(); UUID id = player.getUUID();
         if (slapOnlyCharges.get(id) != intent) continue;
         if (server.getPlayerList().getPlayer(id) != player || player.level() != intent.world()) { clearCharge(id, null); continue; }
         if (!chargeStartTime.containsKey(id) || !CoopMovesConfig.get().enableSlap || !canParticipateInCharge(player)
               || !player.getMainHandItem().isEmpty() && !SlapHandler.isSlapFish(player.getMainHandItem())) {
            cancelCharge(player); continue;
         }
         fireLevel.put(id, 0f); fireStartTime.remove(id); fireGraceTime.remove(id); fireMaxedStartTime.remove(id);
         if (heavenReady.remove(id)) broadcastHeavenReadyStatus(server, id, false);
         var payload = new ChargeSyncPayload(id, getChargePercent(id), 0f, true);
         ServerPlayNetworking.send(player, payload);
         for (ServerPlayer other : PlayerLookup.tracking(player)) ServerPlayNetworking.send(other, payload);
      }
   }

   private static void onChargeStart(ServerPlayer player) {
      UUID uuid = player.getUUID();
      if (!canParticipateInCharge(player)) {
         cancelCharge(player);
         return;
      }
      if (chargeStartTime.containsKey(uuid)) return;
      boolean comboCooldown = isInComboCooldown(uuid);
      if (isInFireDapBlockingState(uuid) || fireComboQTEs.containsKey(uuid) || HighfiveDapHandler.isInHighfiveDap(uuid)
            || HighFiveHandler.hasHandRaised(uuid) || HighFiveHandler.isInBlockingAnimation(uuid)
            || comboCooldown || FallCatchHandler.isInCatchReadyMode(uuid) || isOnCooldown(uuid)
            || !player.getMainHandItem().isEmpty() && !(CoopMovesConfig.get().enableSlap && SlapHandler.isSlapFish(player.getMainHandItem()))) {
         if (comboCooldown) com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§cWait 1 second after combo!"), true);
         cancelCharge(player);
         return;
      }
      SlapHandler.cancelPendingAttack(player);
      DapImpactTimeline.abandon(uuid);
      PoseState readyPose = PoseNetworking.poseStates.getOrDefault(uuid, PoseState.NONE);
      if (readyPose == PoseState.PUSH_IDLE) {
         com.cooptest.highfive.ReadyPushHandler.cancelReadiness(uuid);
         PushInteractionHandler.cancelReadiness(uuid);
         PoseNetworking.broadcastPoseChange(player.level().getServer(), uuid, PoseState.NONE);
         PoseNetworking.broadcastAnimState(player, CoopAnimationHandler.AnimState.NONE.ordinal());
      }
      slapOnlyCharges.remove(uuid);
      chargeStartTime.put(uuid, System.currentTimeMillis());
      if (!CoopMovesConfig.get().enableDap || SlapHandler.isSlapFish(player.getMainHandItem()))
         slapOnlyCharges.put(uuid, new SlapCharge(player, player.level()));
      fireLevel.put(uuid, 0.0F);
      ChargedDapHandler.ChargeSyncPayload payload = new ChargedDapHandler.ChargeSyncPayload(uuid, 0.0F, 0.0F, true);
      ServerPlayNetworking.send(player, payload);
      for (ServerPlayer other : PlayerLookup.tracking(player)) ServerPlayNetworking.send(other, payload);
      player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
         (SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.5F, 0.8F);
   }

   private static void cancelCharge(ServerPlayer player) {
      cancelPendingFor(player.getUUID(), player.level().getServer());
      clearCharge(player.getUUID(), player.level().getServer());
   }

   private static void onChargeRelease(ServerPlayer player) {
      UUID uuid = player.getUUID();
      if (!CoopMovesConfig.get().enableDap && !slapOnlyCharges.containsKey(uuid)) { cancelCharge(player); return; }
      if (!canParticipateInCharge(player)) {
         cancelCharge(player);
         return;
      }
      if (waitingForPartner.containsKey(uuid)) return;
      for (Entry<UUID, UUID> entry : new ArrayList<>(waitingForPartner.entrySet())) {
         if (entry.getValue().equals(uuid)) {
            Long released = releaseTime.get(entry.getKey());
            if (released == null || System.currentTimeMillis() - released > releaseWindowMs()) {
               cancelPendingDap(entry.getKey(), player.level().getServer(), true);
               return;
            }
         }
      }
      if (chargeStartTime.containsKey(uuid)) {
         boolean slapOnly = slapOnlyCharges.containsKey(uuid) || SlapHandler.isSlapFish(player.getMainHandItem());
         if (slapOnly) {
            if (!player.getMainHandItem().isEmpty() && !SlapHandler.isSlapFish(player.getMainHandItem())) { cancelCharge(player); return; }
            long duration = System.currentTimeMillis() - chargeStartTime.get(uuid);
            boolean hit = CoopMovesConfig.get().enableSlap && getChargePercent(uuid) >= .95f && SlapHandler.checkSlapOnRelease(player, duration);
            clearCharge(uuid, player.level().getServer());
            if (!hit && CoopMovesConfig.get().enableSlap) {
               executeWhiff(player);
               cooldowns.put(uuid, System.currentTimeMillis() + whiffCooldownMs());
               broadcastWhiffCooldown(player, cooldowns.get(uuid));
            }
            return;
         }
         long now = System.currentTimeMillis();
         float myCharge = getChargePercent(uuid);
         float myFire = fireLevel.getOrDefault(uuid, 0.0F);
         if (myCharge >= 0.95F) {
            boolean partnerAlsoCharging = chargeStartTime.keySet()
               .stream()
               .filter(uid -> !uid.equals(uuid))
               .anyMatch(
                  uid -> {
                     ServerPlayer nearby = player.level()
                        .players()
                        .stream()
                        .filter(p -> p.getUUID().equals(uid) && canPairCharge(player, p) && player.distanceTo(p) < 2.5F)
                        .findFirst()
                        .orElse(null);
                     return nearby != null;
                  }
               );
            long chargeDurationMs = now - chargeStartTime.getOrDefault(uuid, now);
            if (!partnerAlsoCharging && SlapHandler.checkSlapOnRelease(player, chargeDurationMs)) {
               chargeStartTime.remove(uuid);
               fireLevel.remove(uuid);
               fireStartTime.remove(uuid);
               if (heavenReady.remove(uuid)) {
                  broadcastHeavenReadyStatus(player.level().getServer(), uuid, false);
               }

               broadcastChargeCancel(player);
               return;
            }
         }

         List<ServerPlayer> allPartners = findAllDapPartners(player);
         if (allPartners.size() >= 2) {
            ServerPlayer tp2 = allPartners.get(0);
            ServerPlayer tp3 = allPartners.get(1);
            Long t2 = chargeStartTime.get(tp2.getUUID());
            Long t3 = chargeStartTime.get(tp3.getUUID());
            if (t2 != null && t3 != null) {
               long maxDiff = Math.max(Math.abs(now - t2), Math.max(Math.abs(now - t3), Math.abs(t2 - t3)));
               if (maxDiff <= releaseWindowMs() * 2L) {
                  executeTripleDap(player, tp2, tp3);

                  for (ServerPlayer tp : new ServerPlayer[]{player, tp2, tp3}) {
                     UUID tid = tp.getUUID();
                     chargeStartTime.remove(tid);
                     fireLevel.remove(tid);
                     fireStartTime.remove(tid);
                     if (heavenReady.remove(tid)) {
                        broadcastHeavenReadyStatus(tp.level().getServer(), tid, false);
                     }

                     broadcastChargeCancel(tp);
                  }

                  return;
               }
            }
         }

         ServerPlayer partner = findAnyDapPartner(player);
         if (partner != null || !DapRunHandler.justFired(player.getUUID())) {
            if (partner == null) {
               executeWhiff(player);
               chargeStartTime.remove(uuid);
               fireLevel.remove(uuid);
               fireStartTime.remove(uuid);
               if (heavenReady.remove(uuid)) {
                  broadcastHeavenReadyStatus(player.level().getServer(), uuid, false);
               }

               broadcastChargeCancel(player);
               long cooldownEnd = now + whiffCooldownMs();
               cooldowns.put(uuid, cooldownEnd);
               broadcastWhiffCooldown(player, cooldownEnd);
               com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§c✗ Whiff! 0.8s cooldown"), true);
            } else {
               UUID partnerId = partner.getUUID();
               if (HighFiveHandler.hasHandRaised(partnerId) && !chargeStartTime.containsKey(partnerId) && HighfiveDapHandler.tryStart(player, partner)) {
                  chargeStartTime.remove(uuid);
                  fireLevel.remove(uuid);
                  fireStartTime.remove(uuid);
                  if (heavenReady.remove(uuid)) {
                     broadcastHeavenReadyStatus(player.level().getServer(), uuid, false);
                  }

                  broadcastChargeCancel(player);
               } else {
                  if (waitingForPartner.containsKey(partnerId) && waitingForPartner.get(partnerId).equals(uuid)) {
                     Long partnerReleaseTime = releaseTime.get(partnerId);
                     if (partnerReleaseTime == null || now - partnerReleaseTime > releaseWindowMs()) {
                        cancelPendingDap(partnerId, player.level().getServer(), true);
                        return;
                     }
                     float partnerCharge = getChargePercent(partnerId);
                     float partnerFire = fireLevel.getOrDefault(partnerId, 0.0F);
                     executeDap(player, partner, myCharge, partnerCharge, myFire, partnerFire, 1.0F, partnerReleaseTime, now);
                     waitingForPartner.remove(partnerId);
                     releaseTime.remove(partnerId);
                     chargeStartTime.remove(uuid);
                     chargeStartTime.remove(partnerId);
                     fireLevel.remove(uuid);
                     fireLevel.remove(partnerId);
                     fireStartTime.remove(uuid);
                     fireStartTime.remove(partnerId);
                     if (heavenReady.remove(uuid)) {
                        broadcastHeavenReadyStatus(player.level().getServer(), uuid, false);
                     }

                     if (heavenReady.remove(partnerId)) {
                        broadcastHeavenReadyStatus(partner.level().getServer(), partnerId, false);
                     }

                     broadcastChargeCancel(player);
                     broadcastChargeCancel(partner);
                  } else {
                     releaseTime.put(uuid, now);
                     waitingForPartner.put(uuid, partnerId);
                     player.level()
                        .playSound(
                           null, player.getX(), player.getY(), player.getZ(), (SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7F, 1.2F
                        );
                  }
               }
            }
         }
      }
   }

   private static Vec3 dapReachPoint(ServerPlayer player) {
      Vec3 fwd = HighFiveHandler.horizontalForward(player);
      Vec3 pos = player.position();
      return new Vec3(pos.x + fwd.x * 0.7, pos.y + 1.3, pos.z + fwd.z * 0.7);
   }

   private static boolean dapReachPointsOverlap(ServerPlayer a, ServerPlayer b) {
      Vec3 ra = dapReachPoint(a);
      Vec3 rb = dapReachPoint(b);
      return Math.hypot(ra.x - rb.x, ra.z - rb.z) <= 0.7;
   }

   private static ServerPlayer findAnyDapPartner(ServerPlayer player) {
      AABB searchBox = player.getBoundingBox().inflate(dapRange());

      for (ServerPlayer other : player.level().players()) {
         if (other != player && canPairCharge(player, other) && !isOnCooldown(other.getUUID()) && !BullyDapHandler.isPrimed(other.getUUID()) && !BullyDapHandler.isInBullyDap(other.getUUID())) {
            boolean isReady = chargeStartTime.containsKey(other.getUUID()) || HighFiveHandler.hasHandRaised(other.getUUID());
            if (isReady && searchBox.intersects(other.getBoundingBox())) {
               if (heavenRecMode || dapReachPointsOverlap(player, other)) {
                  return other;
               }

               if (DapRunHandler.tryDapRun(player, other)) {
                  return null;
               }
            }
         }
      }

      return null;
   }

   private static List<ServerPlayer> findAllDapPartners(ServerPlayer player) {
      AABB searchBox = player.getBoundingBox().inflate(1.6F);
      List<ServerPlayer> result = new ArrayList<>();

      for (ServerPlayer other : player.level().players()) {
         if (other != player
            && canPairCharge(player, other)
            && !isOnCooldown(other.getUUID())
            && chargeStartTime.containsKey(other.getUUID())
            && !BullyDapHandler.isPrimed(other.getUUID())
            && !BullyDapHandler.isInBullyDap(other.getUUID())) {
            if (searchBox.intersects(other.getBoundingBox())) {
               result.add(other);
            }

            if (result.size() >= 2) {
               break;
            }
         }
      }

      return result;
   }

   private static boolean canParticipateInCharge(ServerPlayer player) {
      UUID id = player.getUUID();
      PoseState pose = PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE);
      boolean availablePose = pose == PoseState.NONE || !isCharging(id) && pose == PoseState.PUSH_IDLE;
      return player.level().getServer().getPlayerList().getPlayer(id) == player
         && player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle()
         && availablePose && !com.cooptest.highfive.ReadyPushHandler.isMidPush(id)
         && !GrabActionLock.isInGrab(id) && !com.cooptest.bros.BrosHandler.isEngaged(id)
         && !com.cooptest.spin.HandSpinHandler.isInSession(id)
         && !com.cooptest.highfive.HighFiveShakeHandler.isHandshakeClaimed(id)
         && !com.cooptest.highfive.ReadyHugHandler.isInSession(id)
         && !com.cooptest.slap.SlapBuryHandler.isBuried(id)
         && !StrongSlapHandler.isAttackerInSession(id) && !StrongSlapHandler.isVictimInSession(id)
         && !HuddleHandler.isInHuddle(id) && !DapHoldHandler.isInDapHold(id) && !DapSessionManager.isInSession(id)
         && !FacingDapHandler.isActive(id) && !NormalFacingDapHandler.isActive(id);
   }

   private static boolean canPairCharge(ServerPlayer player, ServerPlayer other) {
      UUID id = player.getUUID(), partner = other.getUUID();
      if (!canParticipateInCharge(other) || !CoopMovesConfig.get().enableDap || slapOnlyCharges.containsKey(id)
            || slapOnlyCharges.containsKey(partner)
            || chargeStartTime.containsKey(partner) && SlapHandler.isSlapFish(other.getMainHandItem())) return false;
      for (Entry<UUID, UUID> entry : waitingForPartner.entrySet()) {
         if ((entry.getKey().equals(id) && !entry.getValue().equals(partner))
               || (entry.getValue().equals(id) && !entry.getKey().equals(partner))
               || (entry.getKey().equals(partner) && !entry.getValue().equals(id))
               || (entry.getValue().equals(partner) && !entry.getKey().equals(id))) return false;
      }
      return true;
   }

   private static void clearCharge(UUID id, MinecraftServer server) {
      slapOnlyCharges.remove(id);
      chargeStartTime.remove(id);
      releaseTime.remove(id);
      waitingForPartner.remove(id);
      fireLevel.remove(id);
      fireStartTime.remove(id);
      fireGraceTime.remove(id);
      fireMaxedStartTime.remove(id);
      if (heavenReady.remove(id) && server != null) broadcastHeavenReadyStatus(server, id, false);
      if (server != null) broadcastChargeCancel(server.getPlayerList().getPlayer(id));
   }

   private static void cancelPendingDap(UUID waiterId, MinecraftServer server, boolean expired) {
      UUID partnerId = waitingForPartner.get(waiterId);
      ServerPlayer waiter = server == null ? null : server.getPlayerList().getPlayer(waiterId);
      ServerPlayer partner = server == null || partnerId == null ? null : server.getPlayerList().getPlayer(partnerId);
      if (expired && waiter != null && partner != null && waiter.level() == partner.level()
            && canParticipateInCharge(waiter) && canParticipateInCharge(partner)) executeFizzle(waiter, partner);
      clearCharge(waiterId, server);
      if (partnerId != null) clearCharge(partnerId, server);
      if (expired && waiter != null) {
         cooldowns.put(waiterId, System.currentTimeMillis() + whiffCooldownMs());
         ServerPlayNetworking.send(waiter, new ChargedDapHandler.WhiffCooldownPayload(whiffCooldownMs()));
      }
   }

   private static void cancelPendingFor(UUID id, MinecraftServer server) {
      for (Entry<UUID, UUID> entry : new ArrayList<>(waitingForPartner.entrySet())) {
         if (entry.getKey().equals(id) || entry.getValue().equals(id)) cancelPendingDap(entry.getKey(), server, false);
      }
   }

   private static void executeTripleDap(ServerPlayer p1, ServerPlayer p2, ServerPlayer p3) {
      ServerLevel world = p1.level();
      long now = System.currentTimeMillis();
      Vec3 center = p1.position().add(p2.position()).add(p3.position()).scale(0.3333333333333333);
      ArmorStand stand = new ArmorStand(world, center.x, center.y, center.z);
      stand.setInvisible(true);
      stand.setNoGravity(true);
      com.cooptest.platform.EntityActions.invulnerable(stand, true);
      stand.setSilent(true);
      world.addFreshEntity(stand);
      double radius = 0.7;
      ServerPlayer[] trio = new ServerPlayer[]{p1, p2, p3};

      for (int i = 0; i < 3; i++) {
         double angle = (Math.PI * 2) * i / 3.0;
         double px = center.x + radius * Math.cos(angle);
         double pz = center.z + radius * Math.sin(angle);
         float yaw = (float)(-Math.toDegrees(Math.atan2(center.x - px, center.z - pz)));
         trio[i].teleportTo(world, px, p1.getY(), pz, Set.of(), yaw, 0.0F, true);
         trio[i].setYRot(yaw);
         trio[i].setYBodyRot(yaw);
         trio[i].setYHeadRot(yaw);
         trio[i].yBodyRotO = yaw;
         com.cooptest.platform.EntityActions.swing(trio[i], InteractionHand.MAIN_HAND);
      }

      stand.discard();

      for (ServerPlayer p : trio) {
         cooldowns.put(p.getUUID(), now + cooldownMs());
      }

      for (ServerPlayer p : trio) {
         PoseNetworking.broadcastAnimState(p, CoopAnimationHandler.AnimState.DAP_HIT.ordinal());
      }

      Vec3 cTop = center.add(0.0, 1.4, 0.0);
      world.sendParticles(ParticleTypes.END_ROD, cTop.x, cTop.y, cTop.z, 40, 0.4, 0.4, 0.4, 0.15);
      world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), cTop.x, cTop.y, cTop.z, 3, 0.1, 0.1, 0.1, 0.0);
      world.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, cTop.x, cTop.y, cTop.z, 15, 0.5, 0.5, 0.5, 0.2);
      world.playSound(null, cTop.x, cTop.y, cTop.z, ModSounds.EPIC_DAP, SoundSource.PLAYERS, 1.3F, 1.1F);
      Component msg = Component.literal("§6§l⚡ TRIPLE DAP!");

      for (ServerPlayer p : trio) {
         com.cooptest.neoforge.PlayerActions.message(p, msg, true);
      }
   }

   private static void executeDap(
      ServerPlayer p1, ServerPlayer p2, float charge1, float charge2, float fire1, float fire2, float syncQuality, long releaseTime1, long releaseTime2
   ) {
      if (!DapHoldHandler.isInDapHold(p1.getUUID()) && !DapHoldHandler.isInDapHold(p2.getUUID())) {
         long now = System.currentTimeMillis();
         cooldowns.remove(p1.getUUID());
         cooldowns.remove(p2.getUUID());
         float avgCharge = (charge1 + charge2) / 2.0F;
         float avgFire = (fire1 + fire2) / 2.0F;
         double speed1 = getMaxRecentSpeed(p1.getUUID());
         double speed2 = getMaxRecentSpeed(p2.getUUID());
         double combinedSpeed = speed1 + speed2;
         long timeDiff = Math.abs(releaseTime1 - releaseTime2);
         boolean perfectHit = timeDiff <= perfectWindowMs();
         boolean bothCharging = chargeStartTime.containsKey(p1.getUUID()) && chargeStartTime.containsKey(p2.getUUID());
         int tier = calculateTier(avgCharge, combinedSpeed, avgFire, fire1, fire2);
         if (tier < 3 || !bothCharging || perfectHit || timeDiff <= releaseWindowMs()) {
            boolean isPerfectDap = tier >= 3 && bothCharging && perfectHit;
            boolean isHighTierDap = tier >= 4;
            if (!isPerfectDap && !isHighTierDap && !arePlayersFacingEachOther(p1, p2)) {
               com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§c§lKeep eye contact!"), true);
               com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§c§lKeep eye contact!"), true);
               cooldowns.remove(p1.getUUID());
               cooldowns.remove(p2.getUUID());
               broadcastChargeCancel(p1);
               broadcastChargeCancel(p2);
               PoseNetworking.broadcastAnimState(p1, 0);
               PoseNetworking.broadcastAnimState(p2, 0);
            } else {
               Vec3 pos1 = p1.position();
               Vec3 pos2 = p2.position();
               Vec3 dapPos = pos1.add(pos2).scale(0.5).add(0.0, 0.5, 0.0);
               ServerLevel world = p1.level();
               if (NormalFacingDapHandler.isConfirmed(p1.getUUID(), p2.getUUID())) {
                  NormalFacingDapHandler.clearConfirm(p1.getUUID(), p2.getUUID());
                  NormalFacingDapHandler.start(p1, p2);
               } else if (BlackFlashDap.isAlwaysOn()) {
                  BlackFlashDap.execute(p1, p2, false);
               } else if (isPerfectDap && tier == 3 && BlackFlashDap.rollPerfect(p1, p2, timeDiff, perfectWindowMs())) {
                  BlackFlashDap.execute(p1, p2, true);
               } else {
                  switch (tier) {
                     case 0:
                        executeTier0(world, dapPos, p1, p2);
                        break;
                     case 1:
                        executeTier1(world, dapPos, p1, p2);
                        break;
                     case 2:
                        executeTier2(world, dapPos, p1, p2);
                        break;
                     case 3:
                        executeTier3Great(world, dapPos, p1, p2, perfectHit, bothCharging, timeDiff);
                        break;
                     case 4:
                        executeTier4Legendary(world, dapPos, p1, p2, perfectHit, bothCharging, speed1, speed2);
                        break;
                     case 5:
                        executeTier5FireDap(world, dapPos, p1, p2, perfectHit);
                  }

                  com.cooptest.platform.EntityActions.swing(p1, InteractionHand.MAIN_HAND, true);
                  com.cooptest.platform.EntityActions.swing(p2, InteractionHand.MAIN_HAND, true);
                  MahitoTrollHandler.checkForMahitoTroll(p1, p2);
                  speedHistory.remove(p1.getUUID());
                  speedHistory.remove(p2.getUUID());
                  chargeStartTime.remove(p1.getUUID());
                  chargeStartTime.remove(p2.getUUID());
                  broadcastChargeCancel(p1);
                  broadcastChargeCancel(p2);
                  boolean facingActive = FacingDapHandler.isActive(p1.getUUID()) || FacingDapHandler.isActive(p2.getUUID());
                  if (!facingActive) {
                     if (highFivePartners.contains(p1.getUUID())) {
                        PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.HIGHFIVE_HIT.ordinal());
                        PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.DAP_HIT.ordinal());
                        comboCooldown.put(p1.getUUID(), now + 1000L);
                        comboCooldown.put(p2.getUUID(), now + 1000L);
                     } else if (highFivePartners.contains(p2.getUUID())) {
                        PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.HIGHFIVE_HIT.ordinal());
                        PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.DAP_HIT.ordinal());
                        comboCooldown.put(p1.getUUID(), now + 1000L);
                        comboCooldown.put(p2.getUUID(), now + 1000L);
                     } else {
                        int animOrd = tier <= 2 ? CoopAnimationHandler.AnimState.DAP_HIT_BAD.ordinal() : CoopAnimationHandler.AnimState.DAP_HIT.ordinal();
                        PoseNetworking.broadcastAnimState(p1, animOrd);
                        PoseNetworking.broadcastAnimState(p2, animOrd);
                     }

                     var positioningOwner = DapImpactTimeline.perfectFor(p1, p2);
                     DapPositioning.closeIn(p1, p2, positioningOwner);
                     DapPositioning.faceEachOther(p1, p2, positioningOwner);
                     DapPositioning.openReleaseWindow(p1, p2, false, positioningOwner);
                  }

                  long particleSpawnTime = System.currentTimeMillis() + 250L;
                  boolean ownedParticles = tier <= 3 && DapImpactTimeline.queue(p1, p2, 250L, () -> {
                     world.sendParticles(ParticleTypes.CRIT, dapPos.x, dapPos.y, dapPos.z, 15, 0.3, 0.3, 0.3, 0.15);
                     world.sendParticles(ParticleTypes.ENCHANT, dapPos.x, dapPos.y, dapPos.z, 10, 0.2, 0.2, 0.2, 0.1);
                  });
                  if (!ownedParticles) scheduledParticles.add(new ChargedDapHandler.ScheduledParticles(world, dapPos.x, dapPos.y, dapPos.z, particleSpawnTime));
                  ChargedDapHandler.DapResultPayload result = new ChargedDapHandler.DapResultPayload(
                     dapPos.x, dapPos.y, dapPos.z, p1.getUUID(), p2.getUUID(), tier, perfectHit
                  );

                  for (ServerPlayer other : PlayerLookup.all(p1.level().getServer())) {
                     ServerPlayNetworking.send(other, result);
                  }
               }
            }
         }
      }
   }

   private static int calculateTier(float avgCharge, double combinedSpeed, float avgFire, float fire1, float fire2) {
      if (fire1 >= 0.9F && fire2 >= 0.9F) {
         return 5;
      }

      if (avgCharge >= 0.8F && combinedSpeed >= 25.0) {
         return 4;
      }

      float chargeScore = avgCharge * 100.0F;
      float speedBonus = 0.0F;
      if (combinedSpeed >= 8.0) {
         speedBonus = (float)((combinedSpeed - 8.0) / 17.0 * 30.0);
      }

      float finalScore = chargeScore + speedBonus;
      if (finalScore >= 100.0F) {
         return 3;
      } else if (finalScore >= 70.0F) {
         return 2;
      } else {
         return finalScore >= 40.0F ? 1 : 0;
      }
   }

   private static void executeFizzle(ServerPlayer p1, ServerPlayer p2) {
      ServerLevel world = p1.level();
      Vec3 pos = p1.position().add(p2.position()).scale(0.5).add(0.0, 1.4, 0.0);
      world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.5F);
      world.playSound(null, pos.x, pos.y, pos.z, (SoundEvent)SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.8F, 0.5F);
      world.sendParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 12, 0.4, 0.3, 0.4, 0.03);
      world.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 8, 0.3, 0.3, 0.3, 0.02);
      com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§7*missed!* timing off..."), true);
      com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§7*missed!* timing off..."), true);
      chargeStartTime.remove(p1.getUUID());
      chargeStartTime.remove(p2.getUUID());
      fireLevel.remove(p1.getUUID());
      fireLevel.remove(p2.getUUID());
      if (heavenReady.remove(p1.getUUID())) {
         broadcastHeavenReadyStatus(p1.level().getServer(), p1.getUUID(), false);
      }

      if (heavenReady.remove(p2.getUUID())) {
         broadcastHeavenReadyStatus(p2.level().getServer(), p2.getUUID(), false);
      }

      broadcastChargeCancel(p1);
      broadcastChargeCancel(p2);
      PoseNetworking.broadcastAnimState(p1, 0);
      PoseNetworking.broadcastAnimState(p2, 0);
      UUID p1Id = p1.getUUID();
      UUID p2Id = p2.getUUID();

      for (ServerPlayer p : p1.level().getServer().getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFirstPersonPayload(p1Id, false));
         ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFirstPersonPayload(p2Id, false));
      }

      long now = System.currentTimeMillis();
      cooldowns.put(p1.getUUID(), now + 500L);
      cooldowns.put(p2.getUUID(), now + 500L);
   }

   public static void executeWhiff(ServerPlayer player) {
      ServerLevel world = player.level();
      Vec3 pos = player.position().add(0.0, 1.4, 0.0);
      Vec3 look = player.getLookAngle();
      pos = pos.add(look.scale(0.5));
      if (Math.random() < 0.1) {
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.DAP_MISS, SoundSource.PLAYERS, 1.0F, 1.0F);
      } else {
         world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.6F);
         world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.5F, 1.5F);
      }

      world.sendParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 8, 0.2, 0.2, 0.2, 0.02);
      world.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 5, 0.15, 0.15, 0.15, 0.01);
      setBlockingAnimation(player.getUUID(), 330L);
      PoseNetworking.broadcastAnimState(player, 0);
      UUID playerId = player.getUUID();

      for (ServerPlayer p : player.level().getServer().getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFirstPersonPayload(playerId, false));
      }

      com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§7*whoosh*"), true);
   }

   private static void executeTier0(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      executeOrdinaryTier(world, pos, p1, p2, 0, 0.1);
   }

   private static void executeTier1(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      executeOrdinaryTier(world, pos, p1, p2, 1, 0.3);
   }

   private static void executeTier2(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      executeOrdinaryTier(world, pos, p1, p2, 2, 0.6);
   }

   private static void executeOrdinaryTier(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, int tier, double knockback) {
      DapSession session = DapSessionManager.createSession(p1, p2, 1.4, DapSession.DapType.NORMAL_DAP);
      if (session == null) {
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.DAP_WEAK, SoundSource.PLAYERS, 1.0F, 1.0F);
         spawnPrecisionDapParticles(world, pos, tier);
         String text = switch (tier) {
            case 0 -> "§7Weak dap...";
            case 1 -> "§e✋ Decent Dap!";
            default -> "§a✋ Good Dap! ✋";
         };
         com.cooptest.neoforge.PlayerActions.message(p1, Component.literal(text), true);
         com.cooptest.neoforge.PlayerActions.message(p2, Component.literal(text), true);
      } else {
         var timeline = DapImpactTimeline.start(p1, p2, session);
         session.onComplete(() -> {
            if (!timeline.isCurrent()) return;
            timeline.after(710L, () -> {
               Vec3 midpoint = p1.position().add(p2.position()).scale(0.5).add(0.0, 1.3, 0.0);
               world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 0.9F, 1.1F);
               spawnPrecisionDapParticles(world, midpoint, tier);
            });
            timeline.after(1667L, timeline::resetAnimations);
            timeline.positioned();
            applyKnockback(p1, p2, pos, knockback);
         });
      }
   }

   private static void executeTier3Great(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, boolean perfectHit, boolean bothCharging, long timeDiff) {
      if (bothCharging && !perfectHit && timeDiff <= 200L) {
         executeTier3Mid(world, pos, p1, p2);
      } else {
         if (bothCharging && perfectHit) {
            if (FacingDapHandler.areFacingEachOther(p1, p2) && !FacingDapHandler.isActive(p1.getUUID())) {
               FacingDapHandler.start(p1, p2);
               return;
            }

            DapSession session = DapSessionManager.createSession(p1, p2, 1.5, DapSession.DapType.PERFECT_DAP);
            if (session == null) {
               executeTier3Normal(world, pos, p1, p2);
               return;
            }

            var timeline = DapImpactTimeline.startPerfect(p1, p2, session);
            timeline.whenRetired(() -> DapPositioning.cleanup(timeline));
            smoothRotateToFacePartner(p1, p2, timeline);
            smoothRotateToFacePartner(p2, p1, timeline);
            session.onComplete(() -> {
               if (!timeline.isCurrent()) return;
               startPerfectDapTier3Animation(world, pos, p1, p2, timeline);
               BlackFlashDap.perfectDapSparks(p1, p2, timeline::isCurrent);
            });
         } else {
            executeTier3Normal(world, pos, p1, p2);
         }
      }
   }

   private static void startPerfectDapTier3Animation(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, DapImpactTimeline.Sequence timeline) {
      DapPositioning.faceEachOther(p1, p2, timeline);
      DapPositioning.closeIn(p1, p2, timeline);
      DapPositioning.openReleaseWindow(p1, p2, true, timeline);
      PactHandler.onHandshakeCounted(p1, p2);
      DapFlair.open(world, pos, p1, p2, 0L, 3, false, true);
      timeline.flairOpened();
      com.cooptest.platform.EntityActions.swing(p1, InteractionHand.MAIN_HAND);
      com.cooptest.platform.EntityActions.swing(p2, InteractionHand.MAIN_HAND);
      PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.PERFECT_DAP_HIT.ordinal());
      PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.PERFECT_DAP_HIT.ordinal());
      freezeForSequence(p1, timeline, 1210L);
      freezeForSequence(p2, timeline, 1210L);
      timeline.after(150L, () -> perfectDapImpact(world, pos, p1, p2));
      timeline.after(290L, () -> {
         ServerPlayNetworking.send(p1, new PerfectDapImpactFramePayload(1));
         ServerPlayNetworking.send(p2, new PerfectDapImpactFramePayload(1));
      });
      // Upstream releases movement before its separate input-blocking deadline.
      timeline.after(812L, timeline::releaseMovement);
      timeline.after(1210L, timeline::releaseFreeze);
      timeline.after(1625L, timeline::resetAnimations);
      timeline.after(2410L, () -> DapPositioning.cleanup(timeline));
      timeline.positioned();
      com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§6§l✋ PERFECT GREAT DAP! ✋"), true);
      com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§6§l✋ PERFECT GREAT DAP! ✋"), true);
      DapHearts.perfect(p1);
      DapHearts.perfect(p2);
      DuoPoseHandler.onDapEnded(p1, p2);
   }

   private static void perfectDapImpact(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      ServerPlayNetworking.send(p1, new PerfectDapImpactFramePayload(1));
      ServerPlayNetworking.send(p2, new PerfectDapImpactFramePayload(1));
      world.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 5, 0.2, 0.2, 0.2, 0.0);
      world.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 40, 0.4, 0.4, 0.4, 0.12);
      world.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y, pos.z, 50, 0.5, 0.5, 0.5, 0.15);
      world.playSound(null, pos.x, pos.y, pos.z, ModSounds.DAP_HIT, SoundSource.PLAYERS, 1.5F, 1.0F);
      world.playSound(null, pos.x, pos.y, pos.z, ModSounds.IMPACT, SoundSource.PLAYERS, 1.0F, 1.0F);
      world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.0F);
      createExplosion(world, pos, p1, p2, 3.5, 6.0F);
      if (CoopMovesConfig.get().perfectDapShockwaveEnabled) createShockwave(world, pos, p1, p2,
          CoopMovesConfig.get().perfectDapShockwaveRadius, CoopMovesConfig.get().perfectDapShockwaveStrength);
      handleUnderwaterPerfectDap(world, pos, p1, p2);
   }

   private static void executeTier3Normal(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      long now = System.currentTimeMillis();
      DapSession session = DapSessionManager.createSession(p1, p2, 1.4, DapSession.DapType.NORMAL_DAP);
      if (session == null) {
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.DAP_WEAK, SoundSource.PLAYERS, 1.0F, 1.0F);
         spawnPrecisionDapParticles(world, pos, 3);
         world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
         createExplosion(world, pos, p1, p2, 3.5, 6.0F);
         applyKnockback(p1, p2, pos, 1.0);
         com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§6§l✋ GREAT DAP! ✋"), true);
         com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§6§l✋ GREAT DAP! ✋"), true);
         DapHearts.great(p1);
         DapHearts.great(p2);
      } else {
         session.onComplete(() -> {
            PactHandler.onHandshakeCounted(p1, p2);
            DapFlair.open(world, pos, p1, p2, 0L, 3, false);
            world.playSound(null, pos.x, pos.y, pos.z, ModSounds.DAP_WEAK, SoundSource.PLAYERS, 1.0F, 1.0F);
            spawnPrecisionDapParticles(world, pos, 3);
            world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
            createExplosion(world, pos, p1, p2, 3.5, 6.0F);
            applyKnockback(p1, p2, pos, 1.0);
            Object[] gflav = DapFlair.flavour(new Random(), false);
            String glabel = (String)gflav[0];
            com.cooptest.neoforge.PlayerActions.message(p1, Component.literal(glabel), true);
            com.cooptest.neoforge.PlayerActions.message(p2, Component.literal(glabel), true);
            DapHearts.great(p1);
            DapHearts.great(p2);
            if ((Boolean)gflav[1]) {
               DapFlair.playRareEffect(world, pos, glabel);
            }

            if (CoopMovesConfig.get().enableDapCombo) {
               DapComboChain.startCombo(p1, p2, pos);
            }

            DuoPoseHandler.onDapEnded(p1, p2);
         });
      }
   }

   private static void executeTier3Mid(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      DapSession session = DapSessionManager.createSession(p1, p2, 1.45, DapSession.DapType.NORMAL_DAP);
      var timeline = DapImpactTimeline.startClean(p1, p2, session);
      Runnable effects = () -> {
         if (!timeline.isCurrent()) return;
         PactHandler.onHandshakeCounted(p1, p2);
         DapFlair.open(world, pos, p1, p2, 210L, 3, true);
         timeline.flairOpened();
         PoseNetworking.broadcastAnimState(p1, 128);
         PoseNetworking.broadcastAnimState(p2, 128);
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.CLEAN_DAP, SoundSource.PLAYERS, 1.0F, 1.0F);
         spawnPrecisionDapParticles(world, pos, 5);
         world.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 22, 0.35, 0.35, 0.35, 0.14);
         world.sendParticles(ParticleTypes.ENCHANTED_HIT, pos.x, pos.y, pos.z, 16, 0.3, 0.3, 0.3, 0.1);
         world.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 10, 0.25, 0.25, 0.25, 0.05);
         timeline.after(MID_DAP_IMPACT_AT_MS, () -> {
            world.playSound(null, pos.x, pos.y, pos.z, ModSounds.CLEAN_DAP_2, SoundSource.PLAYERS, 1.0F, 1.0F);
            var shake = new DapFlair.FlairShakePayload(MID_DAP_SHAKE_AMOUNT, (int)(MID_DAP_SHAKE_END_MS - MID_DAP_IMPACT_AT_MS));
            ServerPlayNetworking.send(p1, shake);
            ServerPlayNetworking.send(p2, shake);
         });

         createExplosion(world, pos, p1, p2, 3.5, 6.0F);
         applyKnockback(p1, p2, pos, 1.1);
         Object[] flav = DapFlair.flavour(new Random(), true);
         String label = (String)flav[0];
         boolean rare = (Boolean)flav[1];
         com.cooptest.neoforge.PlayerActions.message(p1, Component.literal(label), true);
         com.cooptest.neoforge.PlayerActions.message(p2, Component.literal(label), true);
         if (rare) {
            DapFlair.playRareEffect(world, pos, label);
         }

         freezeForSequence(p1, timeline, MID_DAP_FREEZE_MS);
         freezeForSequence(p2, timeline, MID_DAP_FREEZE_MS);
         timeline.after(MID_DAP_FREEZE_MS, timeline::releaseFreeze);
         timeline.positioned();

         DuoPoseHandler.onDapEnded(p1, p2);
      };
      if (session == null) {
         effects.run();
      } else {
         session.onComplete(effects);
      }
   }

   static void freezeForSequence(ServerPlayer player, DapImpactTimeline.Sequence owner, long durationMs) {
      freezeForSequenceUntil(player, owner, System.currentTimeMillis() + durationMs);
   }

   static void freezeForHoldSequence(ServerPlayer player, DapImpactTimeline.Sequence owner) {
      freezeForSequenceUntil(player, owner, Long.MAX_VALUE);
   }

   private static void freezeForSequenceUntil(ServerPlayer player, DapImpactTimeline.Sequence owner, long until) {
      perfectDapFreezeEnd.put(player.getUUID(), new DapFreeze(until, owner));
      blockingAnimEndTime.put(player.getUUID(), until);
      ServerPlayNetworking.send(player, new PerfectDapFreezePayload(true));
   }

   static boolean ownsDapFreeze(ServerPlayer player, DapImpactTimeline.Sequence owner) {
      DapFreeze freeze = perfectDapFreezeEnd.get(player.getUUID());
      return freeze != null && freeze.owner() == owner;
   }

   static boolean hasOtherDapFreeze(ServerPlayer player, DapImpactTimeline.Sequence owner) {
      DapFreeze freeze = perfectDapFreezeEnd.get(player.getUUID());
      return freeze != null && freeze.owner() != owner;
   }

   static void releaseDapFreeze(ServerPlayer player, DapImpactTimeline.Sequence owner, boolean notify) {
      UUID id = player.getUUID();
      DapFreeze freeze = perfectDapFreezeEnd.get(id);
      if (freeze == null || freeze.owner() != owner) return;
      perfectDapFreezeEnd.remove(id, freeze);
      blockingAnimEndTime.remove(id, freeze.until());
      if (notify && freeze.movementFrozen() && player.level().getServer().getPlayerList().getPlayer(id) == player)
         ServerPlayNetworking.send(player, new PerfectDapFreezePayload(false));
   }

   static void releaseDapMovement(ServerPlayer player, DapImpactTimeline.Sequence owner) {
      UUID id = player.getUUID();
      DapFreeze freeze = perfectDapFreezeEnd.get(id);
      if (freeze == null || freeze.owner() != owner || !freeze.movementFrozen()) return;
      perfectDapFreezeEnd.put(id, new DapFreeze(freeze.until(), owner, false));
      if (player.level().getServer().getPlayerList().getPlayer(id) == player)
         ServerPlayNetworking.send(player, new PerfectDapFreezePayload(false));
   }

   private record DapFreeze(long until, DapImpactTimeline.Sequence owner, boolean movementFrozen) {
      DapFreeze(long until, DapImpactTimeline.Sequence owner) { this(until, owner, true); }
   }

   private static void startStage2Extender(ServerPlayer p1, ServerPlayer p2) {
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      ServerLevel world = p1.level();
      long now = System.currentTimeMillis();
      ServerPlayNetworking.send(p1, new QTEClearPayload(id1));
      ServerPlayNetworking.send(p2, new QTEClearPayload(id2));
      ServerPlayNetworking.send(p1, new ChargedDapHandler.PerfectDapFreezePayload(true));
      ServerPlayNetworking.send(p2, new ChargedDapHandler.PerfectDapFreezePayload(true));
      perfectDapFreezeEnd.put(id1, new DapFreeze(now + 4500L, null));
      perfectDapFreezeEnd.put(id2, new DapFreeze(now + 4500L, null));
      PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.PERFECT_DAP_EXTEND1_P1.ordinal());
      PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.PERFECT_DAP_EXTEND1_P2.ordinal());
      com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§d§l★ EXTENDER DAP! ★"), true);
      com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§d§l★ EXTENDER DAP! ★"), true);
      new Thread(() -> {
         try {
            Thread.sleep(4500L);
            world.getServer().execute(() -> {
               ServerPlayNetworking.send(p1, new ChargedDapHandler.PerfectDapFreezePayload(false));
               ServerPlayNetworking.send(p2, new ChargedDapHandler.PerfectDapFreezePayload(false));
               perfectDapFreezeEnd.remove(id1);
               perfectDapFreezeEnd.remove(id2);
               PoseNetworking.broadcastAnimState(p1, 0);
               PoseNetworking.broadcastAnimState(p2, 0);
               HighFiveHandler.cleanup(id1);
               HighFiveHandler.cleanup(id2);
               long cooldownTime = System.currentTimeMillis() + 1000L;
               comboCooldown.put(id1, cooldownTime);
               comboCooldown.put(id2, cooldownTime);
            });
         } catch (InterruptedException var6) {
         }
      }).start();
   }

   public static boolean isInQTE(UUID playerId) {
      return QTEManager.isInQTE(playerId) || CoopMovesConfig.get().enableDapCombo && DapComboChain.isInCombo(playerId);
   }

   private static void executeTier4Legendary(
      ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, boolean perfectHit, boolean bothCharging, double speed1, double speed2
   ) {
      MinecraftServer server = world.getServer();
      UUID p1Id = p1.getUUID();
      UUID p2Id = p2.getUUID();
      boolean bothHeavenReady = heavenReady.contains(p1Id) && heavenReady.contains(p2Id);
      if (bothHeavenReady && perfectHit) {
         startHeavenDap(p1, p2, pos, world);
         new Thread(() -> {
            try {
               Thread.sleep(500L);
               world.getServer().execute(() -> {
                  p1.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 255, false, false));
                  p2.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 255, false, false));
                  spawnExpandingLegendarySonicBoom(world, pos);
                  activeHeavenParticles.add(new ChargedDapHandler.HeavenParticleSpawner(world, pos, 30000L));
                  world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 20, 5.0, 5.0, 5.0, 0.0);
                  world.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y, pos.z, 300, 10.0, 10.0, 10.0, 0.5);
                  world.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 200, 8.0, 8.0, 8.0, 0.4);
                  world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), pos.x, pos.y, pos.z, 10, 0.0, 0.0, 0.0, 0.0);
                  spawnStarBurst(world, pos, 100, 5.0);
                  createMassiveShockwave(world, pos, p1, p2, 50.0, 10.0);
                  activeSaturnRings.add(new ChargedDapHandler.SaturnRing(pos, System.currentTimeMillis()));
               });
            } catch (InterruptedException e) {
               e.printStackTrace();
            }
         }).start();
      } else if (bothCharging) {
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.EPIC_DAP, SoundSource.PLAYERS, 2.0F, 0.5F);
         world.playSound(null, pos.x, pos.y, pos.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.7F);
         world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 2.0F, 0.8F);
         spawnStarBurst(world, pos, 40, 1.5);
         world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 3, 1.0, 1.0, 1.0, 0.0);
         world.sendParticles(ParticleTypes.SOUL, pos.x, pos.y, pos.z, 50, 0.5, 0.5, 0.5, 0.2);
         world.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 100, 1.0, 1.0, 1.0, 0.1);
         world.explode(null, pos.x, pos.y, pos.z, 6.0F, !CoopMovesConfig.get().noGriefMode,
            CoopMovesConfig.get().noGriefMode ? ExplosionInteraction.NONE : ExplosionInteraction.MOB);
         removeTotem(p1);
         removeTotem(p2);
         p1.setHealth(0.0F);
         p2.setHealth(0.0F);
         p1.die(world.damageSources().magic());
         p2.die(world.damageSources().magic());
         com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§4§l☠ THE POWER WAS TOO GREAT! ☠"), true);
         com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§4§l☠ THE POWER WAS TOO GREAT! ☠"), true);

         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(
               Component.literal(
                  "§4§l☠ "
                     + p1.getName().getString()
                     + " §7and §4"
                     + p2.getName().getString()
                     + " §7failed to achieve Perfect Friendship... §c§lTHEY PERISHED!"
               ),
               false
            );
         }
      } else {
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.EPIC_DAP, SoundSource.PLAYERS, 2.0F, 0.9F);
         world.playSound(null, pos.x, pos.y, pos.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 1.0F);
         world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 2.0F, 0.9F);
         spawnStarBurst(world, pos, 30, 1.0);
         world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
         world.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y, pos.z, 40, 0.5, 0.5, 0.5, 0.25);
         world.explode(null, pos.x, pos.y, pos.z, 5.0F, !CoopMovesConfig.get().noGriefMode,
            CoopMovesConfig.get().noGriefMode ? ExplosionInteraction.NONE : ExplosionInteraction.MOB);
         applyKnockback(p1, p2, pos, 2.0);
         com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§d§l⚡ LEGENDARY DAP! ⚡"), true);
         com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§d§l⚡ LEGENDARY DAP! ⚡"), true);
      }
   }

   private static void removeTotem(ServerPlayer player) {
      if (player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
         player.getMainHandItem().setCount(0);
      }

      if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
         player.getOffhandItem().setCount(0);
      }
   }

   public static void checkTickSpeedRestore(MinecraftServer server) {
      long now = System.currentTimeMillis();
      if (tickSpeedRestoreTime > 0L && now >= tickSpeedRestoreTime) {
         server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "tick rate 20");
         tickSpeedRestoreTime = 0L;

         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§7Time returns to normal..."), false);
         }
      }

      Iterator<Entry<UUID, Long>> it = perfectFriendshipLevitation.entrySet().iterator();
      Set<UUID> processed = new HashSet<>();

      while (it.hasNext()) {
         Entry<UUID, Long> entry = it.next();
         UUID playerId = entry.getKey();
         long endTime = entry.getValue();
         if (now >= endTime && !processed.contains(playerId)) {
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            UUID partnerId = perfectFriendshipPartner.get(playerId);
            ServerPlayer partner = partnerId != null ? server.getPlayerList().getPlayer(partnerId) : null;
            if (player != null) {
               player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0, false, true));
               processed.add(playerId);
            }

            if (player != null && partner != null && !processed.contains(partnerId)) {
               partner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0, false, true));
               processed.add(partnerId);

               for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                  p.sendSystemMessage(
                     Component.literal(
                        "§d§l✨ "
                           + player.getName().getString()
                           + " §7and §d§l"
                           + partner.getName().getString()
                           + " §7have achieved §b§lPERFECT FRIENDSHIP§7! §d§l✨"
                     ),
                     false
                  );
               }
            }

            it.remove();
         }
      }

      for (UUID id : processed) {
         perfectFriendshipPartner.remove(id);
         perfectFriendshipLevitation.remove(id);
      }
   }

   private static void grantHeavenFlight(ServerPlayer p) {
      if (!p.getAbilities().mayfly) {
         p.getAbilities().mayfly = true;
         heavenFlightGranted.add(p.getUUID());
      }

      p.getAbilities().flying = true;
      p.onUpdateAbilities();
   }

   private static void revokeHeavenFlight(ServerPlayer p) {
      if (p != null && heavenFlightGranted.remove(p.getUUID())) {
         if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
         }
      }
   }

   public static void startHeavenDap(ServerPlayer p1, ServerPlayer p2, Vec3 midpoint, ServerLevel world) {
      long now = System.currentTimeMillis();
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      ServerPlayNetworking.send(p1, new HeavenDapPayloads.HeavenImpactPayload());
      ServerPlayNetworking.send(p2, new HeavenDapPayloads.HeavenImpactPayload());
      ServerPlayNetworking.send(p1, new ChargedDapHandler.PerfectDapImpactFramePayload(1));
      ServerPlayNetworking.send(p2, new ChargedDapHandler.PerfectDapImpactFramePayload(1));
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, ModSounds.EPIC_DAP, SoundSource.PLAYERS, 3.0F, 1.2F);
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 2.0F, 1.0F);
      p1.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 255, false, false));
      p2.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 255, false, false));
      Vec3 craterReturn = HeavenCrater.start(world, midpoint, p1, p2, !CoopMovesConfig.get().noGriefMode);
      spawnSonicBoomCircles(world, midpoint);
      world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), midpoint.x, midpoint.y, midpoint.z, 5, 0.0, 0.0, 0.0, 0.0);
      world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, midpoint.x, midpoint.y, midpoint.z, 3, 0.5, 0.5, 0.5, 0.0);
      world.sendParticles(ParticleTypes.END_ROD, midpoint.x, midpoint.y, midpoint.z, 50, 1.0, 1.0, 1.0, 0.3);
      world.sendParticles(ParticleTypes.ELECTRIC_SPARK, midpoint.x, midpoint.y, midpoint.z, 40, 0.8, 0.8, 0.8, 0.2);
      heavenPlayers.put(id1, new ChargedDapHandler.HeavenDapData(craterReturn, world, now, id2));
      heavenPlayers.put(id2, new ChargedDapHandler.HeavenDapData(craterReturn, world, now, id1));
      new Thread(() -> {
         try {
            Thread.sleep(700L);
            p1.level().getServer().execute(() -> {
               if (!p1.isRemoved() && !p2.isRemoved()) {
                  double heavenY = 500.0;
                  Vec3 heavenMid = new Vec3(midpoint.x, heavenY, midpoint.z);
                  Vec3 dir = p2.position().subtract(p1.position()).normalize();
                  Vec3 pos1 = heavenMid.add(dir.scale(-2.5));
                  Vec3 pos2 = heavenMid.add(dir.scale(2.5));
                  double dx = pos2.x - pos1.x;
                  double dz = pos2.z - pos1.z;
                  float yaw1 = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                  float yaw2 = yaw1 + 180.0F;
                  com.cooptest.neoforge.PlayerActions.teleport(p1, world, pos1.x, pos1.y, pos1.z, yaw1, 0.0F);
                  com.cooptest.neoforge.PlayerActions.teleport(p2, world, pos2.x, pos2.y, pos2.z, yaw2, 0.0F);
                  p1.stopFallFlying();
                  p2.stopFallFlying();
                  p1.setDeltaMovement(Vec3.ZERO);
                  p2.setDeltaMovement(Vec3.ZERO);
                  com.cooptest.platform.EntityActions.motionSync(p1, true);
                  com.cooptest.platform.EntityActions.motionSync(p2, true);
                  grantHeavenFlight(p1);
                  grantHeavenFlight(p2);
                  PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.HEAVEN_DAP.ordinal());
                  PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.HEAVEN_DAP.ordinal());
                  p1.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
                  p2.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
                  p1.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 40, 0, false, false));
                  p2.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 40, 0, false, false));
                  ServerPlayNetworking.send(p1, new HeavenDapPayloads.HeavenDapStartPayload());
                  ServerPlayNetworking.send(p2, new HeavenDapPayloads.HeavenDapStartPayload());
               }
            });
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }).start();
   }

   private static void spawnSonicBoomCircles(ServerLevel world, Vec3 pos) {
      new Thread(() -> {
         try {
            for (int circle = 0; circle < 3; circle++) {
               double baseRadius = 2.0 + circle * 2.0;
               world.getServer().execute(() -> {
                  for (int i = 0; i < 60; i++) {
                     double angle = Math.toRadians(i * 6);
                     double x = pos.x + Math.cos(angle) * baseRadius;
                     double z = pos.z + Math.sin(angle) * baseRadius;
                     world.sendParticles(ParticleTypes.WHITE_ASH, x, pos.y + 0.5, z, 3, 0.1, 0.3, 0.1, 0.05);
                     world.sendParticles(ParticleTypes.CLOUD, x, pos.y + 0.5, z, 2, 0.05, 0.2, 0.05, 0.02);
                  }
               });
               Thread.sleep(100L);
            }
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }).start();
   }

   private static void spawnPerfectDapSonicBoom(ServerLevel world, Vec3 center) {
      spawnExpandingRing(world, center, 0.5, 3.0, 200);
   }

   private static void spawnFireDapSonicBoom(ServerLevel world, Vec3 pos) {
      new Thread(() -> {
         try {
            spawnExpandingFireRing(world, pos, 2.0, 10.0, 250);
            Thread.sleep(100L);
            spawnExpandingFireRing(world, pos, 5.0, 15.0, 350);
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }).start();
   }

   private static void spawnExpandingFireRing(ServerLevel world, Vec3 center, double startRadius, double endRadius, int durationMs) {
      int steps = 15;
      double radiusStep = (endRadius - startRadius) / steps;
      long stepDuration = durationMs / steps;
      new Thread(() -> {
         try {
            for (int step = 0; step < steps; step++) {
               double radius = startRadius + radiusStep * step;
               double currentRadius = radius;
               world.getServer().execute(() -> {
                  int particleCount = (int)(currentRadius * 15.0);

                  for (int i = 0; i < particleCount; i++) {
                     double angle = Math.toRadians(360.0 / particleCount * i);
                     double x = center.x + Math.cos(angle) * currentRadius;
                     double z = center.z + Math.sin(angle) * currentRadius;
                     double y = center.y + 0.5;
                     double vx = Math.cos(angle) * 0.35;
                     double vz = Math.sin(angle) * 0.35;
                     world.sendParticles(ParticleTypes.FLAME, x, y, z, 0, vx, 0.0, vz, 0.5);
                     world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0, vx * 0.8, 0.0, vz * 0.8, 0.4);
                     if (i % 3 == 0) {
                        world.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
                     }
                  }
               });
               Thread.sleep(stepDuration);
            }
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }).start();
   }

   private static void spawnExpandingLegendarySonicBoom(ServerLevel world, Vec3 center) {
      new Thread(() -> {
         try {
            spawnExpandingRing(world, center, 1.0, 6.0, 300);
            Thread.sleep(200L);
            spawnExpandingRing(world, center, 6.0, 15.0, 400);
            Thread.sleep(200L);
            spawnExpandingRing(world, center, 15.0, 30.0, 500);
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }).start();
   }

   private static void spawnExpandingRing(ServerLevel world, Vec3 center, double startRadius, double endRadius, int durationMs) {
      int steps = 20;
      double radiusStep = (endRadius - startRadius) / steps;
      long stepDuration = durationMs / steps;
      new Thread(() -> {
         try {
            for (int step = 0; step < steps; step++) {
               double radius = startRadius + radiusStep * step;
               double currentRadius = radius;
               world.getServer().execute(() -> {
                  int particleCount = (int)(currentRadius * 20.0);

                  for (int i = 0; i < particleCount; i++) {
                     double angle = Math.toRadians(360.0 / particleCount * i);
                     double x = center.x + Math.cos(angle) * currentRadius;
                     double z = center.z + Math.sin(angle) * currentRadius;
                     double y = center.y + 0.5;
                     double vx = Math.cos(angle) * 0.4;
                     double vz = Math.sin(angle) * 0.4;
                     world.sendParticles(ParticleTypes.CLOUD, x, y, z, 0, vx, 0.0, vz, 0.6);
                     world.sendParticles(ParticleTypes.WHITE_ASH, x, y, z, 0, vx, 0.0, vz, 0.5);
                     if (i % (particleCount / 24) == 0) {
                        world.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
                     }
                  }
               });
               Thread.sleep(stepDuration);
            }
         } catch (InterruptedException e) {
            e.printStackTrace();
         }
      }).start();
   }

   private static void createMassiveShockwave(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, double radius, double strength) {
      AABB shockwaveBox = new AABB(pos.x - radius, pos.y - radius, pos.z - radius, pos.x + radius, pos.y + radius, pos.z + radius);

      for (Entity entity : world.getEntities(null, shockwaveBox)) {
         if (entity != p1 && entity != p2) {
            double dist = entity.position().distanceTo(pos);
            if (!(dist > radius) && !(dist < 0.5)) {
               double knockbackStrength = (1.0 - dist / radius) * strength;
               Vec3 knockDir = entity.position().subtract(pos).normalize();
               entity.push(knockDir.x * knockbackStrength * 2.0, knockbackStrength * 1.5, knockDir.z * knockbackStrength * 2.0);
               com.cooptest.platform.EntityActions.motionSync(entity, true);
            }
         }
      }

      world.playSound(null, pos.x, pos.y, pos.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0F, 0.5F);
      world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 3.0F, 0.6F);
   }

   private static void executeTier5FireDap(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, boolean perfectHit) {
      UUID p1Id = p1.getUUID();
      UUID p2Id = p2.getUUID();
      boolean bothHeavenReady = heavenReady.contains(p1Id) && heavenReady.contains(p2Id);
      double speed1 = getMaxRecentSpeed(p1Id);
      double speed2 = getMaxRecentSpeed(p2Id);
      boolean bothMovingFast = speed1 >= heavenMinSpeed() && speed2 >= heavenMinSpeed();
      if (bothHeavenReady && bothMovingFast) {
         startHeavenDap(p1, p2, pos, world);
      } else {
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.EPIC_DAP, SoundSource.PLAYERS, 2.0F, 1.0F);
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.FIRE_IMPACT, SoundSource.PLAYERS, 2.0F, 1.0F);
         world.playSound(null, pos.x, pos.y, pos.z, ModSounds.EXPLOSION_IMPACT, SoundSource.PLAYERS, 1.5F, 1.0F);
         world.playSound(null, pos.x, pos.y, pos.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5F, 1.3F);
         world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2.0F, 0.8F);
         spawnFireDapSonicBoom(world, pos);
         Random rand = new Random();
         int sphereParticles = 24;

         for (int i = 0; i < sphereParticles; i++) {
            double theta = rand.nextDouble() * 2.0 * Math.PI;
            double phi = Math.acos(2.0 * rand.nextDouble() - 1.0);
            double radius = 0.5 + rand.nextDouble() * 0.5;
            double dx = Math.sin(phi) * Math.cos(theta) * radius;
            double dy = Math.cos(phi) * radius;
            double dz = Math.sin(phi) * Math.sin(theta) * radius;
            double speed = 0.15 + rand.nextDouble() * 0.15;
            world.sendParticles(ParticleTypes.FLAME, pos.x + dx, pos.y + dy + 1.0, pos.z + dz, 1, dx * speed, dy * speed, dz * speed, 0.1);
         }

         world.sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 1.0, pos.z, 30, 0.3, 0.3, 0.3, 0.2);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y + 1.0, pos.z, 15, 0.2, 0.2, 0.2, 0.15);
         world.sendParticles(ParticleTypes.LAVA, pos.x, pos.y + 1.0, pos.z, 8, 0.3, 0.3, 0.3, 0.0);
         world.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), pos.x, pos.y + 1.0, pos.z, 3, 0.0, 0.0, 0.0, 0.0);
         world.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.0, pos.z, 20, 0.5, 0.5, 0.5, 0.15);
         world.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 1.0, pos.z, 25, 0.5, 0.5, 0.5, 0.3);

         for (int i = 0; i < 16; i++) {
            double angle = Math.toRadians(i * 22.5);

            for (double r = 1.0; r <= 2.5; r += 0.5) {
               double ringX = Math.cos(angle) * r;
               double ringZ = Math.sin(angle) * r;
               world.sendParticles(ParticleTypes.FLAME, pos.x + ringX, pos.y, pos.z + ringZ, 1, 0.05, 0.1, 0.05, 0.02);
            }
         }

         createFireShockwave(world, pos, p1, p2);
         if (perfectHit) {
            world.sendParticles(net.minecraft.core.particles.PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0f), pos.x, pos.y, pos.z, 40, 0.8, 0.8, 0.8, 0.15);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 50, 0.6, 0.6, 0.6, 0.3);
            com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§c§l\ud83d\udd25 PERFECT FIRE DAP! \ud83d\udd25"), true);
            com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§c§l\ud83d\udd25 PERFECT FIRE DAP! \ud83d\udd25"), true);
         } else {
            com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§c§l\ud83d\udd25 FIRE DAP! \ud83d\udd25"), true);
            com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§c§l\ud83d\udd25 FIRE DAP! \ud83d\udd25"), true);
         }

         startFireDap(p1, p2, pos);

         for (ServerPlayer nearby : PlayerLookup.around(world, pos, 50.0)) {
            if (nearby != p1 && nearby != p2) {
               String prefix = perfectHit ? "§c§lPERFECT " : "§c§l";
               nearby.sendSystemMessage(
                  Component.literal(
                     prefix + "\ud83d\udd25 " + p1.getName().getString() + " §7and §c" + p2.getName().getString() + " §7unleashed a §c§lFIRE DAP§7!"
                  ),
                  false
               );
            }
         }
      }
   }

   private static void spawnPrecisionDapParticles(ServerLevel world, Vec3 pos, int tier) {
      ArmorStand stand = new ArmorStand(com.cooptest.platform.MinecraftTypes.ARMOR_STAND, world);
      stand.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
      stand.setInvisible(true);
      stand.setNoGravity(true);
      com.cooptest.platform.EntityActions.invulnerable(stand, true);
      stand.setCustomNameVisible(false);
      world.addFreshEntity(stand);
      Vec3 exactPos = stand.position().add(0.0, 1.0, 0.0);
      int particleCount = 15 + tier * 5;
      world.sendParticles(ParticleTypes.CRIT, exactPos.x, exactPos.y, exactPos.z, particleCount, 0.3, 0.3, 0.3, 0.15);
      if (tier >= 3) {
         world.sendParticles(ParticleTypes.ENCHANTED_HIT, exactPos.x, exactPos.y, exactPos.z, particleCount / 2, 0.4, 0.4, 0.4, 0.2);
      }

      new Thread(() -> {
         try {
            Thread.sleep(50L);
            world.getServer().execute(() -> stand.discard());
         } catch (InterruptedException e) {
            world.getServer().execute(() -> stand.discard());
         }
      }).start();
   }

   private static float calculateYawToFace(ServerPlayer from, ServerPlayer to) {
      Vec3 fromPos = from.position();
      Vec3 toPos = to.position();
      double dx = toPos.x - fromPos.x;
      double dz = toPos.z - fromPos.z;
      double angle = Math.toDegrees(Math.atan2(-dx, dz));
      return (float)angle;
   }

   private static void smoothRotateToFacePartner(ServerPlayer player, ServerPlayer partner, DapImpactTimeline.Sequence timeline) {
      float targetYaw = calculateYawToFace(player, partner);
      float currentYaw = player.getYRot();
      targetYaw = (targetYaw % 360.0F + 540.0F) % 360.0F - 180.0F;
      currentYaw = (currentYaw % 360.0F + 540.0F) % 360.0F - 180.0F;
      float diff = targetYaw - currentYaw;
      if (diff > 180.0F) {
         diff -= 360.0F;
      }

      if (diff < -180.0F) {
         diff += 360.0F;
      }

      float finalCurrentYaw = currentYaw;
      float finalDiff = diff;
      for (int i = 1; i <= 10; i++) {
         int step = i;
         timeline.after(i * 50L, () -> {
            player.setYRot(finalCurrentYaw + finalDiff * (step / 10.0F));
            player.connection.send(ClientboundTeleportEntityPacket.teleport(player.getId(), net.minecraft.world.entity.PositionMoveRotation.of(player), Set.of(), player.onGround()));
         });
      }
   }

   private static void spawnStarBurst(ServerLevel world, Vec3 pos, int rays, double spread) {
      for (int i = 0; i < rays; i++) {
         double angle = (Math.PI * 2) * i / rays;
         double dx = Math.cos(angle) * spread;
         double dz = Math.sin(angle) * spread;
         world.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 2, dx, 0.2, dz, 0.15);
      }
   }

   private static void applyKnockback(ServerPlayer p1, ServerPlayer p2, Vec3 center, double strength) {
      p1.setDeltaMovement(0.0, 0.0, 0.0);
      p2.setDeltaMovement(0.0, 0.0, 0.0);
      com.cooptest.platform.EntityActions.motionSync(p1, true);
      com.cooptest.platform.EntityActions.motionSync(p2, true);
   }

   public static void applyImpactFreeze(ServerPlayer p1, ServerPlayer p2, int ticks) {
      if (ticks > 0) {
         p1.setDeltaMovement(0.0, 0.0, 0.0);
         p2.setDeltaMovement(0.0, 0.0, 0.0);
         com.cooptest.platform.EntityActions.motionSync(p1, true);
         com.cooptest.platform.EntityActions.motionSync(p2, true);
         impactFreezeTicks.put(p1.getUUID(), ticks);
         impactFreezeTicks.put(p2.getUUID(), ticks);
      }
   }

   private static void createExplosion(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, double radiusIgnored, float maxDamageIgnored) {
      CoopMovesConfig cfg = CoopMovesConfig.get();
      if (cfg.dapBlastEnabled) {
         double radius = Math.max(0.1, cfg.dapBlastRadius);
         float maxDamage = cfg.dapBlastDamage;
         AABB damageBox = new AABB(pos.x - radius, pos.y - radius, pos.z - radius, pos.x + radius, pos.y + radius, pos.z + radius);

         for (Entity entity : world.getEntities(null, damageBox)) {
            if (entity != p1 && entity != p2) {
               double dist = entity.position().distanceTo(pos);
               if (!(dist > radius)) {
                  double knockbackStrength = (1.0 - dist / radius) * cfg.dapBlastKnockback;
                  Vec3 knockDir = entity.position().subtract(pos).normalize();
                  entity.push(knockDir.x * knockbackStrength, knockbackStrength * 0.5, knockDir.z * knockbackStrength);
                  com.cooptest.platform.EntityActions.motionSync(entity, true);
                  if (entity instanceof ServerPlayer target && maxDamage > 0.0F) {
                     float damage = (float)((1.0 - dist / radius) * maxDamage);
                     target.hurt(world.damageSources().explosion(null, null), damage);
                  }
               }
            }
         }
      }
   }

   private static void createShockwave(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2, double radius, double strength) {
      AABB shockwaveBox = new AABB(pos.x - radius, pos.y - radius, pos.z - radius, pos.x + radius, pos.y + radius, pos.z + radius);

      for (int i = 0; i < 36; i++) {
         double angle = i / 36.0 * Math.PI * 2.0;

         for (double r = 1.0; r <= radius; r += 2.0) {
            double px = pos.x + Math.cos(angle) * r;
            double pz = pos.z + Math.sin(angle) * r;
            world.sendParticles(ParticleTypes.CLOUD, px, pos.y, pz, 1, 0.0, 0.1, 0.0, 0.02);
            world.sendParticles(ParticleTypes.SWEEP_ATTACK, px, pos.y + 0.5, pz, 1, 0.0, 0.0, 0.0, 0.0);
         }
      }

      for (Entity entity : world.getEntities(null, shockwaveBox)) {
         if (entity != p1 && entity != p2) {
            double dist = entity.position().distanceTo(pos);
            if (!(dist > radius) && !(dist < 0.5)) {
               double knockbackStrength = (1.0 - dist / radius) * strength;
               Vec3 knockDir = entity.position().subtract(pos).normalize();
               entity.push(knockDir.x * knockbackStrength * 1.5, knockbackStrength * 0.6, knockDir.z * knockbackStrength * 1.5);
               com.cooptest.platform.EntityActions.motionSync(entity, true);
               if (entity instanceof ServerPlayer target) {
                  world.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 0.8F);
               }
            }
         }
      }

      world.playSound(null, pos.x, pos.y, pos.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.5F);
   }

   private static void handleUnderwaterPerfectDap(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      if (p1.isUnderWater() || p2.isUnderWater()) {
         p1.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 120, 0, false, false));
         p2.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 120, 0, false, false));
         world.sendParticles(ParticleTypes.SPLASH, pos.x, pos.y, pos.z, 80, 2.0, 2.0, 2.0, 0.4);
         world.sendParticles(ParticleTypes.BUBBLE_POP, pos.x, pos.y, pos.z, 40, 1.5, 1.5, 1.5, 0.3);
         UUID trackId = UUID.randomUUID();
         underwaterRemovalStart.put(trackId, System.currentTimeMillis());
         underwaterRemovalPos.put(trackId, pos);
         underwaterRemovalWorld.put(trackId, world);
      }
   }

   private static void createLegendaryExplosion(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      double radius = 6.0;
      AABB damageBox = new AABB(pos.x - radius, pos.y - radius, pos.z - radius, pos.x + radius, pos.y + radius, pos.z + radius);

      for (Entity entity : world.getEntities(null, damageBox)) {
         if (entity != p1 && entity != p2) {
            double dist = entity.position().distanceTo(pos);
            if (!(dist > radius)) {
               double knockbackStrength = (1.0 - dist / radius) * 3.0;
               Vec3 knockDir = entity.position().subtract(pos).normalize();
               entity.push(knockDir.x * knockbackStrength, knockbackStrength * 0.7, knockDir.z * knockbackStrength);
               com.cooptest.platform.EntityActions.motionSync(entity, true);
               float damage;
               if (entity instanceof ServerPlayer) {
                  damage = (float)((1.0 - dist / radius) * 8.0);
               } else {
                  damage = (float)((1.0 - dist / radius) * 20.0);
               }

               entity.hurt(world.damageSources().explosion(null, null), damage);
            }
         }
      }
   }

   private static void createFireShockwave(ServerLevel world, Vec3 pos, ServerPlayer p1, ServerPlayer p2) {
      CoopMovesConfig cfg = CoopMovesConfig.get();
      double radius = Math.max(0.1, cfg.fireDapKnockbackRadius);
      AABB damageBox = new AABB(pos.x - radius, pos.y - radius, pos.z - radius, pos.x + radius, pos.y + radius, pos.z + radius);
      p1.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 1, false, false, true));
      p2.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 1, false, false, true));

      for (Entity entity : world.getEntities(null, damageBox)) {
         if (entity != p1 && entity != p2) {
            double dist = entity.position().distanceTo(pos);
            if (!(dist > radius)) {
               if (cfg.fireDapKnockbackEnabled) {
                  double knockbackStrength = (1.0 - dist / radius) * cfg.fireDapKnockback;
                  Vec3 knockDir = entity.position().subtract(pos).normalize();
                  entity.push(knockDir.x * knockbackStrength, knockbackStrength * 1.5, knockDir.z * knockbackStrength);
                  com.cooptest.platform.EntityActions.motionSync(entity, true);
               }

               if (cfg.fireDapBurnEntities && entity instanceof LivingEntity) {
                  entity.igniteForSeconds(cfg.fireDapBurnSeconds);
               }
            }
         }
      }

      boolean placeFire = cfg.fireDapPlaceFire && !cfg.noGriefMode;

      for (double ringRadius = 3.0; placeFire && ringRadius <= 15.0; ringRadius += 1.5) {
         int points = (int)(ringRadius * 8.0);

         for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2) * i / points;
            double fireX = pos.x + Math.cos(angle) * ringRadius;
            double fireZ = pos.z + Math.sin(angle) * ringRadius;
            BlockPos groundPos = world.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(fireX, pos.y, fireZ));
            BlockPos firePos = groundPos.above();
            if (world.getBlockState(firePos).isAir()) {
               world.setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());
               world.scheduleTick(firePos, Blocks.FIRE, 60);
            }
         }
      }

      Random rand = new Random();

      for (int i = 0; i < 200; i++) {
         double particleRadius = rand.nextDouble() * 20.0;
         double particleAngle = rand.nextDouble() * 2.0 * Math.PI;
         double px = pos.x + Math.cos(particleAngle) * particleRadius;
         double pz = pos.z + Math.sin(particleAngle) * particleRadius;
         double py = pos.y + rand.nextDouble() * 3.0;
         world.sendParticles(ParticleTypes.FLAME, px, py, pz, 1, 0.0, 0.5, 0.0, 0.05);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py, pz, 1, 0.0, 0.3, 0.0, 0.03);
      }
   }

   public static void broadcastChargeCancel(ServerPlayer player) {
      if (player != null) {
         NormalFacingDapHandler.clearConfirm(player.getUUID(), null);
         ChargedDapHandler.ChargeSyncPayload payload = new ChargedDapHandler.ChargeSyncPayload(player.getUUID(), 0.0F, 0.0F, false);

         for (ServerPlayer other : PlayerLookup.all(player.level().getServer())) {
            ServerPlayNetworking.send(other, payload);
         }
      }
   }

   public static void broadcastWhiffCooldown(ServerPlayer player, long cooldownEnd) {
      if (player != null) {
         ChargedDapHandler.WhiffCooldownPayload payload = new ChargedDapHandler.WhiffCooldownPayload(whiffCooldownMs());
         ServerPlayNetworking.send(player, payload);
         PoseNetworking.broadcastAnimState(player, 0);
      }
   }

   public static void broadcastImpactFrame(ServerPlayer p1, ServerPlayer p2, int durationMs, boolean grayscale) {
      ChargedDapHandler.ImpactFramePayload payload = new ChargedDapHandler.ImpactFramePayload(durationMs, grayscale);
      if (p1 != null) {
         ServerPlayNetworking.send(p1, payload);
      }

      if (p2 != null) {
         ServerPlayNetworking.send(p2, payload);
      }

      if (p1 != null) {
         for (ServerPlayer nearby : PlayerLookup.around(p1.level(), p1.position(), 20.0)) {
            if (nearby != p1 && nearby != p2) {
               ServerPlayNetworking.send(nearby, payload);
            }
         }
      }
   }

   private static boolean arePlayersFacingEachOther(ServerPlayer p1, ServerPlayer p2) {
      Vec3 p1Pos = p1.position();
      Vec3 p2Pos = p2.position();
      Vec3 p1ToP2 = new Vec3(p2Pos.x - p1Pos.x, 0.0, p2Pos.z - p1Pos.z).normalize();
      Vec3 p2ToP1 = p1ToP2.reverse();
      double yaw1Rad = Math.toRadians(p1.getYRot());
      Vec3 look1 = new Vec3(-Math.sin(yaw1Rad), 0.0, Math.cos(yaw1Rad));
      double yaw2Rad = Math.toRadians(p2.getYRot());
      Vec3 look2 = new Vec3(-Math.sin(yaw2Rad), 0.0, Math.cos(yaw2Rad));
      double dot1 = look1.dot(p1ToP2);
      double dot2 = look2.dot(p2ToP1);
      return dot1 > -0.3 && dot2 > -0.3;
   }

   private static double getMaxRecentSpeed(UUID playerId) {
      LinkedList<Double> history = speedHistory.get(playerId);
      if (history != null && !history.isEmpty()) {
         double maxSpeed = 0.0;

         for (Double speed : history) {
            if (speed > maxSpeed) {
               maxSpeed = speed;
            }
         }

         return maxSpeed;
      } else {
         return 0.0;
      }
   }

   private static Vec3 getEffectiveVelocity(ServerPlayer player) {
      if (player.isPassenger()) {
         Entity vehicle = player.getVehicle();
         if (vehicle != null) {
            return vehicle.getDeltaMovement();
         }
      }

      return player.isFallFlying() ? player.getDeltaMovement() : player.getDeltaMovement();
   }

   public static float getChargePercent(UUID playerId) {
      Long startTime = chargeStartTime.get(playerId);
      if (startTime == null) {
         return 0.0F;
      }

      long elapsed = releaseTime.getOrDefault(playerId, System.currentTimeMillis()) - startTime;
      return Math.clamp((float)elapsed / (float)Math.max(1L, chargeTimeMs()), 0.0F, 1.0F);
   }

   public static float getFireLevel(UUID playerId) {
      return fireLevel.getOrDefault(playerId, 0.0F);
   }

   public static boolean isCharging(UUID playerId) {
      return chargeStartTime.containsKey(playerId);
   }

   public static boolean isFullyCharged(UUID playerId) {
      return getChargePercent(playerId) >= 0.8F;
   }

   public static Long getChargeStartTime(UUID playerId) {
      return chargeStartTime.get(playerId);
   }

   public static void resetChargeStartTime(UUID playerId) {
      chargeStartTime.put(playerId, System.currentTimeMillis());
   }

   private static boolean isOnCooldown(UUID uuid) {
      Long cooldownEnd = cooldowns.get(uuid);
      if (cooldownEnd == null) {
         return false;
      } else {
         long now = System.currentTimeMillis();
         if (cooldownEnd - now > 10000L) {
            cooldowns.remove(uuid);
            return false;
         } else {
            return now < cooldownEnd;
         }
      }
   }

   public static void cleanup(UUID uuid) {
      DapImpactTimeline.cancel(uuid);
      cancelPendingFor(uuid, serverRef);
      if (perfectDapFreezeEnd.containsKey(uuid) && serverRef != null) {
         ServerPlayer fp = serverRef.getPlayerList().getPlayer(uuid);
         if (fp != null) {
            ServerPlayNetworking.send(fp, new ChargedDapHandler.PerfectDapFreezePayload(false));
         }
      }

      slapOnlyCharges.remove(uuid);
      chargeStartTime.remove(uuid);
      releaseTime.remove(uuid);
      waitingForPartner.remove(uuid);
      cooldowns.remove(uuid);
      speedHistory.remove(uuid);
      fireStartTime.remove(uuid);
      fireGraceTime.remove(uuid);
      fireLevel.remove(uuid);
      impactFreezeTicks.remove(uuid);
      blockingAnimEndTime.remove(uuid);
      perfectDapFreezeEnd.remove(uuid);
      comboCooldown.remove(uuid);

      endFireDapFor(uuid);
      fireDapStartTime.remove(uuid);
      fireDapPartner.remove(uuid);
      inFireDapHit.remove(uuid);
      fireCircleSpawned.remove(uuid);
      fireDapComboRequestTime.remove(uuid);
      fireDapComboFreezeEnd.remove(uuid);
      pendingFireArmImpacts.remove(uuid);
      pendingFireTornadoSpawns.remove(uuid);
      fireComboActive.remove(uuid);
      ArmorStand fStand = fireDapArmorStands.remove(uuid);
      if (fStand != null && !fStand.isRemoved()) {
         fStand.discard();
      }

      if (heavenPlayers.containsKey(uuid) && serverRef != null) {
         ServerPlayer hp = serverRef.getPlayerList().getPlayer(uuid);
         if (hp != null) {
            revokeHeavenFlight(hp);
            hp.removeEffect(MobEffects.SLOW_FALLING);
            ServerPlayNetworking.send(hp, new HeavenDapPayloads.HeavenDapEndPayload());
            ServerPlayNetworking.send(hp, new ChargedDapHandler.PerfectDapFreezePayload(false));
         }
      }

      heavenPlayers.remove(uuid);
      heavenReady.remove(uuid);
      fireMaxedStartTime.remove(uuid);
      DapSessionManager.removeSessionForPlayer(uuid);
      DapComboChain.cancelCombo(uuid);
      DapFlair.cleanup(uuid);
      PerfectDapComboHandler.cancelCombo(uuid);
   }

   public static boolean isInBlockingAnimation(UUID uuid) {
      Long endTime = blockingAnimEndTime.get(uuid);
      if (endTime == null) {
         return false;
      } else if (System.currentTimeMillis() >= endTime) {
         blockingAnimEndTime.remove(uuid);
         return false;
      } else {
         return true;
      }
   }

   public static void setBlockingAnimation(UUID uuid, long durationMs) {
      blockingAnimEndTime.put(uuid, System.currentTimeMillis() + durationMs);
   }

   public static boolean isPerfectDapFrozen(UUID playerId) {
      DapFreeze freeze = perfectDapFreezeEnd.get(playerId);
      return freeze != null && freeze.movementFrozen();
   }

   public static boolean isFireDapFrozen(UUID playerId) {
      return fireDapComboFreezeEnd.containsKey(playerId);
   }

   public static boolean isInFireDapBlockingState(UUID playerId) {
      return inFireDapHit.getOrDefault(playerId, false) || fireDapComboFreezeEnd.containsKey(playerId);
   }

   public static boolean isInComboCooldown(UUID playerId) {
      Long cooldownEnd = comboCooldown.get(playerId);
      if (cooldownEnd == null) {
         return false;
      }

      long now = System.currentTimeMillis();
      if (now < cooldownEnd) {
         return true;
      }

      comboCooldown.remove(playerId);
      return false;
   }

   public static void startFireDap(ServerPlayer p1, ServerPlayer p2, Vec3 midpoint) {
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      long now = System.currentTimeMillis();
      fireComboActive.put(id1, true);
      fireComboActive.put(id2, true);
      fireDapStartTime.put(id1, now);
      fireDapStartTime.put(id2, now);
      fireCircleSpawned.put(id1, false);
      fireCircleSpawned.put(id2, false);
      fireDapPartner.put(id1, id2);
      fireDapPartner.put(id2, id1);
      inFireDapHit.put(id1, true);
      inFireDapHit.put(id2, true);
      DapSession session = DapSessionManager.createSession(p1, p2, 1.2, DapSession.DapType.FIRE_DAP);
      if (session == null) {
         fireComboActive.remove(id1);
         fireComboActive.remove(id2);
         fireDapStartTime.remove(id1);
         fireDapStartTime.remove(id2);
      } else {
         session.onComplete(() -> startFireDapAnimation(p1, p2, midpoint));
      }
   }

   private static void startFireDapAnimation(ServerPlayer p1, ServerPlayer p2, Vec3 midpoint) {
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      ServerLevel world = p1.level();
      long now = System.currentTimeMillis();
      fireDapStartTime.put(id1, now);
      fireDapStartTime.put(id2, now);
      com.cooptest.platform.EntityActions.swing(p1, InteractionHand.MAIN_HAND);
      com.cooptest.platform.EntityActions.swing(p2, InteractionHand.MAIN_HAND);
      Vec3 p1Hand = p1.position().add(0.0, 1.4, 0.0);
      Vec3 p2Hand = p2.position().add(0.0, 1.4, 0.0);
      Vec3 handMid = p1Hand.add(p2Hand).scale(0.5);
      ArmorStand stand = new ArmorStand(com.cooptest.platform.MinecraftTypes.ARMOR_STAND, world);
      stand.setPos(handMid.x, handMid.y, handMid.z);
      stand.setInvisible(true);
      stand.setNoGravity(true);
      com.cooptest.platform.EntityActions.invulnerable(stand, true);
      stand.setSilent(true);
      stand.setRemainingFireTicks(0);
      world.addFreshEntity(stand);
      fireDapArmorStands.put(id1, stand);
      PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.FIRE_DAP_HIT.ordinal());
      PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.FIRE_DAP_HIT.ordinal());

      for (ServerPlayer player : p1.level().getServer().getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFirstPersonPayload(id1, true));
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFirstPersonPayload(id2, true));
      }

      p1.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 255, false, false));
      p1.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 255, false, false));
      p2.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 255, false, false));
      p2.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 255, false, false));

      for (ServerPlayer player : p1.level().getServer().getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFreezePayload(id1, true));
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFreezePayload(id2, true));
      }

      setBlockingAnimation(id1, 2292L);
      setBlockingAnimation(id2, 2292L);
      fireDapComboFreezeEnd.put(id1, now + 2292L);
      fireDapComboFreezeEnd.put(id2, now + 2292L);
      openFireComboQTE(p1, p2, now);
   }

   private static void openFireComboQTE(ServerPlayer p1, ServerPlayer p2, long animStart) {
      long now = System.currentTimeMillis();
      long opens = animStart + 830L;
      long closes = animStart + 1650L;
      ChargedDapHandler.FireComboQTE q = new ChargedDapHandler.FireComboQTE(p1.getUUID(), p2.getUUID(), opens, closes);
      fireComboQTEs.put(q.a, q);
      fireComboQTEs.put(q.b, q);
      ChargedDapHandler.FireDapWindowPayload armed = new ChargedDapHandler.FireDapWindowPayload(
         true, (int)Math.max(1L, closes - now), (int)Math.max(0L, opens - now)
      );
      ServerPlayNetworking.send(p1, armed);
      if (p2 != p1) {
         ServerPlayNetworking.send(p2, armed);
      }
   }

   private static void closeFireComboQTE(MinecraftServer server, ChargedDapHandler.FireComboQTE q) {
      fireComboQTEs.remove(q.a);
      fireComboQTEs.remove(q.b);
      if (server != null) {
         ChargedDapHandler.FireDapWindowPayload closed = new ChargedDapHandler.FireDapWindowPayload(false, 0, 0);
         ServerPlayer pa = server.getPlayerList().getPlayer(q.a);
         ServerPlayer pb = server.getPlayerList().getPlayer(q.b);
         if (pa != null) {
            ServerPlayNetworking.send(pa, closed);
         }

         if (pb != null && pb != pa) {
            ServerPlayNetworking.send(pb, closed);
         }
      }
   }

   private static void releaseFireDapLeftovers(UUID id) {
      fireComboActive.remove(id);
      fireCircleSpawned.remove(id);
      ArmorStand st = fireDapArmorStands.remove(id);
      if (st != null && !st.isRemoved()) {
         st.discard();
      }
   }

   private static void onFireComboPress(ServerPlayer player) {
      UUID id = player.getUUID();
      ChargedDapHandler.FireComboQTE q = fireComboQTEs.get(id);
      if (q != null && !q.done) {
         if (inFireDapHit.getOrDefault(id, false)) {
            long now = System.currentTimeMillis();
            if (now < q.opensAt) {
               q.burned = true;
               com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§8too early"), true);
            } else if (now <= q.closesAt) {
               boolean selfTest = q.a.equals(q.b);
               boolean isA = id.equals(q.a);
               boolean already = isA ? q.pressedA : q.pressedB;
               if (!already && !q.burned) {
                  if (selfTest) {
                     q.pressedA = true;
                     q.pressedB = true;
                  } else if (isA) {
                     q.pressedA = true;
                  } else {
                     q.pressedB = true;
                  }

                  if (q.pressedA && q.pressedB && !q.burned) {
                     q.done = true;
                     MinecraftServer server = player.level().getServer();
                     closeFireComboQTE(server, q);
                     ServerPlayer pa = server.getPlayerList().getPlayer(q.a);
                     ServerPlayer pb = server.getPlayerList().getPlayer(q.b);
                     if (pa != null && pb != null) {
                        executeFireDapCombo(pa, pb);
                     }
                  }
               } else {
                  q.burned = true;
                  com.cooptest.neoforge.PlayerActions.message(player, Component.literal("§8combo burned"), true);
               }
            }
         }
      }
   }

   private static void tickFireComboQTEs(MinecraftServer server, long now) {
      if (!fireComboQTEs.isEmpty()) {
         for (ChargedDapHandler.FireComboQTE q : new HashSet<>(fireComboQTEs.values())) {
            if (!q.done && now > q.closesAt) {
               q.done = true;
               closeFireComboQTE(server, q);
               ServerPlayer pa = server.getPlayerList().getPlayer(q.a);
               ServerPlayer pb = server.getPlayerList().getPlayer(q.b);
               String msg;
               if (q.burned) {
                  msg = "§8✗ combo burned";
               } else if (!q.pressedA && !q.pressedB) {
                  msg = "§7✗ no combo";
               } else {
                  String who = !q.pressedA ? (pa != null ? pa.getName().getString() : "?") : (pb != null ? pb.getName().getString() : "?");
                  msg = "§c✗ " + who + " missed the combo!";
               }

               if (pa != null) {
                  com.cooptest.neoforge.PlayerActions.message(pa, Component.literal(msg), true);
               }

               if (pb != null && pb != pa) {
                  com.cooptest.neoforge.PlayerActions.message(pb, Component.literal(msg), true);
               }
            }
         }
      }
   }

   private static void endFireDapFor(UUID uuid) {
      UUID partnerId = fireDapPartner.get(uuid);
      ChargedDapHandler.FireComboQTE q = fireComboQTEs.get(uuid);
      if (q != null) {
         if (partnerId == null) {
            partnerId = q.a.equals(uuid) ? q.b : q.a;
         }

         q.done = true;
         closeFireComboQTE(serverRef, q);
      }

      Set<UUID> ids = new HashSet<>();
      ids.add(uuid);
      if (partnerId != null) {
         ids.add(partnerId);
      }

      for (UUID id : ids) {
         boolean wasInFire = fireDapStartTime.containsKey(id)
            || inFireDapHit.containsKey(id)
            || fireDapComboFreezeEnd.containsKey(id)
            || fireComboActive.containsKey(id);
         fireDapStartTime.remove(id);
         fireDapPartner.remove(id);
         inFireDapHit.remove(id);
         fireCircleSpawned.remove(id);
         fireDapComboRequestTime.remove(id);
         fireDapComboFreezeEnd.remove(id);
         fireComboActive.remove(id);
         blockingAnimEndTime.remove(id);
         ArmorStand st = fireDapArmorStands.remove(id);
         if (st != null && !st.isRemoved()) {
            st.discard();
         }

         if (wasInFire && serverRef != null) {
            for (ServerPlayer p : serverRef.getPlayerList().getPlayers()) {
               ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFreezePayload(id, false));
               ServerPlayNetworking.send(p, new ChargedDapHandler.FireDapFirstPersonPayload(id, false));
            }

            ServerPlayer online = serverRef.getPlayerList().getPlayer(id);
            if (online != null) {
               PoseNetworking.broadcastAnimState(online, 0);
               DapSessionManager.removeSessionForPlayer(id);
            }
         }
      }

      pendingFireArmImpacts.entrySet()
         .removeIf(e -> ids.contains(e.getKey()) || ids.contains(e.getValue().p1.getUUID()) || ids.contains(e.getValue().p2.getUUID()));
      pendingFireTornadoSpawns.entrySet()
         .removeIf(e -> ids.contains(e.getKey()) || ids.contains(e.getValue().p1.getUUID()) || ids.contains(e.getValue().p2.getUUID()));
      if (auraBeamsActive && (ids.contains(auraBeamPlayer1) || ids.contains(auraBeamPlayer2))) {
         auraBeamsActive = false;
      }
   }

   private static void executeFireDapCombo(ServerPlayer p1, ServerPlayer p2) {
      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      long now = System.currentTimeMillis();
      inFireDapHit.remove(id1);
      inFireDapHit.remove(id2);
      fireDapComboRequestTime.remove(id1);
      fireDapComboRequestTime.remove(id2);
      DapSessionManager.removeSessionForPlayer(id1);
      com.cooptest.platform.EntityActions.swing(p1, InteractionHand.MAIN_HAND);
      com.cooptest.platform.EntityActions.swing(p2, InteractionHand.MAIN_HAND);
      fireDapComboFreezeEnd.put(id1, now + 4000L);
      fireDapComboFreezeEnd.put(id2, now + 4000L);
      setBlockingAnimation(id1, 4000L);
      setBlockingAnimation(id2, 4000L);

      for (ServerPlayer player : p1.level().getServer().getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFreezePayload(id1, true));
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFreezePayload(id2, true));
      }

      PoseNetworking.broadcastAnimState(p1, CoopAnimationHandler.AnimState.FIRE_DAP_COMBO_P1.ordinal());
      PoseNetworking.broadcastAnimState(p2, CoopAnimationHandler.AnimState.FIRE_DAP_COMBO_P2.ordinal());
      Vec3 midpoint = p1.position().add(p2.position()).scale(0.5);
      p1.level().playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2.0F, 0.8F);

      for (ServerPlayer player : p1.level().getServer().getPlayerList().getPlayers()) {
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFirstPersonPayload(id1, true));
         ServerPlayNetworking.send(player, new ChargedDapHandler.FireDapFirstPersonPayload(id2, true));
      }

      com.cooptest.neoforge.PlayerActions.message(p1, Component.literal("§c§l\ud83d\udd25 DIVINE FLAME COMBO! \ud83d\udd25"), true);
      com.cooptest.neoforge.PlayerActions.message(p2, Component.literal("§c§l\ud83d\udd25 DIVINE FLAME COMBO! \ud83d\udd25"), true);
      p1.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 255, false, false));
      p1.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 255, false, false));
      p2.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 255, false, false));
      p2.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 255, false, false));
      spawnVerticalFireWalls(p1, p2);
      auraBeamsActive = true;
      auraBeamStartTime = now;
      auraBeamPlayer1 = id1;
      auraBeamPlayer2 = id2;
      pendingFireArmImpacts.put(id1, new ChargedDapHandler.FireDapScheduledEvent(p1, p2, now + 1330L));
      pendingFireTornadoSpawns.put(id1, new ChargedDapHandler.FireDapScheduledEvent(p1, p2, now + 1460L));
   }

   private static void spawnAnimatedAuraBeam(ServerPlayer player, long elapsed) {
      ServerLevel world = player.level();
      Vec3 playerPos = player.position();
      double phase = elapsed % 1000L / 1000.0;

      for (int y = 0; y < 70; y++) {
         double currentY = playerPos.y + y;
         double coreAngle = (y * 20 + elapsed * 0.5) % 360.0;
         double coreRad = Math.toRadians(coreAngle);
         double coreRadius = 0.3;
         double coreX = playerPos.x + Math.cos(coreRad) * coreRadius;
         double coreZ = playerPos.z + Math.sin(coreRad) * coreRadius;
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, coreX, currentY, coreZ, 1, 0.05, 0.05, 0.05, 0.01);
         if (y % 3 == 0) {
            world.sendParticles(ParticleTypes.ENCHANT, coreX, currentY, coreZ, 2, 0.1, 0.1, 0.1, 0.5);
         }

         double midAngle = (y * 15 - elapsed * 0.3) % 360.0;
         double midRad = Math.toRadians(midAngle);
         double midRadius = 0.6;
         double midX = playerPos.x + Math.cos(midRad) * midRadius;
         double midZ = playerPos.z + Math.sin(midRad) * midRadius;
         world.sendParticles(ParticleTypes.FLAME, midX, currentY, midZ, 2, 0.1, 0.1, 0.1, 0.02);
         if (y % 2 == 0) {
            double outerAngle = (y * 10 + elapsed * 0.2) % 360.0;

            for (int i = 0; i < 4; i++) {
               double angle = outerAngle + i * 90;
               double rad = Math.toRadians(angle);
               double outerRadius = 0.9 + Math.sin(phase * Math.PI * 2.0) * 0.2;
               double x = playerPos.x + Math.cos(rad) * outerRadius;
               double z = playerPos.z + Math.sin(rad) * outerRadius;
               world.sendParticles(ParticleTypes.LARGE_SMOKE, x, currentY, z, 1, 0.05, 0.05, 0.05, 0.01);
            }
         }

         if (y % 5 == 0) {
            double waveOffset = Math.sin((y / 70.0 + phase) * Math.PI * 2.0) * 0.5;
            world.sendParticles(ParticleTypes.END_ROD, playerPos.x + waveOffset, currentY, playerPos.z, 1, 0.1, 0.1, 0.1, 0.02);
         }
      }

      for (double angle = 0.0; angle < 360.0; angle += 10.0) {
         double rad = Math.toRadians(angle + elapsed * 0.5);
         double radius = 3.0;
         double x = playerPos.x + Math.cos(rad) * radius;
         double z = playerPos.z + Math.sin(rad) * radius;
         world.sendParticles(ParticleTypes.FLAME, x, playerPos.y + 0.1, z, 3, 0.1, 0.1, 0.1, 0.05);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, playerPos.y + 0.1, z, 2, 0.1, 0.1, 0.1, 0.03);
         if (angle % 30.0 == 0.0) {
            world.sendParticles(ParticleTypes.END_ROD, x, playerPos.y + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
         }
      }
   }

   private static void spawnVerticalFireWalls(ServerPlayer p1, ServerPlayer p2) {
      ServerLevel world = p1.level();
      Vec3 midpoint = p1.position().add(p2.position()).scale(0.5);
      double wallDistance = 5.0;
      int wallHeight = 50;
      int wallLength = 10;

      for (int x = -wallLength / 2; x <= wallLength / 2; x++) {
         for (int y = 0; y < wallHeight; y++) {
            double wx = midpoint.x + x;
            double wy = midpoint.y + y;
            double wz = midpoint.z + wallDistance;
            if (!(Math.abs(x) <= 1.5)) {
               world.sendParticles(ParticleTypes.FLAME, wx, wy, wz, 15, 0.3, 0.3, 0.3, 0.08);
               world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, wx, wy, wz, 8, 0.2, 0.2, 0.2, 0.05);
               if (y % 3 == 0) {
                  world.sendParticles(ParticleTypes.LAVA, wx, wy, wz, 5, 0.2, 0.2, 0.2, 0.03);
               }
            }
         }
      }

      for (int x = -wallLength / 2; x <= wallLength / 2; x++) {
         for (int y = 0; y < wallHeight; y++) {
            double wx = midpoint.x + x;
            double wy = midpoint.y + y;
            double wz = midpoint.z - wallDistance;
            if (!(Math.abs(x) <= 1.5)) {
               world.sendParticles(ParticleTypes.FLAME, wx, wy, wz, 15, 0.3, 0.3, 0.3, 0.08);
               world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, wx, wy, wz, 8, 0.2, 0.2, 0.2, 0.05);
               if (y % 3 == 0) {
                  world.sendParticles(ParticleTypes.LAVA, wx, wy, wz, 5, 0.2, 0.2, 0.2, 0.03);
               }
            }
         }
      }

      for (int z = -wallLength / 2; z <= wallLength / 2; z++) {
         for (int y = 0; y < wallHeight; y++) {
            double wx = midpoint.x + wallDistance;
            double wy = midpoint.y + y;
            double wz = midpoint.z + z;
            if (!(Math.abs(z) <= 1.5)) {
               world.sendParticles(ParticleTypes.FLAME, wx, wy, wz, 15, 0.3, 0.3, 0.3, 0.08);
               world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, wx, wy, wz, 8, 0.2, 0.2, 0.2, 0.05);
               if (y % 3 == 0) {
                  world.sendParticles(ParticleTypes.LAVA, wx, wy, wz, 5, 0.2, 0.2, 0.2, 0.03);
               }
            }
         }
      }

      for (int z = -wallLength / 2; z <= wallLength / 2; z++) {
         for (int y = 0; y < wallHeight; y++) {
            double wx = midpoint.x - wallDistance;
            double wy = midpoint.y + y;
            double wz = midpoint.z + z;
            if (!(Math.abs(z) <= 1.5)) {
               world.sendParticles(ParticleTypes.FLAME, wx, wy, wz, 15, 0.3, 0.3, 0.3, 0.08);
               world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, wx, wy, wz, 8, 0.2, 0.2, 0.2, 0.05);
               if (y % 3 == 0) {
                  world.sendParticles(ParticleTypes.LAVA, wx, wy, wz, 5, 0.2, 0.2, 0.2, 0.03);
               }
            }
         }
      }
   }

   private static void spawnFireCircle(ServerPlayer p1, ServerPlayer p2) {
      ServerLevel world = p1.level();
      Vec3 midpoint = p1.position().add(p2.position()).scale(0.5);
      world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, midpoint.x, midpoint.y + 1.0, midpoint.z, 3, 0.0, 0.0, 0.0, 0.0);
      world.sendParticles(ParticleTypes.EXPLOSION, midpoint.x, midpoint.y + 1.0, midpoint.z, 20, 2.0, 2.0, 2.0, 0.0);
      int radius = 20;

      for (double angle = 0.0; angle < 360.0; angle += 2.0) {
         double rad = Math.toRadians(angle);
         double x = midpoint.x + radius * Math.cos(rad);
         double z = midpoint.z + radius * Math.sin(rad);
         world.sendParticles(ParticleTypes.FLAME, x, midpoint.y + 0.1, z, 20, 0.4, 1.2, 0.4, 0.05);
         world.sendParticles(ParticleTypes.LAVA, x, midpoint.y + 0.1, z, 10, 0.3, 0.6, 0.3, 0.02);
         world.sendParticles(ParticleTypes.LARGE_SMOKE, x, midpoint.y + 0.1, z, 15, 0.5, 1.8, 0.5, 0.1);
         if (angle % 20.0 == 0.0) {
            for (int h = 0; h < 10; h++) {
               world.sendParticles(ParticleTypes.FLAME, x, midpoint.y + h, z, 25, 0.6, 0.6, 0.6, 0.12);
               world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, midpoint.y + h, z, 12, 0.4, 0.4, 0.4, 0.06);
            }
         }
      }

      for (int height = 0; height < 15; height++) {
         for (double angle = 0.0; angle < 360.0; angle += 10.0) {
            double rad = Math.toRadians(angle + height * 25);
            double distance = 3.0 + height * 0.4;
            double x = midpoint.x + distance * Math.cos(rad);
            double z = midpoint.z + distance * Math.sin(rad);
            world.sendParticles(ParticleTypes.FLAME, x, midpoint.y + height, z, 5, 0.3, 0.3, 0.3, 0.04);
            world.sendParticles(net.minecraft.core.particles.PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0f), x, midpoint.y + height, z, 3, 0.2, 0.2, 0.2, 0.02);
            world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, midpoint.y + height, z, 2, 0.15, 0.15, 0.15, 0.01);
         }
      }

      for (int h = 0; h < 20; h++) {
         world.sendParticles(ParticleTypes.FLAME, midpoint.x, midpoint.y + h, midpoint.z, 40, 2.0, 0.5, 2.0, 0.15);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, midpoint.x, midpoint.y + h, midpoint.z, 20, 1.5, 0.3, 1.5, 0.1);
         world.sendParticles(ParticleTypes.LAVA, midpoint.x, midpoint.y + h, midpoint.z, 15, 1.0, 0.2, 1.0, 0.05);
      }

      Random random = new Random();
      int fireCount = 0;
      boolean placeGroundFire = CoopMovesConfig.get().fireDapPlaceFire && !CoopMovesConfig.get().noGriefMode;

      for (int i = 0; placeGroundFire && i < 300; i++) {
         double angle = random.nextDouble() * Math.PI * 2.0;
         double distance = 4.0 + random.nextDouble() * 16.0;
         double x = midpoint.x + Math.cos(angle) * distance;
         double z = midpoint.z + Math.sin(angle) * distance;
         BlockPos pos = new BlockPos((int)x, (int)midpoint.y, (int)z);
         BlockPos above = pos.above();
         if (world.getBlockState(pos).isRedstoneConductor(world, pos) && world.getBlockState(above).isAir()) {
            world.setBlockAndUpdate(above, Blocks.FIRE.defaultBlockState());
            fireCount++;
            world.sendParticles(ParticleTypes.FLAME, x, midpoint.y + 0.5, z, 20, 0.5, 1.0, 0.5, 0.08);
            world.sendParticles(ParticleTypes.LARGE_SMOKE, x, midpoint.y + 0.5, z, 10, 0.4, 0.8, 0.4, 0.06);
            world.sendParticles(ParticleTypes.LAVA, x, midpoint.y + 0.1, z, 5, 0.3, 0.2, 0.3, 0.02);
         }
      }

      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2.5F, 0.5F);
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.5F, 0.6F);
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.0F, 0.7F);
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, ModSounds.EPIC_DAP, SoundSource.PLAYERS, 2.0F, 1.2F);
   }

   private static void fireComboHitShake(ServerLevel world, Vec3 center, ServerPlayer p1, ServerPlayer p2) {
      if (world.getServer() != null) {
         for (ServerPlayer p : world.getServer().getPlayerList().getPlayers()) {
            if (p.level() == world) {
               float amount;
               if (p != p1 && p != p2) {
                  double d = p.position().distanceTo(center);
                  if (d > 32.0) {
                     continue;
                  }

                  amount = (float)(0.9F * (1.0 - d / 32.0));
                  if (amount < 0.15F) {
                     continue;
                  }
               } else {
                  amount = 1.3F;
               }

               ServerPlayNetworking.send(p, new DapFlair.FlairShakePayload(amount, 650));
            }
         }
      }
   }

   private static void executeFireArmImpact(ServerPlayer p1, ServerPlayer p2) {
      ServerLevel world = p1.level();
      ArmorStand stand = fireDapArmorStands.get(p1.getUUID());
      Vec3 midpoint;
      if (stand != null && !stand.isRemoved()) {
         midpoint = stand.position();
      } else {
         midpoint = p1.position().add(p2.position()).scale(0.5).add(0.0, 1.2, 0.0);
      }

      fireComboHitShake(world, midpoint, p1, p2);
      world.sendParticles(ParticleTypes.FLAME, midpoint.x, midpoint.y, midpoint.z, 3, 0.3, 0.3, 0.3, 0.1);
      world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, midpoint.x, midpoint.y, midpoint.z, 2, 0.2, 0.2, 0.2, 0.08);
      Vec3 underArms = new Vec3(midpoint.x, midpoint.y - 0.5, midpoint.z);
      world.sendParticles(ParticleTypes.FLAME, underArms.x, underArms.y, underArms.z, 8, 0.5, 0.2, 0.5, 0.12);
      world.sendParticles(ParticleTypes.LAVA, underArms.x, underArms.y, underArms.z, 4, 0.4, 0.15, 0.4, 0.05);

      for (int ring = 1; ring <= 15; ring++) {
         double radius = ring * 1.5;

         for (double angle = 0.0; angle < 360.0; angle += 8.0) {
            double rad = Math.toRadians(angle);
            double x = midpoint.x + radius * Math.cos(rad);
            double z = midpoint.z + radius * Math.sin(rad);
            world.sendParticles(ParticleTypes.FLAME, x, midpoint.y, z, 3, 0.2, 0.5, 0.2, 0.05);
            world.sendParticles(net.minecraft.core.particles.PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0f), x, midpoint.y, z, 2, 0.15, 0.3, 0.15, 0.03);
         }
      }

      double pillarStartY = midpoint.y + 2.0;

      for (int h = 0; h < 30; h++) {
         world.sendParticles(ParticleTypes.FLAME, midpoint.x, pillarStartY + h, midpoint.z, 25, 1.5, 0.5, 1.5, 0.15);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, midpoint.x, pillarStartY + h, midpoint.z, 15, 1.2, 0.4, 1.2, 0.1);
         world.sendParticles(ParticleTypes.LAVA, midpoint.x, pillarStartY + h, midpoint.z, 10, 1.0, 0.3, 1.0, 0.08);
         if (h < 5) {
            world.sendParticles(ParticleTypes.LARGE_SMOKE, midpoint.x, pillarStartY + h, midpoint.z, 20, 2.0, 0.5, 2.0, 0.12);
         }
      }

      for (double angle = 0.0; angle < 360.0; angle += 3.0) {
         double rad = Math.toRadians(angle);
         double radius = 3.0;
         double x = midpoint.x + Math.cos(rad) * radius;
         double z = midpoint.z + Math.sin(rad) * radius;
         world.sendParticles(ParticleTypes.FLAME, x, midpoint.y, z, 5, 0.1, 0.1, 0.1, 0.08);
         world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, midpoint.y, z, 3, 0.1, 0.1, 0.1, 0.05);
         world.sendParticles(ParticleTypes.END_ROD, x, midpoint.y, z, 1, 0.0, 0.0, 0.0, 0.0);
         if (angle % 15.0 == 0.0) {
            for (int h = 0; h < 10; h++) {
               world.sendParticles(ParticleTypes.FLAME, x, midpoint.y + h, z, 2, 0.05, 0.05, 0.05, 0.02);
            }
         }
      }

      UUID id1 = p1.getUUID();
      UUID id2 = p2.getUUID();
      CoopMovesConfig ccfg = CoopMovesConfig.get();
      double comboR = Math.max(0.1, ccfg.fireComboRadius);
      AABB searchBox = new AABB(midpoint.x - comboR, midpoint.y - comboR, midpoint.z - comboR, midpoint.x + comboR, midpoint.y + comboR, midpoint.z + comboR);

      for (Entity entity : world.getEntities(null, searchBox)) {
         if (!entity.getUUID().equals(id1) && !entity.getUUID().equals(id2)) {
            Vec3 entityPos = entity.position();
            double distance = entityPos.distanceTo(midpoint);
            if (distance < comboR && distance > 0.1) {
               double falloff = (comboR - distance) / comboR;
               if (ccfg.fireComboKnockbackEnabled) {
                  Vec3 direction = entityPos.subtract(midpoint).normalize();
                  double strength = falloff * ccfg.fireComboKnockback;
                  entity.setDeltaMovement(direction.x * strength, 0.8 + strength * 0.5, direction.z * strength);
                  com.cooptest.platform.EntityActions.motionSync(entity, true);
               }

               if (entity instanceof LivingEntity living) {
                  if (ccfg.fireComboDamage > 0.0F) {
                     living.hurt(living.damageSources().explosion(null, null), (float)(falloff * ccfg.fireComboDamage));
                  }

                  if (ccfg.fireComboBurnEntities) {
                     living.igniteForSeconds(ccfg.fireComboBurnSeconds);
                  }
               }
            }
         }
      }

      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, ModSounds.GALACTIC_DAP, SoundSource.PLAYERS, 3.0F, 1.0F);
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.5F, 0.8F);
   }

   private static void spawnFireTornado(ServerPlayer p1, ServerPlayer p2) {
      ServerLevel world = p1.level();
      Vec3 midpoint = p1.position().add(p2.position()).scale(0.5);
      tornadoStartTime = System.currentTimeMillis();
      tornadoActive = true;
      tornadoCenter = midpoint;
      tornadoWorld = world;
      activeTornadoSwirls.clear();
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 4.0F, 0.4F);
      world.playSound(null, midpoint.x, midpoint.y, midpoint.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 3.0F, 0.6F);
   }

   private static void teleportFireDapFacingEachOther(ServerPlayer p1, ServerPlayer p2, double targetDistance) {
      Vec3 p1Pos = p1.position();
      Vec3 p2Pos = p2.position();
      double distance = p1Pos.distanceTo(p2Pos);
      Vec3 direction = p2Pos.subtract(p1Pos).normalize();
      Vec3 midpoint = p1Pos.add(p2Pos).scale(0.5);
      double dx = p2Pos.x - p1Pos.x;
      double dz = p2Pos.z - p1Pos.z;
      float yawP1 = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
      float yawP2 = yawP1 + 180.0F;
      if (Math.abs(distance - targetDistance) > 0.05) {
         Vec3 offset = direction.scale(targetDistance / 2.0);
         Vec3 targetP1 = midpoint.subtract(offset);
         Vec3 targetP2 = midpoint.add(offset);
         com.cooptest.neoforge.PlayerActions.teleport(p1, p1.level(), targetP1.x, targetP1.y, targetP1.z, yawP1, 0.0F);
         com.cooptest.neoforge.PlayerActions.teleport(p2, p2.level(), targetP2.x, targetP2.y, targetP2.z, yawP2, 0.0F);
         p1.setYRot(yawP1);
         p1.setYBodyRot(yawP1);
         p1.setYHeadRot(yawP1);
         p2.setYRot(yawP2);
         p2.setYBodyRot(yawP2);
         p2.setYHeadRot(yawP2);
      } else {
         com.cooptest.neoforge.PlayerActions.teleport(p1, p1.level(), p1Pos.x, p1Pos.y, p1Pos.z, yawP1, 0.0F);
         com.cooptest.neoforge.PlayerActions.teleport(p2, p2.level(), p2Pos.x, p2Pos.y, p2Pos.z, yawP2, 0.0F);
         p1.setYRot(yawP1);
         p1.setYBodyRot(yawP1);
         p1.setYHeadRot(yawP1);
         p2.setYRot(yawP2);
         p2.setYBodyRot(yawP2);
         p2.setYHeadRot(yawP2);
      }
   }

   private static void teleportPerfectDapFacingEachOther(ServerPlayer p1, ServerPlayer p2, double targetDistance) {
      Vec3 p1Pos = p1.position();
      Vec3 p2Pos = p2.position();
      double distance = p1Pos.distanceTo(p2Pos);
      Vec3 direction = p2Pos.subtract(p1Pos).normalize();
      Vec3 midpoint = p1Pos.add(p2Pos).scale(0.5);
      double dx = p2Pos.x - p1Pos.x;
      double dz = p2Pos.z - p1Pos.z;
      float yawP1 = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
      float yawP2 = yawP1 + 180.0F;
      if (Math.abs(distance - targetDistance) > 0.05) {
         Vec3 offset = direction.scale(targetDistance / 2.0);
         Vec3 targetP1 = midpoint.subtract(offset);
         Vec3 targetP2 = midpoint.add(offset);
         com.cooptest.neoforge.PlayerActions.teleport(p1, p1.level(), targetP1.x, targetP1.y, targetP1.z, yawP1, 0.0F);
         com.cooptest.neoforge.PlayerActions.teleport(p2, p2.level(), targetP2.x, targetP2.y, targetP2.z, yawP2, 0.0F);
         p1.setYRot(yawP1);
         p1.setYBodyRot(yawP1);
         p1.setYHeadRot(yawP1);
         p2.setYRot(yawP2);
         p2.setYBodyRot(yawP2);
         p2.setYHeadRot(yawP2);
      } else {
         com.cooptest.neoforge.PlayerActions.teleport(p1, p1.level(), p1Pos.x, p1Pos.y, p1Pos.z, yawP1, 0.0F);
         com.cooptest.neoforge.PlayerActions.teleport(p2, p2.level(), p2Pos.x, p2Pos.y, p2Pos.z, yawP2, 0.0F);
         p1.setYRot(yawP1);
         p1.setYBodyRot(yawP1);
         p1.setYHeadRot(yawP1);
         p2.setYRot(yawP2);
         p2.setYBodyRot(yawP2);
         p2.setYHeadRot(yawP2);
      }
   }

   private static void smoothDapDescent(ServerPlayer player, ArmorStand stand) {
      if (stand != null && !stand.isRemoved()) {
         if (!fireComboActive.getOrDefault(player.getUUID(), false)) {
            ServerLevel world = player.level();
            Vec3 playerPos = player.position();
            Vec3 standPos = stand.position();
            double distanceToPlayer = standPos.distanceTo(playerPos);
            if (distanceToPlayer < 0.8) {
               Vec3 direction = standPos.subtract(playerPos).normalize();
               Vec3 newStandPos = playerPos.add(direction.scale(1.2));
               stand.setPos(newStandPos.x, newStandPos.y, newStandPos.z);
            } else {
               BlockPos feetPos = BlockPos.containing(playerPos.x, playerPos.y - 0.1, playerPos.z);
               boolean solidBlockBelow = !world.getBlockState(feetPos).isAir() && world.getBlockState(feetPos).isRedstoneConductor(world, feetPos);
               if (!solidBlockBelow) {
                  BlockPos checkPos = BlockPos.containing(playerPos.x, playerPos.y - 1.0, playerPos.z);

                  for (int blocksChecked = 0;
                     blocksChecked < 10 && (world.getBlockState(checkPos).isAir() || !world.getBlockState(checkPos).isRedstoneConductor(world, checkPos));
                     blocksChecked++
                  ) {
                     checkPos = checkPos.below();
                  }

                  double groundY = checkPos.getY() + 1.0;
                  if (!(playerPos.y <= groundY + 0.1)) {
                     double newY = playerPos.y - 0.12;
                     newY = Math.max(newY, groundY);
                     if (newY < playerPos.y && newY >= groundY) {
                        player.setPos(playerPos.x, newY, playerPos.z);
                        stand.setPos(standPos.x, newY + 1.4, standPos.z);
                     }
                  }
               }
            }
         }
      }
   }

   public record ChargeReleasePayload() implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.ChargeReleasePayload> ID = new Type(ChargedDapHandler.CHARGE_RELEASE_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.ChargeReleasePayload> CODEC = StreamCodec.unit(
         new ChargedDapHandler.ChargeReleasePayload()
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record ChargeStartPayload() implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.ChargeStartPayload> ID = new Type(ChargedDapHandler.CHARGE_START_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.ChargeStartPayload> CODEC = StreamCodec.unit(
         new ChargedDapHandler.ChargeStartPayload()
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record ChargeSyncPayload(UUID playerId, float chargePercent, float firePercent, boolean isCharging) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.ChargeSyncPayload> ID = new Type(ChargedDapHandler.CHARGE_SYNC_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.ChargeSyncPayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
         buf.writeUUID(payload.playerId);
         buf.writeFloat(payload.chargePercent);
         buf.writeFloat(payload.firePercent);
         buf.writeBoolean(payload.isCharging);
      }, buf -> new ChargedDapHandler.ChargeSyncPayload(buf.readUUID(), buf.readFloat(), buf.readFloat(), buf.readBoolean()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record DapResultPayload(double x, double y, double z, UUID player1, UUID player2, int tier, boolean perfectHit) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.DapResultPayload> ID = new Type(ChargedDapHandler.DAP_RESULT_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.DapResultPayload> CODEC = StreamCodec.ofMember(
         (payload, buf) -> {
            buf.writeDouble(payload.x);
            buf.writeDouble(payload.y);
            buf.writeDouble(payload.z);
            buf.writeUUID(payload.player1);
            buf.writeUUID(payload.player2);
            buf.writeInt(payload.tier);
            buf.writeBoolean(payload.perfectHit);
         },
         buf -> new ChargedDapHandler.DapResultPayload(
            buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readUUID(), buf.readUUID(), buf.readInt(), buf.readBoolean()
         )
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record FacingDapImpactPayload() implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.FacingDapImpactPayload> ID = new Type(ChargedDapHandler.FACING_DAP_IMPACT_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.FacingDapImpactPayload> CODEC = StreamCodec.unit(
         new ChargedDapHandler.FacingDapImpactPayload()
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private static final class FireComboQTE {
      final UUID a;
      final UUID b;
      final long opensAt;
      final long closesAt;
      boolean pressedA;
      boolean pressedB;
      boolean burned;
      boolean done;

      FireComboQTE(UUID a, UUID b, long opensAt, long closesAt) {
         this.a = a;
         this.b = b;
         this.opensAt = opensAt;
         this.closesAt = closesAt;
      }
   }

   public record FireDapFirstPersonPayload(UUID playerId, boolean showBothHands) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.FireDapFirstPersonPayload> ID = new Type(ChargedDapHandler.FIRE_DAP_FP_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.FireDapFirstPersonPayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
         buf.writeUUID(payload.playerId);
         buf.writeBoolean(payload.showBothHands);
      }, buf -> new ChargedDapHandler.FireDapFirstPersonPayload(buf.readUUID(), buf.readBoolean()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record FireDapFreezePayload(UUID playerId, boolean frozen) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.FireDapFreezePayload> ID = new Type(ChargedDapHandler.FIRE_DAP_FREEZE_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.FireDapFreezePayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
         buf.writeUUID(payload.playerId);
         buf.writeBoolean(payload.frozen);
      }, buf -> new ChargedDapHandler.FireDapFreezePayload(buf.readUUID(), buf.readBoolean()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record FireDapJPressPayload() implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.FireDapJPressPayload> ID = new Type(ChargedDapHandler.FIRE_DAP_J_PRESS_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.FireDapJPressPayload> CODEC = StreamCodec.unit(
         new ChargedDapHandler.FireDapJPressPayload()
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private static class FireDapScheduledEvent {
      final ServerPlayer p1;
      final ServerPlayer p2;
      final long executeTime;

      FireDapScheduledEvent(ServerPlayer p1, ServerPlayer p2, long executeTime) {
         this.p1 = p1;
         this.p2 = p2;
         this.executeTime = executeTime;
      }
   }

   public record FireDapWindowPayload(boolean open, int armedMs, int promptDelayMs) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.FireDapWindowPayload> ID = new Type(ChargedDapHandler.FIRE_DAP_WINDOW_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.FireDapWindowPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
         buf.writeBoolean(p.open);
         buf.writeInt(p.armedMs);
         buf.writeInt(p.promptDelayMs);
      }, buf -> new ChargedDapHandler.FireDapWindowPayload(buf.readBoolean(), buf.readInt(), buf.readInt()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   static class HeavenDapData {
      Vec3 originalMidpoint;
      ServerLevel world;
      long startTime;
      UUID partnerId;

      HeavenDapData(Vec3 originalMidpoint, ServerLevel world, long startTime, UUID partnerId) {
         this.originalMidpoint = originalMidpoint;
         this.world = world;
         this.startTime = startTime;
         this.partnerId = partnerId;
      }
   }

   private static class HeavenParticleSpawner {
      final ServerLevel world;
      final Vec3 pos;
      final long startTime;
      final long endTime;

      HeavenParticleSpawner(ServerLevel world, Vec3 pos, long durationMs) {
         this.world = world;
         this.pos = pos;
         this.startTime = System.currentTimeMillis();
         this.endTime = this.startTime + durationMs;
      }
   }

   public record HeavenReadyPayload(UUID playerId, boolean ready) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.HeavenReadyPayload> ID = new Type(Identifier.fromNamespaceAndPath("cooptest", "heaven_ready"));
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.HeavenReadyPayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
         buf.writeUUID(payload.playerId);
         buf.writeBoolean(payload.ready);
      }, buf -> new ChargedDapHandler.HeavenReadyPayload(buf.readUUID(), buf.readBoolean()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record ImpactFramePayload(int durationMs, boolean grayscale) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.ImpactFramePayload> ID = new Type(ChargedDapHandler.IMPACT_FRAME_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.ImpactFramePayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
         buf.writeInt(payload.durationMs);
         buf.writeBoolean(payload.grayscale);
      }, buf -> new ChargedDapHandler.ImpactFramePayload(buf.readInt(), buf.readBoolean()));

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record PerfectDapFreezePayload(boolean frozen) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.PerfectDapFreezePayload> ID = new Type(ChargedDapHandler.PERFECT_DAP_FREEZE_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.PerfectDapFreezePayload> CODEC = StreamCodec.ofMember(
         (payload, buf) -> buf.writeBoolean(payload.frozen), buf -> new ChargedDapHandler.PerfectDapFreezePayload(buf.readBoolean())
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record PerfectDapImpactFramePayload(int frameIndex) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.PerfectDapImpactFramePayload> ID = new Type(ChargedDapHandler.PERFECT_DAP_IMPACT_FRAME_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.PerfectDapImpactFramePayload> CODEC = StreamCodec.ofMember(
         (payload, buf) -> buf.writeInt(payload.frameIndex), buf -> new ChargedDapHandler.PerfectDapImpactFramePayload(buf.readInt())
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private static class SaturnRing {
      final Vec3 center;
      final long startTime;
      final long endTime;

      SaturnRing(Vec3 center, long startTime) {
         this.center = center;
         this.startTime = startTime;
         this.endTime = startTime + 20000L;
      }
   }

   private record ScheduledParticles(ServerLevel world, double x, double y, double z, long spawnTime) {
   }


   private static class TornadoSwirlEntity {
      final Vec3 startCenter;
      final ServerLevel world;
      double angle;
      double height;
      double radius;
      int age;

      TornadoSwirlEntity(ServerLevel world, Vec3 center, double startAngle, double startRadius) {
         this.world = world;
         this.startCenter = center;
         this.angle = startAngle;
         this.height = 0.0;
         this.radius = startRadius;
         this.age = 0;
      }

      boolean tick() {
         this.height += 0.2;
         this.angle += 18.0;
         if (this.height < 30.0) {
            this.radius += 0.08;
         } else {
            this.radius -= 0.05;
         }

         double x = this.startCenter.x + Math.cos(Math.toRadians(this.angle)) * this.radius;
         double z = this.startCenter.z + Math.sin(Math.toRadians(this.angle)) * this.radius;
         double y = this.startCenter.y + this.height;
         this.world.sendParticles(ParticleTypes.FLAME, x, y, z, 8, 0.3, 0.3, 0.3, 0.08);
         this.world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 4, 0.2, 0.2, 0.2, 0.05);
         if (this.height % 5.0 < 0.5) {
            this.world.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 6, 0.4, 0.4, 0.4, 0.06);
            this.world.sendParticles(ParticleTypes.LAVA, x, y, z, 3, 0.2, 0.2, 0.2, 0.02);
         }

         this.age++;
         return this.height < 60.0 && this.age < 60;
      }
   }

   public record WhiffCooldownPayload(long cooldownDurationMs) implements CustomPacketPayload {
      public static final Type<ChargedDapHandler.WhiffCooldownPayload> ID = new Type(ChargedDapHandler.WHIFF_COOLDOWN_ID);
      public static final StreamCodec<FriendlyByteBuf, ChargedDapHandler.WhiffCooldownPayload> CODEC = StreamCodec.ofMember(
         (payload, buf) -> buf.writeLong(payload.cooldownDurationMs), buf -> new ChargedDapHandler.WhiffCooldownPayload(buf.readLong())
      );

      public Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }
}
