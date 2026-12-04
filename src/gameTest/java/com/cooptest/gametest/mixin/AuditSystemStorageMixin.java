package com.cooptest.gametest.mixin;

import net.minecraft.SystemReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opt-in audit-only workaround for a host OS mount-enumeration stall. */
@Mixin(SystemReport.class)
abstract class AuditSystemStorageMixin {
    @Inject(method = "putStorage", at = @At("HEAD"), cancellable = true)
    private void coopmoves$skipMountEnumeration(CallbackInfo callback) {
        if (!Boolean.getBoolean("coopmoves.auditLocalStorageProbe")) return;
        ((SystemReport)(Object)this).setDetail("Audit storage diagnostics", "Skipped global mount enumeration in isolated test runtime");
        System.out.println("[Audit Runtime] Skipped global storage diagnostics; test-only opt-in");
        callback.cancel();
    }
}
