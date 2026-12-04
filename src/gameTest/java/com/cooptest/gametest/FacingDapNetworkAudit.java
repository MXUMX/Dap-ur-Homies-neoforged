package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.FacingDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.blackflash.BlackFlashConfig;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientPlayNetworking;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Real G entry and native impact delivery; charge clocks and the random Black Flash chance are controlled. */
final class FacingDapNetworkAudit {
    private static final Set<String> STATES = Set.of("facing_idle", "facing_charging", "facing_waiting", "facing_started",
        "facing_impact", "facing_recovered", "facing_cancelled", "facing_retained");
    private static long chargeWindow, releaseWindow, perfectWindow, impactBefore, retainUntil;
    private static double blackFlashChance, blackFlashZoneChance;
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("facing_recovered") ? 90 : 2; }
    static boolean command(String action) {
        if (!action.equals("facing_charge_probe")) return false;
        ClientPlayNetworking.send(new ChargedDapHandler.ChargeStartPayload());
        return true;
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        if (action.equals("facing_charging")) return ChargedDapNetworkAudit.matches(client, "charge_active", a, b);
        if (action.equals("facing_waiting")) return ChargedDapNetworkAudit.matches(client, "charge_waiting", a, b);
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        if (action.equals("facing_started") || action.equals("facing_impact")) {
            return frozen && !ChargedDapClientHandler.isLocalPlayerCharging()
                && (roles(client, a, b) || roles(client, b, a))
                && FirstPersonAnimationTest.isActive()
                && (!action.equals("facing_impact") || impactTime() > impactBefore);
        }
        if (action.equals("facing_cancelled") || action.equals("facing_retained")) {
            boolean matched = !frozen && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.SHIELD
                && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.SHIELD;
            if (matched && action.equals("facing_cancelled")) retainUntil = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(4300);
            return matched && (action.equals("facing_cancelled") || System.nanoTime() >= retainUntil);
        }
        boolean idle = !frozen && !ChargedDapClientHandler.isLocalPlayerCharging() && !ChargedDapClientHandler.getChargedDapKey().isDown()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE
            && !FirstPersonAnimationTest.isActive() && animation(client, a).isEmpty() && animation(client, b).isEmpty();
        if (idle && action.equals("facing_idle")) impactBefore = impactTime();
        return idle;
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return CleanDapNetworkAudit.detail(client, a, b) + ", facingImpact=" + impactTime() + ", previousImpact=" + impactBefore;
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        var cfg = CoopMovesConfig.get(); var blackFlash = BlackFlashConfig.get();
        chargeWindow = cfg.dapChargeWindowMs; releaseWindow = cfg.dapReleaseWindowMs; perfectWindow = cfg.dapPerfectWindowMs;
        blackFlashChance = blackFlash.blackFlashChance; blackFlashZoneChance = blackFlash.blackFlashZoneChance;
        cfg.dapChargeWindowMs = 1_000_000; cfg.dapReleaseWindowMs = 5000; cfg.dapPerfectWindowMs = 1000;
        blackFlash.blackFlashChance = 0; blackFlash.blackFlashZoneChance = 0;
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id);
            PlayerCleanupHandler.cleanup(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(Vec3.ZERO);
            player.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, id.equals(a) ? -90 : 90, 0);
            NetworkVerification.command(server, id, "charge_up");
        }
        NetworkVerification.expect(server, 63, "facing_idle");
    }
    static void tick(int phase, UUID a, UUID b) {
        if ((phase == 65 || phase == 66) && b.equals(ChargedDapHandler.waitingForPartner.get(a)) && ChargedDapHandler.isCharging(b)) {
            long release = System.currentTimeMillis() - 50;
            ChargedDapHandler.releaseTime.put(a, release);
            ChargedDapHandler.chargeStartTime.put(a, release - 1_000_000);
        }
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 63 -> {
                NetworkVerification.command(server, a, "charge_hold"); NetworkVerification.command(server, b, "charge_hold");
                NetworkVerification.expect(server, 64, "facing_charging");
            }
            case 64 -> {
                long now = System.currentTimeMillis();
                if (!ChargedDapHandler.isCharging(a) || !ChargedDapHandler.isCharging(b)) throw new AssertionError("Facing fixture did not charge both actors");
                ChargedDapHandler.chargeStartTime.put(a, now - 1_000_000); ChargedDapHandler.chargeStartTime.put(b, now - 1_000_000);
                NetworkVerification.command(server, a, "charge_up"); NetworkVerification.expect(server, 65, "facing_waiting");
            }
            case 65 -> {
                if (!b.equals(ChargedDapHandler.waitingForPartner.get(a))) throw new AssertionError("Facing first release did not reserve its partner");
                NetworkVerification.command(server, b, "charge_up"); NetworkVerification.expect(server, 66, "facing_started");
            }
            case 66 -> {
                if (!FacingDapHandler.isActive(a) || !FacingDapHandler.isActive(b)
                        || !ChargedDapHandler.isPerfectDapFrozen(a) || !ChargedDapHandler.isPerfectDapFrozen(b))
                    throw new AssertionError("Native G entry did not start the facing branch");
                NetworkVerification.command(server, a, "facing_charge_probe"); NetworkVerification.command(server, b, "facing_charge_probe");
                NetworkVerification.expect(server, 67, "facing_impact");
            }
            case 67 -> {
                if (ChargedDapHandler.isCharging(a) || ChargedDapHandler.isCharging(b)) throw new AssertionError("Facing charge reentry was accepted");
                NetworkVerification.expect(server, 68, "facing_recovered");
            }
            case 68 -> {
                if (FacingDapHandler.isActive(a) || FacingDapHandler.isActive(b)
                        || ChargedDapHandler.isPerfectDapFrozen(a) || ChargedDapHandler.isPerfectDapFrozen(b))
                    throw new AssertionError("Facing completion stranded server state");
                FacingDapHandler.start(server.getPlayerList().getPlayer(a), server.getPlayerList().getPlayer(b));
                NetworkVerification.expect(server, 69, "facing_started");
            }
            case 69 -> {
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                animate(server, a, b, CoopAnimationHandler.AnimState.SHIELD);
                NetworkVerification.expect(server, 70, "facing_cancelled");
            }
            case 70 -> NetworkVerification.expect(server, 71, "facing_retained");
            case 71 -> { animate(server, a, b, CoopAnimationHandler.AnimState.NONE); NetworkVerification.expect(server, 72, "facing_recovered"); }
            case 72 -> {
                var cfg = CoopMovesConfig.get(); var blackFlash = BlackFlashConfig.get();
                cfg.dapChargeWindowMs = chargeWindow; cfg.dapReleaseWindowMs = releaseWindow; cfg.dapPerfectWindowMs = perfectWindow;
                blackFlash.blackFlashChance = blackFlashChance; blackFlash.blackFlashZoneChance = blackFlashZoneChance;
                System.out.println("[Network Audit] Bound G facing-perfect roles, native impact, rejected charge reentry, default recovery and interrupted pair cancellation reached both clients");
                ReadyChargeNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Facing phase " + phase);
        }
    }
    private static long impactTime() {
        try { var field = ChargedDapClientHandler.class.getDeclaredField("facingDapImpactStartMs"); field.setAccessible(true); return field.getLong(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static boolean roles(Minecraft client, UUID first, UUID second) {
        return CoopAnimationHandler.getAnimState(first) == CoopAnimationHandler.AnimState.FACING_DAP_P1
            && CoopAnimationHandler.getAnimState(second) == CoopAnimationHandler.AnimState.FACING_DAP_P2
            && animation(client, first).contains("perfect_dap_hitp1") && animation(client, second).contains("perfect_dap_hitp2");
    }
    private static void animate(MinecraftServer server, UUID a, UUID b, CoopAnimationHandler.AnimState state) {
        for (var id : new UUID[]{a, b}) PoseNetworking.broadcastAnimState(server.getPlayerList().getPlayer(id), state.ordinal());
    }
    private static String animation(Minecraft client, UUID id) {
        var player = client.level.getPlayerByUUID(id);
        if (player == null) return "";
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        var instance = controller == null ? null : controller.getCurrentAnimationInstance();
        return controller != null && controller.isActive() && instance != null ? instance.getNameOrId() : "";
    }
    private FacingDapNetworkAudit() {}
}
