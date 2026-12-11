package com.cooptest.gametest.mixin;

import com.cooptest.gametest.ClapInputAudit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.cooptest.ClapHandler$ScheduledEffect", remap = false)
abstract class AuditClapEffectMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void constructed(ServerLevel world, Vec3 tip, boolean sync, int tier, int delay, ServerPlayer player, CallbackInfo callback) {
        ClapInputAudit.scheduled(this, player, sync, tier, delay);
    }
}
