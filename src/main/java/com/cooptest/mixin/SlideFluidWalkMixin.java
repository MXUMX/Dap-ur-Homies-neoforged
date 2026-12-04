package com.cooptest.mixin;

import com.cooptest.blackflash.BlackFlashFluidWalk;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class SlideFluidWalkMixin {
   @Inject(method = "canStandOnFluid(Lnet/minecraft/world/level/material/FluidState;)Z", at = @At("HEAD"), cancellable = true)
   private void coop$slideWalkOnFluid(FluidState state, CallbackInfoReturnable<Boolean> cir) {
      if (BlackFlashFluidWalk.allows((LivingEntity)(Object)this, state)) {
         cir.setReturnValue(true);
      }
   }
}
