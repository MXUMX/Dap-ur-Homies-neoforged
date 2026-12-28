package com.cooptest.gametest.mixin;

import com.cooptest.client.SpearStrikeClientHandler;
import com.cooptest.gametest.SpearInputAudit;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpearStrikeClientHandler.class, remap = false)
abstract class AuditSpearClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private static void after(Minecraft client, CallbackInfo ci) { SpearInputAudit.steered(client); }
}
