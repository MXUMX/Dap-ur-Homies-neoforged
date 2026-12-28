package com.cooptest.gametest.mixin;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.gametest.SpinPoundInputAudit;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PoseNetworking.class, remap = false)
abstract class AuditSpinPoseMixin {
    @Inject(method = "broadcastAnimState", at = @At("HEAD"))
    private static void animation(ServerPlayer player, int ordinal, CallbackInfo callback) { SpinPoundInputAudit.broadcast(player, "animation", ordinal); }
    @Inject(method = "broadcastPoseChange", at = @At("HEAD"))
    private static void pose(MinecraftServer server, UUID id, PoseState state, CallbackInfo callback) {
        var player = server.getPlayerList().getPlayer(id);
        if (player != null) SpinPoundInputAudit.broadcast(player, "pose", state.ordinal());
    }
}
