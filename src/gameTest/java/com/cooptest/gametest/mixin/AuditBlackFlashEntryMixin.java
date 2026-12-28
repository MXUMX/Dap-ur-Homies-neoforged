package com.cooptest.gametest.mixin;

import com.cooptest.blackflash.BlackFlashDap;
import com.cooptest.gametest.BlackFlashInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlackFlashDap.class, remap = false)
abstract class AuditBlackFlashEntryMixin {
    @Inject(method = "execute(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerPlayer;Z)V", at = @At("HEAD"))
    private static void entered(ServerPlayer a, ServerPlayer b, boolean counted, CallbackInfo callback) { BlackFlashInputAudit.entered(a, b, counted); }
}
