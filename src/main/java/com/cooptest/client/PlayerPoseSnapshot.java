package com.cooptest.client;

import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

public record PlayerPoseSnapshot(UUID id, boolean swinging, boolean usingItem, boolean onGround,
                                 boolean passenger, boolean playerVehicle, float holderYaw, boolean spearFlying,
                                 com.cooptest.PoseState pose, boolean thrown, boolean localFirstPerson,
                                 boolean handRaised, float throwCharge, float pushProgress,
                                 float catcherProgress, float caughtProgress, float dapCharge, float fireLevel,
                                 CoopAnimationHandler.AnimState animation) {
    private static final java.util.Map<UUID, Float> LOCKED_YAW = new java.util.HashMap<>();
    public static final ContextKey<PlayerPoseSnapshot> KEY = new ContextKey<>(
            Identifier.fromNamespaceAndPath("coopmoves", "player_pose"));

    public static PlayerPoseSnapshot capture(net.minecraft.world.entity.player.Player player) {
        UUID id = player.getUUID();
        var client = net.minecraft.client.Minecraft.getInstance();
        float holderYaw = player.getYRot();
        var pose = com.cooptest.PoseNetworking.poseStates.getOrDefault(id, com.cooptest.PoseState.NONE);
        boolean spearFlying = SpearStrikeClientHandler.isFlying(player.getId())
                || client.player == player && SpearStrikeClientHandler.isSteering();
        if (!spearFlying && pose == com.cooptest.PoseState.GRABBED) {
            if (player.getVehicle() instanceof net.minecraft.world.entity.player.Player holder) {
                holderYaw = holder.getYRot();
                LOCKED_YAW.put(id, holderYaw);
            } else holderYaw = LOCKED_YAW.computeIfAbsent(id, ignored -> player.getYRot());
        } else LOCKED_YAW.remove(id);
        return new PlayerPoseSnapshot(id, com.cooptest.platform.EntityActions.swinging(player), player.isUsingItem(), player.onGround(),
                player.isPassenger(), player.getVehicle() instanceof net.minecraft.world.entity.player.Player,
                holderYaw, spearFlying, pose,
                com.cooptest.GrabMechanic.isPlayerThrown(id), client.player == player && client.options.getCameraType().isFirstPerson(),
                com.cooptest.HighFiveHandler.hasHandRaised(id), com.cooptest.GrabInputHandler.getThrowChargeProgress(),
                PushClientHandler.getPushAnimProgress(id), CatchClientHandler.getCatcherAnimProgress(id),
                CatchClientHandler.getCaughtAnimProgress(id), ChargedDapClientHandler.getPlayerChargePercent(id),
                ChargedDapClientHandler.getPlayerFireLevel(id), CoopAnimationHandler.getAnimState(id));
    }

    public static void clear() { LOCKED_YAW.clear(); }
}
