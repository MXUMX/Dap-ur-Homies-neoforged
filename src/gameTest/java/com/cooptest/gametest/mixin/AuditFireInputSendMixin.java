package com.cooptest.gametest.mixin;

import com.cooptest.ChargedDapHandler;
import com.cooptest.gametest.FireDapInputAudit;
import com.cooptest.platform.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPlayNetworking.class, remap = false)
abstract class AuditFireInputSendMixin {
    @Inject(method = "send", at = @At("HEAD"))
    private static void send(CustomPacketPayload payload, CallbackInfo callback) {
        if (payload instanceof ChargedDapHandler.FireDapJPressPayload) FireDapInputAudit.recordSend();
    }
}
