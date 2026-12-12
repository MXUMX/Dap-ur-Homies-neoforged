package com.cooptest.gametest.mixin;

import com.cooptest.ChargedDapHandler;
import com.cooptest.gametest.DapComboInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChargedDapHandler.class, remap = false)
abstract class AuditDapComboMixin {
    @Inject(method = "onChargeRelease", at = @At("HEAD"))
    private static void releaseHead(ServerPlayer player, CallbackInfo ci) { DapComboInputAudit.observeRelease(player, "head"); }
    @Inject(method = "onChargeRelease", at = @At("RETURN"))
    private static void releaseReturn(ServerPlayer player, CallbackInfo ci) { DapComboInputAudit.observeRelease(player, "return"); }
    @Inject(method = "executeDap", at = @At("HEAD"))
    private static void nativeRelease(ServerPlayer a, ServerPlayer b, float chargeA, float chargeB, float fireA, float fireB,
                                      float sync, long first, long second, CallbackInfo ci) {
        DapComboInputAudit.observeDap(chargeA, chargeB, fireA, fireB, first, second);
    }
}
