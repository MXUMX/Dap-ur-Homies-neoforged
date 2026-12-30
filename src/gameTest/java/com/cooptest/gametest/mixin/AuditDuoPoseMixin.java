package com.cooptest.gametest.mixin;
import com.cooptest.DuoPoseHandler;
import com.cooptest.gametest.DuoPoseInputAudit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=DuoPoseHandler.class,remap=false)
abstract class AuditDuoPoseMixin {
    @Inject(method="onDapEnded",at=@At("RETURN"))private static void window(ServerPlayer a,ServerPlayer b,CallbackInfo ci){DuoPoseInputAudit.window(a,b);}
    @Inject(method="onFHold",at=@At("HEAD"))private static void held(ServerPlayer p,boolean down,CallbackInfo ci){DuoPoseInputAudit.held(p,down);}
    @Inject(method="startDuoPose",at=@At("RETURN"))private static void start(MinecraftServer s,ServerPlayer a,ServerPlayer b,long now,CallbackInfo ci){DuoPoseInputAudit.started(a,b);}
    @Inject(method="tickSession",at=@At("HEAD"))private static void stage(@Coerce Object session,MinecraftServer server,long now,CallbackInfo ci){DuoPoseInputAudit.tickSession(session);}
    @Inject(method="endDuoPose",at=@At("RETURN"))private static void end(MinecraftServer server,@Coerce Object session,ServerPlayer a,ServerPlayer b,CallbackInfo ci){DuoPoseInputAudit.ended(session);}
}
