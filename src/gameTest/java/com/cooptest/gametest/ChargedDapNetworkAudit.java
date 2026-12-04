package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DapSessionManager;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ServerPlayNetworking;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Two socket clients using the real bound key; only charge clocks/configuration are controlled. */
final class ChargedDapNetworkAudit {
    private static final Set<String> STATES = Set.of("charge_idle", "charge_active", "charge_observer_kept",
        "charge_waiting", "charge_cancelled_held", "charge_rejected_held", "charge_result", "charge_recovered");
    private static final Set<CoopAnimationHandler.AnimState> CHARGING = Set.of(
        CoopAnimationHandler.AnimState.DAP_CHARGING, CoopAnimationHandler.AnimState.DAP_CHARGE_IDLE,
        CoopAnimationHandler.AnimState.FIRE_DAP_CHARGING, CoopAnimationHandler.AnimState.FIRE_DAP_CHARGE_IDLE);
    private static long clientFlashBefore;
    private static long serverChargeWindow, serverReleaseWindow;

    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("charge_recovered") ? 50 : 10; }
    static boolean command(String action) {
        if (!action.equals("charge_hold") && !action.equals("charge_up")) return false;
        ChargedDapClientHandler.getChargedDapKey().setDown(action.equals("charge_hold"));
        if (action.equals("charge_hold")) clientFlashBefore = (long)clientField("flashStartTime");
        return true;
    }

    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        boolean local = ChargedDapClientHandler.isLocalPlayerCharging();
        boolean both = ChargedDapClientHandler.isPlayerCharging(a) && ChargedDapClientHandler.isPlayerCharging(b);
        boolean clear = !ChargedDapClientHandler.isPlayerCharging(a) && !ChargedDapClientHandler.isPlayerCharging(b);
        boolean chargeAnim = CHARGING.contains(CoopAnimationHandler.getAnimState(client.player.getUUID()));
        boolean firstPerson = FirstPersonAnimationTest.isActive();
        boolean key = ChargedDapClientHandler.getChargedDapKey().isDown();
        boolean animationsClear = !CHARGING.contains(CoopAnimationHandler.getAnimState(a))
            && !CHARGING.contains(CoopAnimationHandler.getAnimState(b));
        return switch (action) {
            case "charge_active", "charge_observer_kept" -> local && both && chargeAnim && firstPerson
                && key && palCharging(client, a) && palCharging(client, b);
            case "charge_waiting" -> local == !client.player.getUUID().equals(a)
                && ChargedDapClientHandler.isPlayerCharging(b);
            case "charge_cancelled_held" -> !local && clear && animationsClear && !firstPerson
                && key == client.player.getUUID().equals(b) && !palCharging(client, a) && !palCharging(client, b);
            case "charge_rejected_held" -> !local && clear && animationsClear && !firstPerson && key
                && !palCharging(client, a) && !palCharging(client, b);
            case "charge_idle" -> !local && clear && animationsClear && !firstPerson && !key;
            case "charge_result" -> !local && clear && firstPerson && !key
                && FirstPersonAnimationTest.getCurrentInteraction() != FirstPersonAnimationTest.InteractionType.DAP_CHARGE
                && (int)clientField("resultTier") == 1 && (long)clientField("flashStartTime") > clientFlashBefore
                && palAnimation(client, a).contains("dap_hit_bad") && palAnimation(client, b).contains("dap_hit_bad")
                && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.DAP_HIT_BAD
                && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.DAP_HIT_BAD;
            case "charge_recovered" -> !local && clear && !firstPerson && !key
                && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
                && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE;
            default -> throw new IllegalArgumentException(action);
        };
    }

    static String detail(Minecraft client, UUID a, UUID b) {
        return "charge=" + ChargedDapClientHandler.isLocalPlayerCharging()
            + ", tracked=" + ChargedDapClientHandler.isPlayerCharging(a) + "/" + ChargedDapClientHandler.isPlayerCharging(b)
            + ", anim=" + CoopAnimationHandler.getAnimState(a) + "/" + CoopAnimationHandler.getAnimState(b)
            + ", fp=" + FirstPersonAnimationTest.isActive() + ", key=" + ChargedDapClientHandler.getChargedDapKey().isDown()
            + ", palCharge=" + palCharging(client, a) + "/" + palCharging(client, b);
    }

    static void begin(MinecraftServer server, UUID a, UUID b) {
        serverChargeWindow = CoopMovesConfig.get().dapChargeWindowMs;
        serverReleaseWindow = CoopMovesConfig.get().dapReleaseWindowMs;
        CoopMovesConfig.get().dapChargeWindowMs = 1_000_000;
        CoopMovesConfig.get().dapReleaseWindowMs = 5_000;
        reset(server, a, b);
        NetworkVerification.expect(server, 21, "charge_idle");
    }

    static void serverStep(MinecraftServer server, int step, UUID a, UUID b) {
        switch (step) {
            case 21 -> hold(server, a, b, 22);
            case 22 -> {
                requireCharging(a, b);
                var unrelated = new ChargedDapHandler.DapResultPayload(4, 82, 4, UUID.randomUUID(), UUID.randomUUID(), 0, false);
                for (var id : new UUID[]{a, b}) ServerPlayNetworking.send(server.getPlayerList().getPlayer(id), unrelated);
                NetworkVerification.expect(server, 23, "charge_observer_kept");
            }
            case 23 -> {
                requireCharging(a, b);
                NetworkVerification.command(server, a, "charge_up");
                NetworkVerification.expect(server, 24, "charge_waiting");
            }
            case 24 -> {
                requireWaiting(a, b);
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                NetworkVerification.expect(server, 25, "charge_cancelled_held");
            }
            case 25 -> {
                requireClear(a, b);
                reset(server, a, b);
                NetworkVerification.expect(server, 26, "charge_idle");
            }
            case 26 -> {
                // Neither client's whiff HUD knows about this server-only denial.
                for (var id : new UUID[]{a, b}) ChargedDapHandler.cooldowns.put(id, System.currentTimeMillis() + 8_000);
                NetworkVerification.command(server, a, "charge_hold");
                NetworkVerification.command(server, b, "charge_hold");
                NetworkVerification.expect(server, 27, "charge_rejected_held");
            }
            case 27 -> {
                requireClear(a, b);
                reset(server, a, b);
                NetworkVerification.expect(server, 28, "charge_idle");
            }
            case 28 -> hold(server, a, b, 29);
            case 29 -> {
                requireCharging(a, b);
                long now = System.currentTimeMillis();
                for (var id : new UUID[]{a, b}) ChargedDapHandler.chargeStartTime.put(id, now - 500_000);
                NetworkVerification.command(server, a, "charge_up");
                NetworkVerification.expect(server, 30, "charge_waiting");
            }
            case 30 -> {
                requireWaiting(a, b);
                NetworkVerification.command(server, b, "charge_up");
                NetworkVerification.expect(server, 31, "charge_result");
            }
            case 31 -> {
                requireClear(a, b);
                NetworkVerification.expect(server, 32, "charge_recovered");
            }
            case 32 -> {
                requireClear(a, b);
                if (DapSessionManager.isInSession(a) || DapSessionManager.isInSession(b)) throw new AssertionError("Completed tier-1 dap retained positioning session");
                CoopMovesConfig.get().dapChargeWindowMs = serverChargeWindow;
                CoopMovesConfig.get().dapReleaseWindowMs = serverReleaseWindow;
                System.out.println("[Network Audit] Bound G charge, unrelated result isolation, pending partner cancellation, rejection and completed tier-1 recovery reached both clients");
                PosePacketNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Charged dap phase " + step);
        }
    }

    private static void hold(MinecraftServer server, UUID a, UUID b, int phase) {
        NetworkVerification.command(server, a, "charge_hold");
        NetworkVerification.command(server, b, "charge_hold");
        NetworkVerification.expect(server, phase, "charge_active");
    }
    private static void reset(MinecraftServer server, UUID a, UUID b) {
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id);
            PlayerCleanupHandler.cleanup(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setDeltaMovement(0, 0, 0);
            player.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, id.equals(a) ? -90 : 90, 0);
            NetworkVerification.command(server, id, "charge_up");
        }
    }
    private static void requireCharging(UUID a, UUID b) {
        if (!ChargedDapHandler.isCharging(a) || !ChargedDapHandler.isCharging(b)) throw new AssertionError("Bound G did not start both server charges");
    }
    private static void requireWaiting(UUID a, UUID b) {
        if (!b.equals(ChargedDapHandler.waitingForPartner.get(a))) throw new AssertionError("First bound G release did not wait for its partner");
    }
    private static void requireClear(UUID a, UUID b) {
        for (var id : new UUID[]{a, b}) if (ChargedDapHandler.isCharging(id)
            || ChargedDapHandler.waitingForPartner.containsKey(id) || ChargedDapHandler.releaseTime.containsKey(id)) throw new AssertionError("Charge state survived cancellation/completion: " + id);
    }
    private static boolean palCharging(Minecraft client, UUID id) {
        String animation = palAnimation(client, id);
        return animation.contains("dap_charge") || animation.contains("fire_dap_charge");
    }
    private static String palAnimation(Minecraft client, UUID id) {
        if (!(client.level.getPlayerByUUID(id) instanceof AbstractClientPlayer player)) return "";
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        var animation = controller == null ? null : controller.getCurrentAnimationInstance();
        return controller != null && controller.isActive() && animation != null ? animation.getNameOrId() : "";
    }
    private static Object clientField(String name) {
        try {
            var field = ChargedDapClientHandler.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private ChargedDapNetworkAudit() {}
}
