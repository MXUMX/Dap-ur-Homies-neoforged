package com.cooptest.gametest.mixin;

import com.cooptest.gametest.PactInputAudit;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class AuditPactChatMixin {
    @Inject(method="handleSystemChat",at=@At("TAIL"))
    private void received(ClientboundSystemChatPacket packet,CallbackInfo callback){PactInputAudit.message(packet.content().getString(),packet.overlay());}
}
