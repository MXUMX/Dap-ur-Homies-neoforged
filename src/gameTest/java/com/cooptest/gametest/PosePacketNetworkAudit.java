package com.cooptest.gametest;

import com.cooptest.ArmPoseTracker;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientPlayNetworking;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** Raw C2S rejection followed by positive relay controls across the two socket clients. */
final class PosePacketNetworkAudit {
    private static final Set<String> STATES = Set.of("pose_clean", "pose_roundtrip", "pose_cancelled");

    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("pose_roundtrip") ? 2 : 10; }
    static boolean command(Minecraft client, String action, UUID a, UUID b) {
        UUID id = client.player.getUUID();
        switch (action) {
            case "pose_bad_requests" -> {
                ClientPlayNetworking.send(new PoseNetworking.PoseSyncPayload(b, PoseState.GRAB_READY.ordinal()));
                ClientPlayNetworking.send(new PoseNetworking.ChargeSyncPayload(b, .5f));
                ClientPlayNetworking.send(new PoseNetworking.ThrowAnimPayload(b));
                ClientPlayNetworking.send(new PoseNetworking.AnimStateSyncPayload(b, CoopAnimationHandler.AnimState.SHIELD.ordinal()));
                ClientPlayNetworking.send(new PoseNetworking.PoseSyncPayload(id, -1));
                ClientPlayNetworking.send(new PoseNetworking.AnimStateSyncPayload(id, Integer.MAX_VALUE));
                ClientPlayNetworking.send(new PoseNetworking.ChargeSyncPayload(id, Float.NaN));
                ClientPlayNetworking.send(new PoseNetworking.ChargeSyncPayload(id, -2f));
            }
            case "pose_valid_requests" -> {
                PoseNetworking.sendPoseToServer(id, PoseState.GRAB_READY);
                PoseNetworking.sendChargeProgress(id, .5f);
                ArmPoseTracker.throwAnimationStart.put(id, System.currentTimeMillis());
                PoseNetworking.sendThrowAnimation(id);
                PoseNetworking.sendAnimState(id, CoopAnimationHandler.AnimState.GRAB_READY.ordinal());
            }
            case "pose_cancel_request" -> {
                PoseNetworking.sendPoseToServer(id, PoseState.NONE);
                PoseNetworking.sendChargeProgress(id, -1f);
                CoopAnimationHandler.syncAnimState(id, CoopAnimationHandler.AnimState.NONE);
            }
            default -> { return false; }
        }
        return true;
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        boolean none = CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE;
        boolean poseNone = PoseNetworking.poseStates.getOrDefault(a, PoseState.NONE) == PoseState.NONE
            && PoseNetworking.poseStates.getOrDefault(b, PoseState.NONE) == PoseState.NONE;
        return switch (action) {
            case "pose_clean" -> none && poseNone && !FirstPersonAnimationTest.isActive()
                && !PoseNetworking.chargeProgress.containsKey(a) && !PoseNetworking.chargeProgress.containsKey(b);
            case "pose_roundtrip" -> PoseNetworking.poseStates.get(a) == PoseState.GRAB_READY
                && Set.of(CoopAnimationHandler.AnimState.GRAB_READY, CoopAnimationHandler.AnimState.GRAB_READY_IDLE)
                    .contains(CoopAnimationHandler.getAnimState(a))
                && PoseNetworking.chargeProgress.getOrDefault(a, -1f) == .5f
                && (client.player.getUUID().equals(a) || ArmPoseTracker.throwAnimationStart.containsKey(a))
                && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE;
            case "pose_cancelled" -> none && poseNone && !FirstPersonAnimationTest.isActive()
                && PoseNetworking.chargeProgress.getOrDefault(a, -1f) == -1f && palStopped(client, a) && palStopped(client, b);
            default -> throw new IllegalArgumentException(action);
        };
    }
    static String detail(UUID a, UUID b) {
        return "pose=" + PoseNetworking.poseStates.get(a) + "/" + PoseNetworking.poseStates.get(b)
            + ", progress=" + PoseNetworking.chargeProgress.get(a) + "/" + PoseNetworking.chargeProgress.get(b)
            + ", anim=" + CoopAnimationHandler.getAnimState(a) + "/" + CoopAnimationHandler.getAnimState(b);
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        for (var id : new UUID[]{a, b}) PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(id));
        NetworkVerification.expect(server, 33, "pose_clean");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 33 -> {
                NetworkVerification.command(server, a, "pose_bad_requests");
                NetworkVerification.expect(server, 34, "pose_clean");
            }
            case 34 -> {
                for (var id : new UUID[]{a, b}) {
                    if (PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE) != PoseState.NONE
                            || PoseNetworking.chargeProgress.containsKey(id)) throw new AssertionError("Raw invalid C2S packets changed server state");
                }
                NetworkVerification.command(server, a, "pose_valid_requests");
                NetworkVerification.expect(server, 35, "pose_roundtrip");
            }
            case 35 -> {
                if (PoseNetworking.poseStates.get(a) != PoseState.GRAB_READY
                        || PoseNetworking.chargeProgress.getOrDefault(a, -1f) != .5f) throw new AssertionError("Legitimate own pose/progress missing on server");
                NetworkVerification.command(server, a, "pose_cancel_request");
                NetworkVerification.expect(server, 36, "pose_cancelled");
            }
            case 36 -> {
                if (PoseNetworking.poseStates.getOrDefault(a, PoseState.NONE) != PoseState.NONE) throw new AssertionError("Legitimate pose cancellation missing on server");
                System.out.println("[Network Audit] Pose sender ownership, malformed input rejection and legitimate visual relay reached both clients");
                QteNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Pose packet phase " + phase);
        }
    }
    private static boolean palStopped(Minecraft client, UUID id) {
        var player = client.level.getPlayerByUUID(id);
        if (player == null) return false;
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        return controller == null || !controller.isActive();
    }
    private PosePacketNetworkAudit() {}
}
