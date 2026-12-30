package com.cooptest.gametest.mixin;

import com.cooptest.PactHandler;
import com.cooptest.gametest.PactInputAudit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PactHandler.class,remap=false)
abstract class AuditPactMixin {
    @Inject(method="onHandshakeCounted",at=@At("RETURN"))
    private static void counted(ServerPlayer a,ServerPlayer b,CallbackInfo callback){PactInputAudit.counted(a,b);}
    @Inject(method="onHandshakeStart",at=@At("RETURN"))
    private static void handshake(ServerPlayer a,ServerPlayer b,CallbackInfo callback){PactInputAudit.handshake(a,b);}
    @Inject(method="sealPact",at=@At("RETURN"))
    private static void sealed(MinecraftServer server,ServerLevel world,Vec3 mid,ServerPlayer a,ServerPlayer b,CallbackInfo callback){PactInputAudit.sealed(a,b);}
    @Inject(method="declareBroken",at=@At("RETURN"))
    private static void declared(ServerPlayer a,ServerPlayer b,CallbackInfo callback){PactInputAudit.declared(a,b);}
}
