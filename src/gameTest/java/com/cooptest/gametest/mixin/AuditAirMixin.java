package com.cooptest.gametest.mixin;

import com.cooptest.GrabMechanic;
import com.cooptest.gametest.AirInputAudit;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GrabMechanic.class, remap = false)
abstract class AuditAirMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void before(MinecraftServer s, CallbackInfo ci) { AirInputAudit.beforeTick(s); }
    @Inject(method = "tick", at = @At("RETURN"))
    private static void after(MinecraftServer s, CallbackInfo ci) { AirInputAudit.afterTick(s); }
    @Inject(method = "requestElytraBoost", at = @At("HEAD"))
    private static void boost(UUID id, CallbackInfo ci) { AirInputAudit.boostRequest(id); }
}
