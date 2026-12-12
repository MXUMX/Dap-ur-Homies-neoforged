package com.cooptest.gametest.mixin;

import com.cooptest.gametest.SpinPoundInputAudit;
import com.cooptest.platform.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerPlayNetworking.class, remap = false)
abstract class AuditSpinPacketMixin {
    @Inject(method = "send", at = @At("HEAD"))
    private static void packet(ServerPlayer player, CustomPacketPayload payload, CallbackInfo callback) {
        if (player != null) SpinPoundInputAudit.serverPacket(player, payload);
    }
}
