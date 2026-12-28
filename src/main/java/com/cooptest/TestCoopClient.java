package com.cooptest;

import com.cooptest.blackflash.BlackFlashClient;
import com.cooptest.bros.client.BrosClientHandler;
import com.cooptest.client.BlackHoodClientHandler;
import com.cooptest.client.BullyDapClientHandler;
import com.cooptest.client.CatchClientHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.ClapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.CoopCameraShakeHandler;
import com.cooptest.client.CoopClientSettings;
import com.cooptest.client.DapFlairClientHandler;
import com.cooptest.client.DapHoldClientHandler;
import com.cooptest.client.DapRunClientHandler;
import com.cooptest.client.DuoPoseClientHandler;
import com.cooptest.client.FallDapClientHandler;
import com.cooptest.client.FireComboClientHandler;
import com.cooptest.client.FusionClientHandler;
import com.cooptest.client.GrabClientEffects;
import com.cooptest.client.GrabClientNetworking;
import com.cooptest.client.GroundPoundClientHandler;
import com.cooptest.client.HeavenDapClientHandler;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.client.HighFivePassClientHandler;
import com.cooptest.client.HuddleClientHandler;
import com.cooptest.client.HuddleFreeLook;
import com.cooptest.client.HuddleFxClient;
import com.cooptest.client.HuddleHeadLook;
import com.cooptest.client.KickClientHandler;
import com.cooptest.client.MahitoClientHandler;
import com.cooptest.client.MarioJumpClientHandler;
import com.cooptest.client.MeteorStrikeClientHandler;
import com.cooptest.client.PushClientHandler;
import com.cooptest.client.QTEClientHandler;
import com.cooptest.client.SikeFollowUpClientHandler;
import com.cooptest.client.SitClientHandler;
import com.cooptest.client.SlapClientHandler;
import com.cooptest.client.SpearStrikeClientHandler;
import com.cooptest.client.SpinClientHandler;
import com.cooptest.client.StrongSlapClientHandler;
import com.cooptest.client.ThrowPowerHUD;
import com.cooptest.client.TrajectoryRenderer;
import com.cooptest.client.compat.EmfCompat;
import com.cooptest.highfive.client.ReadyFiveClientHandler;
import com.cooptest.highfive.client.ReadyHugClientHandler;
import com.cooptest.highfive.client.ReadyPushClientHandler;
import com.cooptest.platform.ClientModInitializer;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.spin.client.HandSpinClientHandler;
import com.cooptest.spin.client.HandSpinRenderSync;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;


public class TestCoopClient implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      PoseNetworking.registerClientReceiver();
      GrabClientNetworking.register();
      GrabInputHandler.register();
      GrabClientEffects.register();
      ThrowPowerHUD.register();
      TrajectoryRenderer.register();
      HighFiveClientHandler.register();
      com.cooptest.highfive.client.HighFiveShakeClientHandler.register();
      com.cooptest.client.HighfiveDapClientHandler.register();
      HighFivePassClientHandler.register();
      ReadyFiveClientHandler.register();
      ReadyHugClientHandler.register();
      ChargedDapClientHandler.register();
      FireComboClientHandler.register();
      PushClientHandler.register();
      ReadyPushClientHandler.register();
      CatchClientHandler.register();
      MahitoClientHandler.register();
      FallDapClientHandler.register();
      DapHoldClientHandler.register();
      MarioJumpClientHandler.register();
      BullyDapClientHandler.register();
      HeavenDapClientHandler.register();
      QTEClientHandler.registerReceivers();
      ClapClientHandler.register();
      DapFusionHandler.registerClientPayloads();
      FusionClientHandler.register();
      MeteorStrikeHandler.registerClientPayloads();
      MeteorStrikeClientHandler.register();
      KickClientHandler.register();
      SpinClientHandler.register();
      GroundPoundClientHandler.register();
      DapRunClientHandler.register();
      DapFlairClientHandler.register();
      BlackFlashClient.register();
      HuddleFreeLook.register();
      HuddleHeadLook.register();
      HuddleFxClient.register();
      SlapClientHandler.register();
      com.cooptest.slap.client.SlapBuryClient.register();
      HuddleClientHandler.register();
      StrongSlapClientHandler.register();
      SikeFollowUpClientHandler.register();
      BrosClientHandler.register();
      SpearStrikeClientHandler.register();
      CoopClientSettings.register();
      DuoPoseClientHandler.register();
      HandSpinClientHandler.register();
      HandSpinRenderSync.register();
      com.cooptest.meme.SpinYeetClientHandler.register();
      ClientTickEvents.END_CLIENT_TICK
         .register(
            client -> {
               if (client.player != null) {
                  if (client.player.getMainHandItem().isEmpty()) {
                     boolean hasTodo = client.player
                        .hasEffect((Holder)BuiltInRegistries.MOB_EFFECT.get(Identifier.fromNamespaceAndPath("testcoop", "todo")).orElse(null));
                     if (hasTodo) {
                        long win = client.getWindow().handle();
                        boolean rmbHeld = com.cooptest.platform.ClientInputs.mouseDown(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
                        ClientPlayNetworking.send(new ClapHandler.TodoRightClickPayload(rmbHeld));
                     }
                  }
               }
            }
         );
      CoopAnimationHandler.register();
      SitClientHandler.register();
      BlackHoodClientHandler.register();
      ClientPlayNetworking.registerGlobalReceiver(
         NormalFacingDapHandler.FaceDapSessionPayload.ID,
         (payload, context) -> context.client().execute(() -> ChargedDapClientHandler.setInFaceDapSession(payload.active()))
      );
      ClientPlayNetworking.registerGlobalReceiver(
         NormalFacingDapHandler.FaceDapShakePayload.ID,
         (payload, context) -> context.client().execute(() -> CoopCameraShakeHandler.shake(payload.amount(), payload.durationMs()))
      );
      EmfCompat.init();
   }
}
