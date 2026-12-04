package com.cooptest.mixin.client.compat;

import com.cooptest.client.CoopAnimationHandler;
import java.util.Optional;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net/conczin/mca/MCAClient", remap = false)
public abstract class McaPlayerRendererMixin {
   @Inject(method = "getPlayerData", at = @At("HEAD"), cancellable = true, require = 0)
   private static void coopmoves$hidePlayerData(UUID uuid, CallbackInfoReturnable<Optional<?>> cir) {
      if (uuid != null && CoopAnimationHandler.isAnimating(uuid)) {
         cir.setReturnValue(Optional.empty());
      }
   }

   @Inject(method = "useVillagerRenderer", at = @At("HEAD"), cancellable = true, require = 0)
   private static void coopmoves$skipVillagerRenderer(UUID uuid, CallbackInfoReturnable<Boolean> cir) {
      if (uuid != null && CoopAnimationHandler.isAnimating(uuid)) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "useGeneticsRenderer", at = @At("HEAD"), cancellable = true, require = 0)
   private static void coopmoves$skipGeneticsRenderer(UUID uuid, CallbackInfoReturnable<Boolean> cir) {
      if (uuid != null && CoopAnimationHandler.isAnimating(uuid)) {
         cir.setReturnValue(false);
      }
   }
}
