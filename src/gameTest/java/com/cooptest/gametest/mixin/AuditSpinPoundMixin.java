package com.cooptest.gametest.mixin;

import com.cooptest.SpinHandler;
import com.cooptest.gametest.SpinPoundInputAudit;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpinHandler.class, remap = false)
abstract class AuditSpinPoundMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void before(MinecraftServer server, CallbackInfo callback) { SpinPoundInputAudit.beforeSpin(server); }
    @Inject(method = "tick", at = @At("RETURN"))
    private static void after(MinecraftServer server, CallbackInfo callback) { SpinPoundInputAudit.afterSpin(server); }
}
