package com.cooptest.mixin.client;

import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.PlayerPoseSnapshot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class PlayerEntityRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void rotateGrabbedPlayer(AvatarRenderState state, PoseStack matrices, float bodyRot, float scale, CallbackInfo ci) {
        var snapshot = com.cooptest.platform.RenderData.get(state, PlayerPoseSnapshot.KEY);
        if (snapshot == null || snapshot.pose() != PoseState.GRABBED && !snapshot.spearFlying()) return;
        var animation = snapshot.animation();
        if (!snapshot.spearFlying() && (animation == CoopAnimationHandler.AnimState.SPIN || animation == CoopAnimationHandler.AnimState.GROUND_POUND_DIVE)) return;
        matrices.mulPose(Axis.YP.rotationDegrees(bodyRot - snapshot.holderYaw()));
        matrices.translate(0, .9, 0);
        matrices.mulPose(Axis.XP.rotationDegrees(90));
        matrices.translate(0, -.9, 0);
    }
}
