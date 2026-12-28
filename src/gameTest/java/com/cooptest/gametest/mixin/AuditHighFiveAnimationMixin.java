package com.cooptest.gametest.mixin;

import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.gametest.HighFiveInputAudit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CoopAnimationHandler.class, remap = false)
abstract class AuditHighFiveAnimationMixin {
    @Inject(method = {"playHighFiveStart", "playHighFiveEnd", "playHighFiveHit", "playHighFiveSike"}, at = @At("HEAD"))
    private static void beginDedicated(Player player, CallbackInfo callback) {
        HighFiveInputAudit.beginDedicatedAnimation();
    }
    @Inject(method = {"playHighFiveStart", "playHighFiveEnd", "playHighFiveHit", "playHighFiveSike"}, at = @At("RETURN"))
    private static void endDedicated(Player player, CallbackInfo callback) {
        HighFiveInputAudit.endDedicatedAnimation();
    }
    @Inject(method = "applyAnimStateFromNetwork", at = @At("HEAD"))
    private static void received(Player player, int ordinal, CallbackInfo callback) {
        HighFiveInputAudit.observe("s2c-animation", player.getName().getString() + " ordinal=" + ordinal);
    }
    @Inject(method = "playHighFiveHit", at = @At("RETURN"))
    private static void dedicatedHit(Player player, CallbackInfo callback) {
        HighFiveInputAudit.observe("dedicated-hit", player.getName().getString() + " state=" + CoopAnimationHandler.getAnimState(player.getUUID()));
    }
}
