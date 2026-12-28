package com.cooptest.gametest.mixin;

import com.cooptest.gametest.KickInputAudit;
import com.cooptest.platform.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ClientPlayNetworking.class, remap = false)
abstract class AuditKickReceiverMixin {
    @ModifyVariable(method = "registerGlobalReceiver", at = @At("HEAD"), argsOnly = true, index = 1)
    private static <T extends CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> observe(
            ClientPlayNetworking.PlayPayloadHandler<T> handler, CustomPacketPayload.Type<T> type,
            ClientPlayNetworking.PlayPayloadHandler<T> original) {
        return KickInputAudit.observeReceiver(type, handler);
    }
}
