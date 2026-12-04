package com.cooptest.mixin.client;

import com.cooptest.slap.client.SlapBuryClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class BuriedNoPushOutMixin {
    @Inject(method = "moveTowardsClosestSpace(DD)V", at = @At("HEAD"), cancellable = true)
    private void coop$stayBuried(double x, double z, CallbackInfo ci) {
        if (SlapBuryClient.isBuried()) ci.cancel();
    }
}
