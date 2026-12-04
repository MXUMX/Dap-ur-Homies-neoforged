package com.cooptest;

import com.cooptest.blackflash.BlackFlashHandler;
import com.cooptest.bros.BrosHandler;
import com.cooptest.bully.BullyDapHandler;
import com.cooptest.bully.BullyFailHandler;
import com.cooptest.highfive.HighFiveNormalHandler;
import com.cooptest.highfive.ReadyFiveHandler;
import com.cooptest.highfive.ReadyHugHandler;
import com.cooptest.highfive.ReadyPushHandler;
import com.cooptest.meme.SpinYeetConfig;
import com.cooptest.meme.SpinYeetHandler;
import com.cooptest.platform.CommandRegistrationCallback;
import com.cooptest.platform.ModInitializer;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.spin.HandSpinHandler;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

public class TestCoop implements ModInitializer {
   @Override
   public void onInitialize() {
      try {
         CoopMovesConfig.load();
         CoopMovesConfig cfg = CoopMovesConfig.get();
         PoseNetworking.registerPayloads();
         NormalFacingDapHandler.registerPayloads();
         SitHandler.registerPayloads();
         DuoPoseHandler.registerPayloads();
         PoseNetworking.registerServerReceiver();
         GrabNetworking.registerPayloads();
         GrabMechanic.ShieldModePayload.register();
         SpinHandler.registerPayloads();
         GroundPoundHandler.registerPayloads();
         FallDapHandler.registerPayloads();
         HighfiveDapHandler.registerPayloads();
         HandSpinHandler.registerPayloads();
         HighFiveHandler.registerPayloads();
         com.cooptest.highfive.HighFiveShakeHandler.registerPayloads();
         HighFivePassHandler.registerPayloads();
         ReadyFiveHandler.registerPayloads();
         ReadyHugHandler.registerPayloads();
         HuddleHandler.registerPayloads();
         ChargedDapHandler.registerPayloads();
         ChargedDapHandler.registerChargeReceivers();
         QTEManager.registerPayloads();
         QTEManager.registerServerReceiver();
         DapImpactTimeline.register();
         FacingDapHandler.register();
         DapFusionHandler.registerPayloads();
         DapPositioning.registerPayloads();
         DapFlair.registerPayloads();
         DapRunHandler.registerPayloads();
         MeteorStrikeHandler.registerPayloads();
         BullyDapHandler.registerPayloads();
         PushInteractionHandler.registerPayloads();
         ReadyPushHandler.registerPayloads();
         FallCatchHandler.registerPayloads();
         MarioJumpHandler.registerPayloads();
         HeavenDapPayloads.registerPayloads();
         ClapHandler.registerPayloads();
         SikeFollowUpHandler.registerPayloads();
         BrosHandler.registerPayloads();
         SpearStrikeHandler.registerPayloads();
         BlackFlashHandler.registerPayloads();
         HuddleFx.registerPayloads();
         KickHandler.registerPayloads();
         DapHoldHandler.registerPayloads();
         SlapHandler.registerPayloads();
         com.cooptest.slap.SlapBuryHandler.registerPayloads();
         StrongSlapHandler.registerPayloads();
         DapFlair.register();
         if (cfg.enableGrab) {
            GrabNetworking.registerServerReceivers();
            GrabInteractionHandler.register();
            GrabMechanic.registerShieldDamageEvent();
            GrabActionLock.register();
            if (cfg.enableSpin) {
               SpinHandler.register();
            }

            if (cfg.enableGroundPound) {
               GroundPoundHandler.register();
            }

            HandSpinHandler.register();
         }

         if (cfg.enableHighFive) {
            HighFiveHandler.register();
            com.cooptest.highfive.HighFiveShakeHandler.register();
            if (cfg.enableHighfiveDap) {
               HighfiveDapHandler.register();
            }

            HighFivePassHandler.register();
            HighFiveNormalHandler.register();
            ReadyFiveHandler.register();
         }

         if (cfg.enableHighFiveHug) {
            ReadyHugHandler.register();
         }

         if (cfg.enableHighFive) {
            HuddleHandler.register();
         }

         if (cfg.enableDap) {
            ChargedDapHandler.register();
            DapSessionManager.register();
            DapFusionHandler.register();
            DapPositioning.register();
            DapRunHandler.register();
            MeteorStrikeHandler.register();
            PerfectDapComboHandler.register();
            NormalFacingDapHandler.register();
            DuoPoseHandler.register();
            BullyDapHandler.register();
            BullyFailHandler.register();
         }

         if (cfg.enableDapHold) {
            DapHoldHandler.register();
         }

         if (cfg.enablePush) {
            ReadyPushHandler.register();
         }

         if (cfg.enableCatch) {
            FallCatchHandler.register();
         }

         if (cfg.enableMarioJump) {
            MarioJumpHandler.register();
         }

         if (cfg.enableHeavenDap) {
         }

         if (cfg.enableFallDap) {
            FallDapHandler.register();
         }

         if (cfg.enableClap) {
            ClapHandler.register();
         }

         MahitoTrollHandler.register();
         SitHandler.register();
         AnimationTickHandler.register();
         LaunchedPlayerTracker.register();
         CarryingSlowdown.register();
         SpinYeetConfig.load();
         SpinYeetHandler.registerPayloads();
         SpinYeetHandler.register();
         PactHandler.register();
         RallyBeaconHandler.register();
         FlairBarrierHandler.register();
         BrosHandler.register();
         SpearStrikeHandler.register();
         BlackFlashHandler.register();
         HighFiveStreakHandler.register();
         CoopSlowCleanup.register();
         PlayerCleanupHandler.register();
         BlackHoodNetworking.registerPayloads();
         BlackHoodHandler.register();
         CuffHandler.register();
         if (cfg.enableKick) {
            KickHandler.register();
         }

         SlapHandler.register();
         if (cfg.enableSlap) {
            com.cooptest.slap.SlapBuryHandler.register();
            StrongSlapHandler.register();
            SikeFollowUpHandler.register();
         }

         CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register((LiteralArgumentBuilder)Commands.literal("sit").executes(SitHandler::executeSit));
            StrongSlapCommand.register(dispatcher);
            HeavenDapCommand.register(dispatcher);
         });
         ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (cfg.enableGrab) {
               if (cfg.enableGroundPound) {
                  GroundPoundHandler.tick(server);
               }

               GrabMechanic.tick(server);
               if (cfg.enableSpin) {
                  SpinHandler.tick(server);
               }
            }

            QTEManager.tick(server);
            if (cfg.enableDap) {
               ChargedDapHandler.checkTickSpeedRestore(server);
               if (cfg.enableDapCombo) {
                  DapComboChain.tick(server);
               }
            }

            if (cfg.enablePush && server.getTickCount() % 20 == 0) {
               PushInteractionHandler.cleanupExpiredImmunity();
            }
         });
      } catch (Exception e) {
         System.err.println("[TestCoop] CRASH during initialization!");
         e.printStackTrace();
         throw new RuntimeException("TestCoop initialization failed", e);
      }
   }

   private static int triggerTestFive(ServerPlayer player, int mode) {
      Vec3 fwd = HighFiveHandler.horizontalForward(player);
      double spawnDist = 1.5;
      double sx = player.getX() + fwd.x * spawnDist;
      double sy = player.getY();
      double sz = player.getZ() + fwd.z * spawnDist;
      ArmorStand stand = new ArmorStand(com.cooptest.platform.MinecraftTypes.ARMOR_STAND, player.level());
      stand.setPosRaw(sx, sy, sz);
      float yaw = (float)Math.toDegrees(Math.atan2(-(sx - player.getX()), sz - player.getZ()));
      stand.setYRot(yaw);
      stand.setYHeadRot(yaw);
      stand.setYBodyRot(yaw);
      com.cooptest.platform.EntityActions.invulnerable(stand, true);
      player.level().addFreshEntity(stand);
      long now = System.currentTimeMillis();
      switch (mode) {
         case 1:
            PoseNetworking.broadcastAnimState(player, 112);
            HighFiveNormalHandler.executeFastSolo(player, now);
            break;
         case 2:
            PoseNetworking.broadcastAnimState(player, 112);
            HighFiveNormalHandler.executeMixedSoloFast(player, now);
            break;
         default:
            PoseNetworking.broadcastAnimState(player, 20);
            HighFiveNormalHandler.executeNormalSolo(player, now);
      }

      new Thread(() -> {
         try {
            Thread.sleep(2200L);
         } catch (InterruptedException var3x) {
         }

         player.level().getServer().execute(stand::discard);
      }).start();
      return 1;
   }
}
