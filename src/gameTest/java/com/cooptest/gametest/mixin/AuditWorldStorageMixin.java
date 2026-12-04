package com.cooptest.gametest.mixin;

import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelStorageSource.LevelStorageAccess.class)
abstract class AuditWorldStorageMixin {
    @Unique private boolean coopmoves$reportedLocalSpace;

    @Inject(method = "estimateDiskSpace", at = @At("HEAD"), cancellable = true)
    private void coopmoves$localUsableSpace(CallbackInfoReturnable<Long> callback) {
        if (!Boolean.getBoolean("coopmoves.auditLocalStorageProbe")) return;
        long usable = ((LevelStorageSource.LevelStorageAccess)(Object)this).getLevelPath(LevelResource.ROOT).toFile().getUsableSpace();
        if (!coopmoves$reportedLocalSpace) {
            coopmoves$reportedLocalSpace = true;
            System.out.println("[Audit Runtime] World-local usable bytes=" + usable + "; original low-space guard retained");
        }
        callback.setReturnValue(usable);
    }
}
