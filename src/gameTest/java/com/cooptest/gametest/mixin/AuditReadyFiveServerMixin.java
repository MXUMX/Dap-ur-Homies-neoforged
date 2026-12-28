package com.cooptest.gametest.mixin;

import com.cooptest.gametest.ReadyFiveInputAudit;
import com.cooptest.highfive.ReadyFiveHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ReadyFiveHandler.class, remap = false)
abstract class AuditReadyFiveServerMixin {
    @Inject(method = "onHandRaise", at = @At("HEAD"))
    private static void arm(ServerPlayer player, CallbackInfoReturnable<Boolean> callback) {
        ReadyFiveInputAudit.observeArm(player);
    }
    @Inject(method = "start", at = @At("HEAD"))
    private static void paired(ServerPlayer first, ServerPlayer second, long now, CallbackInfo callback) {
        ReadyFiveInputAudit.recordPair(first.getName().getString(), second.getName().getString());
    }
    @Inject(method = "impact", at = @At("HEAD"))
    private static void impact(ServerPlayer first, ServerPlayer second, boolean air, CallbackInfo callback) {
        ReadyFiveInputAudit.recordServerImpact();
    }
}
