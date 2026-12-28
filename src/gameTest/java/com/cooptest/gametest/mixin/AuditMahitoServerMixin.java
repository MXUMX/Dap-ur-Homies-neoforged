package com.cooptest.gametest.mixin;

import com.cooptest.MahitoTrollHandler;
import com.cooptest.gametest.MahitoInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MahitoTrollHandler.class, remap = false)
abstract class AuditMahitoServerMixin {
    @Inject(method = "checkForMahitoTroll", at = @At("HEAD"))
    private static void beforeDap(ServerPlayer a, ServerPlayer b, CallbackInfo callback) { MahitoInputAudit.dapBoundary(a, b, false); }
    @Inject(method = "checkForMahitoTroll", at = @At("RETURN"))
    private static void afterDap(ServerPlayer a, ServerPlayer b, CallbackInfo callback) { MahitoInputAudit.dapBoundary(a, b, true); }
    @Inject(method = "startTroll", at = @At("HEAD"))
    private static void start(ServerPlayer victim, ServerPlayer troller, CallbackInfo callback) { MahitoInputAudit.curseBoundary(victim, false); }
    @Inject(method = "executeDeath", at = @At("HEAD"))
    private static void death(ServerPlayer victim, CallbackInfo callback) { MahitoInputAudit.curseBoundary(victim, true); }
}
