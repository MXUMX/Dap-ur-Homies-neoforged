package com.cooptest.gametest.mixin;

import com.cooptest.gametest.MahitoInputAudit;
import com.cooptest.platform.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerPlayNetworking.class, remap = false)
abstract class AuditMahitoPacketMixin {
    @Inject(method = "send", at = @At("HEAD"))
    private static void sent(ServerPlayer recipient, CustomPacketPayload packet, CallbackInfo callback) {
        MahitoInputAudit.serverSent(recipient, packet);
    }
}
