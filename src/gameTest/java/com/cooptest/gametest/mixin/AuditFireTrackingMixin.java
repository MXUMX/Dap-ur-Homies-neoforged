package com.cooptest.gametest.mixin;

import com.cooptest.gametest.FireInputObservations;
import com.cooptest.gametest.FireDapInputAudit;
import com.cooptest.gametest.HighFiveInputAudit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class AuditFireTrackingMixin {
    @Inject(method = "handleRemoveEntities", at = @At("HEAD"))
    private void remove(ClientboundRemoveEntitiesPacket packet, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if ((!FireDapInputAudit.enabled() && !HighFiveInputAudit.enabled() && !com.cooptest.gametest.ReadyHugInputAudit.enabled()
                && !com.cooptest.gametest.GrabInputAudit.enabled() && !com.cooptest.gametest.ReadyFiveInputAudit.enabled()
                && !com.cooptest.gametest.AirInputAudit.enabled())
                || !client.isSameThread() || client.level == null) return;
        for (int id : ((AuditRemovedEntitiesAccessor)(Object)packet).coopmovesAudit$entityIds()) {
            if (client.level.getEntity(id) instanceof Player player) {
                FireDapInputAudit.recordTrackingLoss();
                HighFiveInputAudit.recordTrackingLoss();
                com.cooptest.gametest.ReadyHugInputAudit.recordTrackingLoss();
                com.cooptest.gametest.GrabInputAudit.recordTrackingLoss();
                com.cooptest.gametest.ReadyFiveInputAudit.recordTrackingLoss();
                com.cooptest.gametest.AirInputAudit.removedPeer(player);
                FireInputObservations.record("remove-player", player.getName().getString() + " id=" + id + " pos=" + player.position()
                    + ", viewer=" + (client.player == null ? "none" : client.player.position()));
            }
        }
    }
    @Inject(method = "handleAddEntity", at = @At("RETURN"))
    private void add(ClientboundAddEntityPacket packet, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if (!Boolean.getBoolean("coopmoves.fireDapInputAudit") || !client.isSameThread() || client.level == null) return;
        if (client.level.getEntity(packet.getId()) instanceof Player player)
            FireInputObservations.record("add-player", player.getName().getString() + " id=" + packet.getId() + " pos=" + player.position());
    }
    @Inject(method = "handleRespawn", at = @At("HEAD"))
    private void respawn(ClientboundRespawnPacket packet, CallbackInfo callback) {
        if (Minecraft.getInstance().isSameThread()) FireInputObservations.record("client-respawn", "received");
    }
}
