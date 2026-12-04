package com.cooptest.mixin.client;

import com.cooptest.blackflash.BlackFlashSlideClient;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.DapHoldClientHandler;
import com.cooptest.client.DivineFlamComboClient;
import com.cooptest.client.DuoPoseClientHandler;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.client.HuddleClientHandler;
import com.cooptest.client.StrongSlapClientHandler;
import com.cooptest.highfive.client.ReadyHugClientHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class MovementFreezeMixin extends ClientInput {
   @Inject(method = "tick()V", at = @At("TAIL"))
   private void onTick(CallbackInfo ci) {
      boolean shouldFreeze = HighFiveClientHandler.isLocalPlayerFrozen()
         || DivineFlamComboClient.isLocalPlayerInCombo()
         || ChargedDapClientHandler.isLocalPlayerFireDapFrozen()
         || ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen()
         || DapHoldClientHandler.isLocalPlayerFrozen()
         || ChargedDapClientHandler.isDapBadBlocking()
         || StrongSlapClientHandler.isLocalPlayerFrozen()
         || DuoPoseClientHandler.isLocalPlayerFrozen()
         || ReadyHugClientHandler.isLocalPlayerInHug()
         || com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerInHandshake()
         || com.cooptest.slap.client.SlapBuryClient.isBuried()
         || com.cooptest.bros.client.BrosClientHandler.isEngaged()
         || isInHuddle()
         || isLocalPlayerCuffed()
         || isInHandSpin()
         || BlackFlashSlideClient.isSliding();
      if (shouldFreeze) {
         moveVector = net.minecraft.world.phys.Vec2.ZERO;
         keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
      } else {
         if (HuddleClientHandler.isSuppressingSneak()) {
            keyPresses = new net.minecraft.world.entity.player.Input(
               keyPresses.forward(), keyPresses.backward(), keyPresses.left(), keyPresses.right(),
               keyPresses.jump(), false, keyPresses.sprint());
         }
      }
   }

   private static boolean isInHuddle() {
      Minecraft client = Minecraft.getInstance();
      return client.player == null ? false : CoopAnimationHandler.isInHuddleAnim(client.player.getUUID());
   }

   private static boolean isInHandSpin() {
      return com.cooptest.spin.client.HandSpinClientHandler.isLocalPlayerSpinning()
         || com.cooptest.spin.client.HandSpinClientHandler.isLocalPlayerMonkeFlying();
   }

   private static boolean isLocalPlayerCuffed() {
      return CoopAnimationHandler.isLocalPlayerCuffed();
   }
}
