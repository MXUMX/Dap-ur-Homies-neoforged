package com.cooptest.gametest.mixin;

import com.cooptest.gametest.FireDapInputAudit;
import com.cooptest.platform.ClientInputs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Opt-in native input-poll hook, entirely excluded from release JARs. */
@Mixin(value = ClientInputs.class, remap = false)
abstract class AuditDapInputMixin {
    @Inject(method = "keyDown", at = @At("HEAD"), cancellable = true)
    private static void dapInput(int key, CallbackInfoReturnable<Boolean> callback) {
        Boolean value = FireDapInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.ReadyHugInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.GrabInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.DapComboInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.SitInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.SikeInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.MahitoInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.BlackFlashInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.BrosInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.PactInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.LegendaryInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.DuoPoseInputAudit.rawKeyOverride(key);
        if (value == null) value = com.cooptest.gametest.TodoInputAudit.rawKeyOverride(key);
        if (value != null) callback.setReturnValue(value);
    }
    @Inject(method = "mouseDown", at = @At("HEAD"), cancellable = true)
    private static void grabMouseInput(int button, CallbackInfoReturnable<Boolean> callback) {
        Boolean value = com.cooptest.gametest.GrabInputAudit.rawMouseOverride(button);
        if (value == null) value = com.cooptest.gametest.TodoInputAudit.mouseOverride(button);
        if (value == null) value = com.cooptest.gametest.SpinPoundInputAudit.mouseOverride(button);
        if (value == null) value = com.cooptest.gametest.ClapInputAudit.rawMouseOverride(button);
        if (value == null) value = com.cooptest.gametest.ShieldInputAudit.mouseOverride(button);
        if (value == null) value = com.cooptest.gametest.AirInputAudit.mouseOverride(button);
        if (value == null) value = com.cooptest.gametest.SpearInputAudit.mouseOverride(button);
        if (value != null) callback.setReturnValue(value);
    }
}
