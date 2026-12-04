package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.GrabInputHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.highfive.ReadyPushHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Seeded push readiness, native bound G completion, then bound R/G grab-ready rejection and recovery. */
final class ReadyChargeNetworkAudit {
    private static final Set<String> STATES = Set.of("ready_push", "ready_charge", "ready_guarded", "ready_waiting",
        "ready_hit", "ready_recovered", "ready_grab", "ready_rejected", "ready_grab_released");
    private static long chargeWindow, releaseWindow;
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("ready_recovered") ? 50 : 10; }
    static boolean command(Minecraft client, String action) {
        if (action.equals("ready_r_down") || action.equals("ready_r_up")) {
            try { var field = GrabInputHandler.class.getDeclaredField("grabKey"); field.setAccessible(true);
                ((KeyMapping)field.get(null)).setDown(action.equals("ready_r_down")); }
            catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
            return true;
        }
        if (!action.equals("ready_pose_probe")) return false;
        for (var pose : new PoseState[]{PoseState.GRAB_READY, PoseState.PUSH_IDLE})
            ClientPlayNetworking.send(new PoseNetworking.PoseSyncPayload(client.player.getUUID(), pose.ordinal()));
        return true;
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        if (action.equals("ready_grab") || action.equals("ready_rejected") || action.equals("ready_grab_released")) {
            boolean ready = pose(a) == PoseState.GRAB_READY && pose(b) == PoseState.GRAB_READY
                && animation(client, a).contains("grab_ready") && animation(client, b).contains("grab_ready")
                && !ChargedDapClientHandler.isLocalPlayerCharging();
            return ready && ChargedDapClientHandler.getChargedDapKey().isDown() == action.equals("ready_rejected");
        }
        if (action.equals("ready_push")) return pose(a) == PoseState.PUSH_IDLE && pose(b) == PoseState.NONE
            && animation(client, a).contains("push_") && !ChargedDapClientHandler.isLocalPlayerCharging();
        String chargedState = switch (action) {
            case "ready_charge", "ready_guarded" -> "charge_active";
            case "ready_waiting" -> "charge_waiting";
            case "ready_hit" -> "charge_result";
            case "ready_recovered" -> "charge_recovered";
            default -> throw new IllegalArgumentException(action);
        };
        return pose(a) == PoseState.NONE && pose(b) == PoseState.NONE
            && ChargedDapNetworkAudit.matches(client, chargedState, a, b);
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return ChargedDapNetworkAudit.detail(client, a, b) + ", pose=" + pose(a) + "/" + pose(b)
            + ", pal=" + animation(client, a) + "/" + animation(client, b);
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        var cfg = CoopMovesConfig.get(); chargeWindow = cfg.dapChargeWindowMs; releaseWindow = cfg.dapReleaseWindowMs;
        cfg.dapChargeWindowMs = 1_000_000; cfg.dapReleaseWindowMs = 5000;
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id);
            PlayerCleanupHandler.cleanup(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(Vec3.ZERO);
            player.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, id.equals(a) ? -90 : 90, 0);
            PoseNetworking.broadcastAnimState(player, CoopAnimationHandler.AnimState.NONE.ordinal());
            NetworkVerification.command(server, id, "charge_up"); NetworkVerification.command(server, id, "ready_r_up");
        }
        try {
            var arm = ReadyPushHandler.class.getDeclaredMethod("arm", ServerPlayer.class); arm.setAccessible(true);
            arm.invoke(null, server.getPlayerList().getPlayer(a));
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
        NetworkVerification.expect(server, 73, "ready_push");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 73 -> { commandBoth(server, a, b, "charge_hold"); NetworkVerification.expect(server, 74, "ready_charge"); }
            case 74 -> {
                assertCharging(server, a, b);
                if (ReadyPushHandler.isArmed(a)) throw new AssertionError("Push arming survived accepted charge");
                commandBoth(server, a, b, "ready_pose_probe"); NetworkVerification.expect(server, 75, "ready_guarded");
            }
            case 75 -> {
                assertCharging(server, a, b);
                long now = System.currentTimeMillis();
                ChargedDapHandler.chargeStartTime.put(a, now - 500_000); ChargedDapHandler.chargeStartTime.put(b, now - 500_000);
                NetworkVerification.command(server, a, "charge_up"); NetworkVerification.expect(server, 76, "ready_waiting");
            }
            case 76 -> { NetworkVerification.command(server, b, "charge_up"); NetworkVerification.expect(server, 77, "ready_hit"); }
            case 77 -> NetworkVerification.expect(server, 78, "ready_recovered");
            case 78 -> { commandBoth(server, a, b, "ready_r_down"); NetworkVerification.expect(server, 79, "ready_grab"); }
            case 79 -> {
                commandBoth(server, a, b, "ready_r_up"); commandBoth(server, a, b, "charge_hold");
                NetworkVerification.expect(server, 80, "ready_rejected");
            }
            case 80 -> {
                if (ChargedDapHandler.isCharging(a) || ChargedDapHandler.isCharging(b)
                        || pose(a) != PoseState.GRAB_READY || pose(b) != PoseState.GRAB_READY)
                    throw new AssertionError("Grab/catch-ready exclusion changed");
                commandBoth(server, a, b, "charge_up"); NetworkVerification.expect(server, 81, "ready_grab_released");
            }
            case 81 -> { commandBoth(server, a, b, "ready_r_down"); NetworkVerification.expect(server, 82, "ready_recovered"); }
            case 82 -> {
                commandBoth(server, a, b, "ready_r_up");
                var cfg = CoopMovesConfig.get(); cfg.dapChargeWindowMs = chargeWindow; cfg.dapReleaseWindowMs = releaseWindow;
                System.out.println("[Network Audit] Push-ready bound G handoff, late pose rejection, tier-1 recovery and bound R/G grab-ready rejection restored both clients");
                PerfectDapNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Ready-charge phase " + phase);
        }
    }
    private static void assertCharging(MinecraftServer server, UUID a, UUID b) {
        if (!ChargedDapHandler.isCharging(a) || !ChargedDapHandler.isCharging(b) || pose(a) != PoseState.NONE || pose(b) != PoseState.NONE)
            throw new AssertionError("Ready handoff retained a conflicting server pose");
    }
    private static void commandBoth(MinecraftServer server, UUID a, UUID b, String command) {
        for (var id : new UUID[]{a, b}) NetworkVerification.command(server, id, command);
    }
    private static PoseState pose(UUID id) { return PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE); }
    private static String animation(Minecraft client, UUID id) {
        var player = client.level.getPlayerByUUID(id);
        if (player == null) return "";
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        var instance = controller == null ? null : controller.getCurrentAnimationInstance();
        return controller != null && controller.isActive() && instance != null ? instance.getNameOrId() : "";
    }
    private ReadyChargeNetworkAudit() {}
}
