package com.cooptest.meme;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class SpinYeetCameraRollMixin {
   @Shadow
   private Quaternionf rotation;

   @Inject(method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V", at = @At("RETURN"))
   private void spinYeet$applyRoll(BlockGetter area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
      float roll = SpinYeetClientHandler.getCameraRoll();
      if (!(Math.abs(roll) < 0.001F)) {
         this.rotation.rotateZ((float)Math.toRadians(roll));
      }
   }
}
