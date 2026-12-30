package com.cooptest.gametest.mixin;

import com.cooptest.ChargedDapHandler;
import com.cooptest.gametest.DuoPoseInputAudit;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ChargedDapHandler.class,remap=false)
abstract class AuditDuoDapReleaseMixin {
    @Inject(method="onChargeRelease",at=@At("HEAD"))
    private static void beforeRelease(ServerPlayer player,CallbackInfo ci){DuoPoseInputAudit.releaseReceipt("before",player);}
    @Inject(method="onChargeRelease",at=@At("RETURN"))
    private static void afterRelease(ServerPlayer player,CallbackInfo ci){DuoPoseInputAudit.releaseReceipt("after",player);}
    @Inject(method="executeDap",at=@At("HEAD"))
    private static void paired(ServerPlayer a,ServerPlayer b,float chargeA,float chargeB,float fireA,float fireB,float sync,long releaseA,long releaseB,CallbackInfo ci){
        DuoPoseInputAudit.paired(chargeA,chargeB,fireA,fireB,releaseA,releaseB);
    }
}
