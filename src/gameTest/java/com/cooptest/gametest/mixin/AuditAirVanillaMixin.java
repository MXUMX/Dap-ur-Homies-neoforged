package com.cooptest.gametest.mixin;

import com.cooptest.gametest.AirInputAudit;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class AuditAirVanillaMixin {
    @Shadow public ServerPlayer player;
    @Inject(method = "handlePlayerCommand", at = @At("HEAD"))
    private void before(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        if (packet.getAction() == ServerboundPlayerCommandPacket.Action.START_FALL_FLYING) AirInputAudit.vanillaCommand(player, "before");
    }
    @Inject(method = "handlePlayerCommand", at = @At("RETURN"))
    private void after(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        if (packet.getAction() == ServerboundPlayerCommandPacket.Action.START_FALL_FLYING) AirInputAudit.vanillaCommand(player, "after");
    }
}
