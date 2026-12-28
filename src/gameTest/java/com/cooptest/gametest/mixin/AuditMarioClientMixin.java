package com.cooptest.gametest.mixin;

import com.cooptest.client.MarioJumpClientHandler;
import com.cooptest.gametest.MarioInputAudit;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MarioJumpClientHandler.class, remap = false)
abstract class AuditMarioClientMixin {
    @Inject(method = "isOnPlayerHead", at = @At("RETURN"))
    private static void checked(Minecraft client, CallbackInfoReturnable<Boolean> callback) {
        MarioInputAudit.headCheck(client, callback.getReturnValue());
    }
}
