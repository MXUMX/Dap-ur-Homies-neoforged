package com.cooptest.gametest.mixin;

import com.cooptest.gametest.ClapInputAudit;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class AuditClapAnimalMixin {
    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void removed(Entity.RemovalReason reason, CallbackInfo callback) {
        ClapInputAudit.animalRemoved((Entity)(Object)this, reason);
    }
}
