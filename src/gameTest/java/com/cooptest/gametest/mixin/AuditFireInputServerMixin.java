package com.cooptest.gametest.mixin;

import com.cooptest.ChargedDapHandler;
import com.cooptest.gametest.FireInputObservations;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChargedDapHandler.class, remap = false)
abstract class AuditFireInputServerMixin {
    @Inject(method = "onChargeRelease", at = @At("HEAD"))
    private static void beforeRelease(ServerPlayer player, CallbackInfo callback) {
        FireInputObservations.chargeRelease("before", player);
    }
    @Inject(method = "onChargeRelease", at = @At("RETURN"))
    private static void afterRelease(ServerPlayer player, CallbackInfo callback) {
        FireInputObservations.chargeRelease("after", player);
    }
    @Inject(method = "onFireComboPress", at = @At("HEAD"))
    private static void beforePress(ServerPlayer player, CallbackInfo callback) {
        FireInputObservations.serverPress("before", player);
    }
    @Inject(method = "onFireComboPress", at = @At("RETURN"))
    private static void afterPress(ServerPlayer player, CallbackInfo callback) {
        FireInputObservations.serverPress("after", player);
    }
}
