package com.cooptest.client.render;

import com.cooptest.client.CoopClientSettings;
import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.CoopImpactRenderType;
import com.cooptest.client.PlayerPoseSnapshot;
import com.google.common.reflect.TypeToken;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

public final class EntitySnapshots {
    public static void register(RegisterRenderStateModifiersEvent event) {
        // NeoForge resets extension data after vanilla extraction, before these modifiers.
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() {},
                (entity, state) -> state.setRenderData(CoopImpactRenderType.FRAME_KEY,
                        CoopClientSettings.get().impactFramesEnabled && CoopImpactHandler.playing
                                ? CoopImpactHandler.currentFrameType : null));
        event.registerAvatarEntityModifier(new net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier() {
            @Override public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (avatar instanceof Player player) state.setRenderData(PlayerPoseSnapshot.KEY, PlayerPoseSnapshot.capture(player));
            }
        });
    }
    private EntitySnapshots() {}
}
