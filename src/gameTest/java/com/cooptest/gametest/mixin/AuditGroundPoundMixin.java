package com.cooptest.gametest.mixin;

import com.cooptest.GroundPoundHandler;
import com.cooptest.gametest.SpinPoundInputAudit;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GroundPoundHandler.class, remap = false)
abstract class AuditGroundPoundMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void tick(MinecraftServer server, CallbackInfo callback) { SpinPoundInputAudit.beforePound(server); }
    @Inject(method = "broadcastDiveSync", at = @At("HEAD"))
    private static void dive(MinecraftServer server, UUID id, boolean active, CallbackInfo callback) { SpinPoundInputAudit.diveStarted(id, active); }
    @Inject(method = "executeImpact(Lnet/minecraft/server/level/ServerPlayer;DLjava/util/UUID;)V", at = @At("HEAD"))
    private static void before(ServerPlayer player, double height, UUID rider, CallbackInfo callback) { SpinPoundInputAudit.beforeImpact(player, height); }
    @Inject(method = "executeImpact(Lnet/minecraft/server/level/ServerPlayer;DLjava/util/UUID;)V", at = @At("RETURN"))
    private static void after(ServerPlayer player, double height, UUID rider, CallbackInfo callback) { SpinPoundInputAudit.afterImpact(player); }
}
