package com.cooptest.gametest.mixin;

import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.gametest.SpinPoundInputAudit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CoopAnimationHandler.class, remap = false)
abstract class AuditSpinAnimationMixin {
    @Inject(method = "setAnimStateFromNetwork", at = @At("RETURN"))
    private static void animation(Player player, int ordinal, CallbackInfo callback) { SpinPoundInputAudit.animation(player, "animation-" + ordinal); }
    @Inject(method = "updatePlayerAnimation(Lnet/minecraft/world/entity/player/Player;Lcom/cooptest/PoseState;Z)V", at = @At("RETURN"))
    private static void pose(Player player, PoseState state, boolean send, CallbackInfo callback) { SpinPoundInputAudit.animation(player, "pose-" + state.name()); }
}
