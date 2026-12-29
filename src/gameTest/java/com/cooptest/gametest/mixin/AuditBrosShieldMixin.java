package com.cooptest.gametest.mixin;

import com.cooptest.bros.BrosShield;
import com.cooptest.gametest.BrosShieldInputAudit;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BrosShield.class,remap=false)
abstract class AuditBrosShieldMixin {
    @Inject(method="remember",at=@At("RETURN"))
    private static void memory(UUID id,float fraction,CallbackInfo callback){BrosShieldInputAudit.memory(id,fraction);}
    @Inject(method="remembered",at=@At("RETURN"))
    private static void remembered(UUID id,CallbackInfoReturnable<Float> callback){BrosShieldInputAudit.remembered(id,callback.getReturnValue());}
    @Inject(method="onShatter",at=@At("HEAD"))
    private static void before(@Coerce Object session,boolean penalty,CallbackInfo callback){BrosShieldInputAudit.shattered(session,penalty,true);}
    @Inject(method="onShatter",at=@At("RETURN"))
    private static void after(@Coerce Object session,boolean penalty,CallbackInfo callback){BrosShieldInputAudit.shattered(session,penalty,false);}
}
