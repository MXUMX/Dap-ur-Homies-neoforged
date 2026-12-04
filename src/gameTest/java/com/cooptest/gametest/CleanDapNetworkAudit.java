package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Actual bound-G clean-tier completion, then seeded interruption; only charge/release clocks are controlled. */
final class CleanDapNetworkAudit {
    private static final Set<String> STATES = Set.of("clean_idle", "clean_charging", "clean_waiting", "clean_hit",
        "clean_recovered", "clean_cancelled", "clean_retained");
    private static long chargeWindow, releaseWindow, perfectWindow, retainUntil;
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("clean_recovered") ? 45 : 2; }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        if (action.equals("clean_charging")) return ChargedDapNetworkAudit.matches(client, "charge_active", a, b);
        if (action.equals("clean_waiting")) return ChargedDapNetworkAudit.matches(client, "charge_waiting", a, b);
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        if (action.equals("clean_hit")) return frozen && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.MID_DAP_HIT
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.MID_DAP_HIT
            && animation(client, a).contains("perfect_dap_hit") && animation(client, b).contains("perfect_dap_hit");
        if (action.equals("clean_cancelled") || action.equals("clean_retained")) {
            boolean matched = !frozen && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.SHIELD
                && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.SHIELD;
            if (matched && action.equals("clean_cancelled")) retainUntil = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(1200);
            return matched && (action.equals("clean_cancelled") || System.nanoTime() >= retainUntil);
        }
        return !frozen && !ChargedDapClientHandler.isLocalPlayerCharging() && !ChargedDapClientHandler.getChargedDapKey().isDown()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE
            && !FirstPersonAnimationTest.isActive() && animation(client, a).isEmpty() && animation(client, b).isEmpty();
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return "frozen=" + ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen() + ", pal=" + animation(client, a) + "/" + animation(client, b)
            + ", anim=" + CoopAnimationHandler.getAnimState(a) + "/" + CoopAnimationHandler.getAnimState(b)
            + ", fp=" + FirstPersonAnimationTest.isActive() + ", charging=" + ChargedDapClientHandler.isLocalPlayerCharging()
            + ", key=" + ChargedDapClientHandler.getChargedDapKey().isDown();
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        var cfg = CoopMovesConfig.get();
        chargeWindow = cfg.dapChargeWindowMs; releaseWindow = cfg.dapReleaseWindowMs; perfectWindow = cfg.dapPerfectWindowMs;
        cfg.dapChargeWindowMs = 1_000_000; cfg.dapReleaseWindowMs = 5000; cfg.dapPerfectWindowMs = 0;
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id);
            PlayerCleanupHandler.cleanup(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(Vec3.ZERO);
            player.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, id.equals(a) ? -90 : 90, 0);
            NetworkVerification.command(server, id, "charge_up");
        }
        NetworkVerification.expect(server, 54, "clean_idle");
    }
    static void tick(int phase, UUID a, UUID b) {
        // Keep the first release non-perfect but inside the clean window while the real second packet travels.
        if ((phase == 56 || phase == 57) && b.equals(ChargedDapHandler.waitingForPartner.get(a)) && ChargedDapHandler.isCharging(b)) {
            long firstRelease = System.currentTimeMillis() - 50;
            ChargedDapHandler.releaseTime.put(a, firstRelease);
            ChargedDapHandler.chargeStartTime.put(a, firstRelease - 1_000_000);
        }
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 54 -> {
                NetworkVerification.command(server, a, "charge_hold"); NetworkVerification.command(server, b, "charge_hold");
                NetworkVerification.expect(server, 55, "clean_charging");
            }
            case 55 -> {
                long now = System.currentTimeMillis();
                if (!ChargedDapHandler.isCharging(a) || !ChargedDapHandler.isCharging(b)) throw new AssertionError("Clean fixture did not charge both actors");
                ChargedDapHandler.chargeStartTime.put(a, now - 1_000_000); ChargedDapHandler.chargeStartTime.put(b, now - 1_000_000);
                NetworkVerification.command(server, a, "charge_up");
                NetworkVerification.expect(server, 56, "clean_waiting");
            }
            case 56 -> {
                if (!b.equals(ChargedDapHandler.waitingForPartner.get(a))) throw new AssertionError("Clean first release did not reserve its partner");
                NetworkVerification.command(server, b, "charge_up"); NetworkVerification.expect(server, 57, "clean_hit");
            }
            case 57 -> {
                if (!ChargedDapHandler.isPerfectDapFrozen(a) || !ChargedDapHandler.isPerfectDapFrozen(b)) throw new AssertionError("Clean server pair did not freeze");
                NetworkVerification.expect(server, 58, "clean_recovered");
            }
            case 58 -> {
                if (ChargedDapHandler.isPerfectDapFrozen(a) || ChargedDapHandler.isPerfectDapFrozen(b)) throw new AssertionError("Clean completion stranded a server freeze");
                var first = server.getPlayerList().getPlayer(a); var second = server.getPlayerList().getPlayer(b);
                try {
                    var method = ChargedDapHandler.class.getDeclaredMethod("executeTier3Mid", ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class);
                    method.setAccessible(true); method.invoke(null, first.level(), first.position(), first, second);
                } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
                NetworkVerification.expect(server, 59, "clean_hit");
            }
            case 59 -> {
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                animate(server, a, b, CoopAnimationHandler.AnimState.SHIELD);
                NetworkVerification.expect(server, 60, "clean_cancelled");
            }
            case 60 -> NetworkVerification.expect(server, 61, "clean_retained");
            case 61 -> { animate(server, a, b, CoopAnimationHandler.AnimState.NONE); NetworkVerification.expect(server, 62, "clean_recovered"); }
            case 62 -> {
                var cfg = CoopMovesConfig.get();
                cfg.dapChargeWindowMs = chargeWindow; cfg.dapReleaseWindowMs = releaseWindow; cfg.dapPerfectWindowMs = perfectWindow;
                System.out.println("[Network Audit] Bound G clean-tier PAL playback, default impact/freeze recovery and interrupted pair cancellation reached both clients");
                FacingDapNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Clean phase " + phase);
        }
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
    private CleanDapNetworkAudit() {}
}
