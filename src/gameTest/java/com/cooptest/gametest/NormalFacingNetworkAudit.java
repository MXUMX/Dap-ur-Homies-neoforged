package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.NormalFacingDapHandler;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Bound G, vanilla interaction packets and normal hold/release clocks; only charge age is seeded. */
final class NormalFacingNetworkAudit {
    private static final Set<String> STATES = Set.of("normal_idle", "normal_charging", "normal_confirmed", "normal_hit",
        "normal_loop", "normal_ending", "normal_recovered", "normal_cancelled", "normal_retained");
    private static long chargeWindow, retainUntil;
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("normal_recovered") ? 60 : 2; }
    static boolean command(Minecraft client, String action, UUID a, UUID b) {
        if (!action.equals("normal_confirm")) return false;
        var target = client.level.getPlayerByUUID(client.player.getUUID().equals(a) ? b : a);
        if (target == null) throw new AssertionError("Normal confirmation target missing");
        interact(client, target);
        return true;
    }
    private static void interact(Minecraft client, net.minecraft.world.entity.player.Player target) {
        try {
            java.lang.reflect.Method method;
            try {
                method = client.gameMode.getClass().getMethod("interact", net.minecraft.world.entity.player.Player.class,
                    net.minecraft.world.entity.Entity.class, net.minecraft.world.phys.EntityHitResult.class, InteractionHand.class);
            } catch (NoSuchMethodException olderApi) {
                method = client.gameMode.getClass().getMethod("interact", net.minecraft.world.entity.player.Player.class,
                    net.minecraft.world.entity.Entity.class, InteractionHand.class);
            }
            if (method.getParameterCount() == 4) method.invoke(client.gameMode, client.player, target,
                new net.minecraft.world.phys.EntityHitResult(target, target.getEyePosition()), InteractionHand.MAIN_HAND);
            else method.invoke(client.gameMode, client.player, target, InteractionHand.MAIN_HAND);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException("Native player interaction failed", exception); }
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        if (action.equals("normal_charging") || action.equals("normal_confirmed"))
            return ChargedDapNetworkAudit.matches(client, "charge_active", a, b);
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        boolean face = ChargedDapClientHandler.isInFaceDapSession();
        if (action.equals("normal_hit")) return frozen && face && !ChargedDapClientHandler.isLocalPlayerCharging()
            && playback(client, a, b, CoopAnimationHandler.AnimState.DAP_HIT_FACE, "dap_hit_face") && FirstPersonAnimationTest.isActive();
        if (action.equals("normal_loop")) return frozen && face
            && playback(client, a, b, CoopAnimationHandler.AnimState.DAP_LOOP, "dap_loop") && FirstPersonAnimationTest.isActive();
        if (action.equals("normal_ending")) return !frozen && !face
            && playback(client, a, b, CoopAnimationHandler.AnimState.DAP_HOLD_END_NEW, "dap_hold_end");
        if (action.equals("normal_cancelled") || action.equals("normal_retained")) {
            boolean matched = !frozen && !face && playback(client, a, b, CoopAnimationHandler.AnimState.SHIELD, "shield");
            if (matched && action.equals("normal_cancelled")) retainUntil = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(3300);
            return matched && (action.equals("normal_cancelled") || System.nanoTime() >= retainUntil);
        }
        return !frozen && !face && !ChargedDapClientHandler.isLocalPlayerCharging()
            && !ChargedDapClientHandler.getChargedDapKey().isDown() && !FirstPersonAnimationTest.isActive()
            && playback(client, a, b, CoopAnimationHandler.AnimState.NONE, "");
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return CleanDapNetworkAudit.detail(client, a, b) + ", faceSession=" + ChargedDapClientHandler.isInFaceDapSession();
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        chargeWindow = CoopMovesConfig.get().dapChargeWindowMs;
        CoopMovesConfig.get().dapChargeWindowMs = 1_000_000;
        prepare(server, a, b); NetworkVerification.expect(server, 93, "normal_idle");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 93 -> {
                for (var id : new UUID[]{a, b}) NetworkVerification.command(server, id, "charge_hold");
                NetworkVerification.expect(server, 94, "normal_charging");
            }
            case 94 -> {
                long started = System.currentTimeMillis() - ChargedDapHandler.chargeTimeMs() - 50;
                ChargedDapHandler.chargeStartTime.put(a, started); ChargedDapHandler.chargeStartTime.put(b, started);
                NetworkVerification.command(server, a, "normal_confirm"); NetworkVerification.expect(server, 95, "normal_confirmed");
            }
            case 95 -> {
                if (!NormalFacingDapHandler.isConfirmedOneSide(a, b)) throw new AssertionError("First vanilla right-click did not arm normal confirmation");
                NetworkVerification.command(server, b, "normal_confirm"); NetworkVerification.expect(server, 96, "normal_hit");
            }
            case 96 -> NetworkVerification.expect(server, 97, "normal_loop");
            case 97 -> {
                for (var id : new UUID[]{a, b}) NetworkVerification.command(server, id, "charge_up");
                NetworkVerification.expect(server, 98, "normal_ending");
            }
            case 98 -> NetworkVerification.expect(server, 99, "normal_recovered");
            case 99 -> {
                prepare(server, a, b);
                NormalFacingDapHandler.start(server.getPlayerList().getPlayer(a), server.getPlayerList().getPlayer(b));
                NetworkVerification.expect(server, 100, "normal_hit");
            }
            case 100 -> {
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                animate(server, a, b, CoopAnimationHandler.AnimState.SHIELD);
                NetworkVerification.expect(server, 101, "normal_cancelled");
            }
            case 101 -> NetworkVerification.expect(server, 102, "normal_retained");
            case 102 -> { animate(server, a, b, CoopAnimationHandler.AnimState.NONE); NetworkVerification.expect(server, 103, "normal_recovered"); }
            case 103 -> {
                CoopMovesConfig.get().dapChargeWindowMs = chargeWindow;
                System.out.println("[Network Audit] Bound G and vanilla mutual confirmation, normal hold/release PAL and first-person recovery, partner cancellation and replacement retention reached both clients");
                StrongSlapInputNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Normal-facing phase " + phase);
        }
    }
    private static void prepare(MinecraftServer server, UUID a, UUID b) {
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id); PlayerCleanupHandler.cleanup(player);
            ChargedDapHandler.cooldowns.remove(id);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(Vec3.ZERO);
            player.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, id.equals(a) ? -90 : 90, 0);
            PoseNetworking.broadcastAnimState(player, CoopAnimationHandler.AnimState.NONE.ordinal());
            NetworkVerification.command(server, id, "charge_up");
        }
    }
    private static boolean playback(Minecraft client, UUID a, UUID b, CoopAnimationHandler.AnimState state, String name) {
        return CoopAnimationHandler.getAnimState(a) == state && CoopAnimationHandler.getAnimState(b) == state
            && animation(client, a).equals(name) && animation(client, b).equals(name);
    }
    private static String animation(Minecraft client, UUID id) {
        var player = client.level.getPlayerByUUID(id); if (player == null) return "missing";
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        var instance = controller == null ? null : controller.getCurrentAnimationInstance();
        return controller != null && controller.isActive() && instance != null ? instance.getNameOrId() : "";
    }
    private static void animate(MinecraftServer server, UUID a, UUID b, CoopAnimationHandler.AnimState state) {
        for (var id : new UUID[]{a, b}) PoseNetworking.broadcastAnimState(server.getPlayerList().getPlayer(id), state.ordinal());
    }
    private NormalFacingNetworkAudit() {}
}
