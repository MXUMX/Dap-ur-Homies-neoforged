package com.cooptest.gametest.mixin;

import com.cooptest.MarioJumpHandler;
import com.cooptest.gametest.MarioInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MarioJumpHandler.class, remap = false)
abstract class AuditMarioServerMixin {
    @Inject(method = "onMarioJumpRequest", at = @At("HEAD"))
    private static void request(ServerPlayer player, CallbackInfo callback) { MarioInputAudit.request(player); }
    @Inject(method = "executeMarioJump", at = @At("HEAD"))
    private static void before(ServerPlayer player, ServerPlayer target, CallbackInfo callback) { MarioInputAudit.before(player, target); }
    @Inject(method = "executeMarioJump", at = @At("RETURN"))
    private static void after(ServerPlayer player, ServerPlayer target, CallbackInfo callback) { MarioInputAudit.after(player, target); }
}
