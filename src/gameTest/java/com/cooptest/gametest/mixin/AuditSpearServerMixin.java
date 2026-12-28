package com.cooptest.gametest.mixin;

import com.cooptest.SpearStrikeHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.gametest.SpearInputAudit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpearStrikeHandler.class, remap = false)
abstract class AuditSpearServerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void beforeTick(MinecraftServer server, CallbackInfo ci) { SpearInputAudit.beforeSpearTick(server); }
    @Inject(method = {"strike", "missile"}, at = @At("RETURN"))
    private static void afterStrike(ServerPlayer player, @Coerce Object state, CoopMovesConfig config, CallbackInfo ci) { SpearInputAudit.afterStrike(player, state); }
    @Inject(method = "pickTarget", at = @At("RETURN"))
    private static void selected(ServerLevel level, ServerPlayer player, @Coerce Object state, CoopMovesConfig config, CallbackInfoReturnable<LivingEntity> ci) {
        SpearInputAudit.selected(ci.getReturnValue()); SpearInputAudit.targetSearch(player, state, ci.getReturnValue());
    }
    @Inject(method = "acquire", at = @At("RETURN"))
    private static void acquired(CallbackInfoReturnable<LivingEntity> ci) { SpearInputAudit.selected(ci.getReturnValue()); }
}
