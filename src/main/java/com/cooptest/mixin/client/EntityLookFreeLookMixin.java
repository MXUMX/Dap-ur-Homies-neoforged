package com.cooptest.mixin.client;

import com.cooptest.client.HuddleFreeLook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityLookFreeLookMixin {
   @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
   private void coop$huddleFreeLook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
      if ((Object)this == Minecraft.getInstance().player) {
         if (HuddleFreeLook.active()) {
            HuddleFreeLook.look(cursorDeltaX, cursorDeltaY);
            ci.cancel();
         }
      }
   }
}
