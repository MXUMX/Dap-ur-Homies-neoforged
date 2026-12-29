package com.cooptest.gametest.mixin;

import com.cooptest.blackflash.BlackFlashRewards;
import com.cooptest.gametest.BlackFlashInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlackFlashRewards.class, remap = false)
abstract class AuditBlackFlashRewardMixin {
    @Inject(method = "grant", at = @At("RETURN"))
    private static void rewarded(ServerPlayer player, CallbackInfo callback) {
        BlackFlashInputAudit.rewarded(player);
        com.cooptest.gametest.TodoInputAudit.rewarded(player);
    }
}
