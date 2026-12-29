package com.cooptest.gametest.mixin;

import com.cooptest.blackflash.BlackFlashTodo;
import com.cooptest.gametest.TodoInputAudit;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BlackFlashTodo.class,remap=false)
abstract class AuditTodoServerMixin {
    @Inject(method="onSwap",at=@At("HEAD"))
    private static void before(ServerPlayer player,Entity target,boolean airborne,Vec3 velocity,CallbackInfoReturnable<Boolean> callback){TodoInputAudit.swap(player,target,airborne,velocity,null);}
    @Inject(method="onSwap",at=@At("RETURN"))
    private static void after(ServerPlayer player,Entity target,boolean airborne,Vec3 velocity,CallbackInfoReturnable<Boolean> callback){TodoInputAudit.swap(player,target,airborne,velocity,callback.getReturnValue());}
    @Inject(method="startKick",at=@At("HEAD"))
    private static void kick(ServerPlayer player,LivingEntity target,UUID partner,CallbackInfo callback){TodoInputAudit.kick(player,target,partner);}
}
