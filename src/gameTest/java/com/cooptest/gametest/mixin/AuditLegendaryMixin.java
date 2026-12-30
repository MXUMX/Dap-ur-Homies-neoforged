package com.cooptest.gametest.mixin;
import com.cooptest.ChargedDapHandler;
import com.cooptest.gametest.LegendaryInputAudit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ChargedDapHandler.class,remap=false)
abstract class AuditLegendaryMixin {
    @Inject(method="executeTier4Legendary",at=@At("HEAD"))
    private static void entered(ServerLevel world,Vec3 pos,ServerPlayer a,ServerPlayer b,boolean perfect,boolean both,double sa,double sb,CallbackInfo callback){LegendaryInputAudit.entry(a,b,perfect,both,sa,sb);}
}
