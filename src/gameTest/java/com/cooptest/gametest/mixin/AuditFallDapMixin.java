package com.cooptest.gametest.mixin;

import com.cooptest.FallDapHandler;
import com.cooptest.gametest.FallDapInputAudit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FallDapHandler.class, remap = false)
abstract class AuditFallDapMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void tick(MinecraftServer server, CallbackInfo ci) { FallDapInputAudit.observe(server); }
    @Inject(method = "squashPlayer", at = @At("HEAD"))
    private static void before(ServerPlayer attacker, ServerPlayer victim, CallbackInfo ci) { FallDapInputAudit.beforeSquash(attacker, victim); }
    @Inject(method = "squashPlayer", at = @At("RETURN"))
    private static void after(ServerPlayer attacker, ServerPlayer victim, CallbackInfo ci) { FallDapInputAudit.afterSquash(attacker, victim); }
}
