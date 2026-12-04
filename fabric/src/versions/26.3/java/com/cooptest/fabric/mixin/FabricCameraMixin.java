package com.cooptest.fabric.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class FabricCameraMixin {
    @Shadow public abstract net.minecraft.world.entity.Entity entity();
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void coopmoves$cameraEffects(CameraRenderState state, DeltaTracker delta, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        float mirror = client.options.getCameraType().isMirrored() ? -1 : 1;
        float baseYaw = state.yRot, basePitch = state.xRot;
        float yaw = baseYaw, pitch = basePitch, roll = 0;
        if (entity() == client.player) {
            yaw += com.cooptest.client.HuddleFreeLook.yawOffset();
            pitch += com.cooptest.client.HuddleFreeLook.pitchOffset();
        }
        if (com.cooptest.client.CoopCameraShakeHandler.isActive()) {
            yaw += com.cooptest.client.CoopCameraShakeHandler.yawOffset;
            pitch += mirror * com.cooptest.client.CoopCameraShakeHandler.pitchOffset;
            roll += mirror * com.cooptest.client.CoopCameraShakeHandler.rollOffset;
        }
        roll -= mirror * com.cooptest.meme.SpinYeetClientHandler.getCameraRoll();
        if (yaw == baseYaw && pitch == basePitch && roll == 0) return;
        state.yRot = yaw;
        state.xRot = pitch;
        state.orientation.rotationYXZ((float)Math.PI - yaw * ((float)Math.PI / 180), -pitch * ((float)Math.PI / 180), roll * ((float)Math.PI / 180));
        state.viewRotationMatrix.rotation(state.orientation).transpose();
    }
}
