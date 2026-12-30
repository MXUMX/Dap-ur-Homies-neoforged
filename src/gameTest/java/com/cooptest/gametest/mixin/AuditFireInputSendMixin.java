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
    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private static void send(CustomPacketPayload payload, CallbackInfo callback) {
        if (com.cooptest.gametest.SpinPoundInputAudit.defer(payload)) { callback.cancel(); return; }
        com.cooptest.gametest.SpinPoundInputAudit.sent(payload);
        com.cooptest.gametest.DapComboInputAudit.sent(payload);
        com.cooptest.gametest.SitInputAudit.sent(payload);
        com.cooptest.gametest.AirInputAudit.sent(payload);
        com.cooptest.gametest.SpearInputAudit.sent(payload);
        com.cooptest.gametest.SikeInputAudit.sent(payload);
        com.cooptest.gametest.MahitoInputAudit.sent(payload);
        com.cooptest.gametest.BlackFlashInputAudit.sent(payload);
        com.cooptest.gametest.BrosInputAudit.sent(payload);
        com.cooptest.gametest.PactInputAudit.sent(payload);
        com.cooptest.gametest.LegendaryInputAudit.sent(payload);
        com.cooptest.gametest.DuoPoseInputAudit.sent(payload);
        com.cooptest.gametest.TodoInputAudit.sent(payload);
        if (payload instanceof com.cooptest.MarioJumpHandler.MarioJumpRequestPayload) com.cooptest.gametest.MarioInputAudit.recordSend();
        if (payload instanceof ChargedDapHandler.FireDapJPressPayload) FireDapInputAudit.recordSend();
        if (payload instanceof com.cooptest.PoseNetworking.AnimStateSyncPayload animation)
            com.cooptest.gametest.HighFiveInputAudit.recordAnimationSend(animation.playerId(), animation.animStateOrdinal());
        if (payload instanceof com.cooptest.HighFiveHandler.ComboRequestPayload)
            com.cooptest.gametest.HighFiveInputAudit.observe("c2s-combo", "request");
        if (payload instanceof com.cooptest.HighFiveHandler.HighFiveRequestPayload) {
            com.cooptest.gametest.HighFiveInputAudit.observe("c2s-highfive", "request");
            com.cooptest.gametest.ReadyFiveInputAudit.observe("c2s-H", "request");
        }
    }
}
