package com.cooptest.gametest.mixin;

import com.cooptest.ClapHandler;
import com.cooptest.gametest.ClapInputAudit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClapHandler.class, remap = false)
abstract class AuditClapServerMixin {
    @Inject(method = "playEffects", at = @At("RETURN"))
    private static void effect(@Coerce Object handle, CallbackInfo callback) { ClapInputAudit.effectPlayed(handle); }
    @Inject(method = "getAimedEntity", at = @At("RETURN"))
    private static void aimed(ServerPlayer player, double range, CallbackInfoReturnable<Entity> callback) {
        ClapInputAudit.aimed(player, callback.getReturnValue());
        com.cooptest.gametest.TodoInputAudit.aimed(player, callback.getReturnValue());
    }
}
