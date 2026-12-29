package com.cooptest.gametest.mixin;

import com.cooptest.bros.BrosHandler;
import com.cooptest.gametest.BrosShieldInputAudit;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BrosHandler.class,remap=false)
abstract class AuditBrosStartMixin {
    @Inject(method="start",at=@At("RETURN"))
    private static void started(LivingEntity a,LivingEntity b,CallbackInfo callback){BrosShieldInputAudit.started(a,b);}
}
