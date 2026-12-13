package com.cooptest.gametest.mixin;

import com.cooptest.ChargedDapHandler;
import com.cooptest.gametest.HeavenInputAudit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChargedDapHandler.class, remap = false)
abstract class AuditHeavenMixin {
    @Inject(method = "onChargeRelease", at = @At("HEAD"))
    private static void release(ServerPlayer player, CallbackInfo ci) { HeavenInputAudit.observeRelease(player); }
    @Inject(method = "startHeavenDap", at = @At("HEAD"))
    private static void entry(ServerPlayer a, ServerPlayer b, Vec3 midpoint, ServerLevel world, CallbackInfo ci) {
        HeavenInputAudit.beforeHeaven(a, b, midpoint);
    }
}
