package com.cooptest.fabric.mixin;

import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.CoopImpactRenderType;
import com.cooptest.client.PlayerPoseSnapshot;
import com.cooptest.platform.RenderData;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class FabricEntitySnapshotMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void coopmoves$capture(Entity entity, float delta, CallbackInfoReturnable<EntityRenderState> callback) {
        var state = callback.getReturnValue();
        RenderData.set(state, CoopImpactRenderType.FRAME_KEY, entity instanceof LivingEntity
                && com.cooptest.client.CoopClientSettings.get().impactFramesEnabled && CoopImpactHandler.playing ? CoopImpactHandler.currentFrameType : null);
        RenderData.set(state, PlayerPoseSnapshot.KEY, entity instanceof Player player ? PlayerPoseSnapshot.capture(player) : null);
    }
}
