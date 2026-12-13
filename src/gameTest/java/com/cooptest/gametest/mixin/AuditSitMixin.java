package com.cooptest.gametest.mixin;

import com.cooptest.SitHandler;
import com.cooptest.gametest.SitInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SitHandler.class, remap = false)
abstract class AuditSitMixin {
    @Inject(method = "sit", at = @At("HEAD"))
    private static void sit(ServerPlayer player, CallbackInfo ci) { SitInputAudit.event("sit", player); }
    @Inject(method = "startPickup", at = @At("HEAD"))
    private static void pickup(ServerPlayer helper, ServerPlayer sitter, CallbackInfo ci) { SitInputAudit.event("pickup", sitter); }
    @Inject(method = "standup", at = @At("HEAD"))
    private static void stand(ServerPlayer player, Double originalY, CallbackInfo ci) { SitInputAudit.event("stand", player); }
}
