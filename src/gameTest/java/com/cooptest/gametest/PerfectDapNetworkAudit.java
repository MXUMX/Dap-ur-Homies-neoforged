package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DapSessionManager;
import com.cooptest.FacingDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.blackflash.BlackFlashConfig;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.CoopImpactHandler;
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

/** Bound G selects non-facing perfect; clocks/chances and the second interruption entry are seeded. */
final class PerfectDapNetworkAudit {
    private static final Set<String> STATES = Set.of("perfect_idle", "perfect_charging", "perfect_waiting", "perfect_hit",
        "perfect_recovered", "perfect_away", "perfect_cancelled", "perfect_retained");
    private static long chargeWindow, releaseWindow, perfectWindow, impactBefore, retainUntil;
    private static double blackFlashChance, zoneChance;
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("perfect_recovered") ? 60 : 2; }
    static boolean command(Minecraft client, String action) {
        if (!action.equals("perfect_look_away")) return false;
        float yaw = client.player.getX() < 1.2 ? -65 : 115;
        client.player.setYRot(yaw); client.player.setYHeadRot(yaw); client.player.setXRot(0);
        return true;
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        if (action.equals("perfect_charging")) return ChargedDapNetworkAudit.matches(client, "charge_active", a, b);
        if (action.equals("perfect_waiting")) return ChargedDapNetworkAudit.matches(client, "charge_waiting", a, b);
        boolean frozen = ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        if (action.equals("perfect_hit")) return frozen && !ChargedDapClientHandler.isLocalPlayerCharging()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.PERFECT_DAP_HIT
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.PERFECT_DAP_HIT
            && animation(client, a).equals("perfect_dap_hit") && animation(client, b).equals("perfect_dap_hit")
            && FirstPersonAnimationTest.isActive() && CoopImpactHandler.getStartMs() > impactBefore;
        if (action.equals("perfect_cancelled") || action.equals("perfect_retained")) {
            boolean matched = !frozen && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.SHIELD
                && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.SHIELD
                && animation(client, a).equals("shield") && animation(client, b).equals("shield");
            if (matched && action.equals("perfect_cancelled")) retainUntil = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(2600);
            return matched && (action.equals("perfect_cancelled") || System.nanoTime() >= retainUntil);
        }
        boolean idle = !frozen && !ChargedDapClientHandler.isLocalPlayerCharging() && !ChargedDapClientHandler.getChargedDapKey().isDown()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE
            && !FirstPersonAnimationTest.isActive() && animation(client, a).isEmpty() && animation(client, b).isEmpty();
        if (idle && (action.equals("perfect_idle") || action.equals("perfect_away"))) impactBefore = CoopImpactHandler.getStartMs();
        float expectedYaw = client.player.getX() < 1.2 ? -65 : 115;
        return idle && (!action.equals("perfect_away") || Math.abs(client.player.getYRot() - expectedYaw) < .01);
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return CleanDapNetworkAudit.detail(client, a, b) + ", nativeImpact=" + CoopImpactHandler.getStartMs() + ", previousImpact=" + impactBefore;
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        var cfg = CoopMovesConfig.get(); var flash = BlackFlashConfig.get();
        chargeWindow = cfg.dapChargeWindowMs; releaseWindow = cfg.dapReleaseWindowMs; perfectWindow = cfg.dapPerfectWindowMs;
        blackFlashChance = flash.blackFlashChance; zoneChance = flash.blackFlashZoneChance;
        cfg.dapChargeWindowMs = 1_000_000; cfg.dapReleaseWindowMs = 5000; cfg.dapPerfectWindowMs = 1000;
        flash.blackFlashChance = 0; flash.blackFlashZoneChance = 0;
        prepare(server, a, b);
        NetworkVerification.expect(server, 83, "perfect_idle");
    }
    static void tick(int phase, UUID a, UUID b) {
        if ((phase == 85 || phase == 86) && b.equals(ChargedDapHandler.waitingForPartner.get(a)) && ChargedDapHandler.isCharging(b)) {
            long release = System.currentTimeMillis() - 50;
            ChargedDapHandler.releaseTime.put(a, release); ChargedDapHandler.chargeStartTime.put(a, release - 1_000_000);
        }
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 83 -> {
                for (var id : new UUID[]{a, b}) NetworkVerification.command(server, id, "charge_hold");
                NetworkVerification.expect(server, 84, "perfect_charging");
            }
            case 84 -> {
                long now = System.currentTimeMillis();
                ChargedDapHandler.chargeStartTime.put(a, now - 1_000_000); ChargedDapHandler.chargeStartTime.put(b, now - 1_000_000);
                NetworkVerification.command(server, a, "charge_up"); NetworkVerification.expect(server, 85, "perfect_waiting");
            }
            case 85 -> {
                if (!b.equals(ChargedDapHandler.waitingForPartner.get(a))) throw new AssertionError("Perfect release did not reserve its partner");
                NetworkVerification.command(server, b, "charge_up"); NetworkVerification.expect(server, 86, "perfect_hit");
            }
            case 86 -> {
                if (FacingDapHandler.isActive(a) || FacingDapHandler.isActive(b)) throw new AssertionError("Bound G selected facing-perfect instead of non-facing perfect");
                NetworkVerification.expect(server, 87, "perfect_recovered");
            }
            case 87 -> { prepare(server, a, b); NetworkVerification.expect(server, 88, "perfect_away"); }
            case 88 -> {
                var first = server.getPlayerList().getPlayer(a); var second = server.getPlayerList().getPlayer(b);
                first.setYRot(-65); first.setYHeadRot(-65); second.setYRot(115); second.setYHeadRot(115);
                invoke(ChargedDapHandler.class, "executeTier3Great", new Class<?>[]{ServerLevel.class, Vec3.class,
                    ServerPlayer.class, ServerPlayer.class, boolean.class, boolean.class, long.class},
                    first.level(), first.position().add(second.position()).scale(.5), first, second, true, true, 0L);
                invoke(DapSessionManager.class, "tick", new Class<?>[]{MinecraftServer.class}, server);
                NetworkVerification.expect(server, 89, "perfect_hit");
            }
            case 89 -> {
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                animate(server, a, b, CoopAnimationHandler.AnimState.SHIELD);
                NetworkVerification.expect(server, 90, "perfect_cancelled");
            }
            case 90 -> NetworkVerification.expect(server, 91, "perfect_retained");
            case 91 -> { animate(server, a, b, CoopAnimationHandler.AnimState.NONE); NetworkVerification.expect(server, 92, "perfect_recovered"); }
            case 92 -> {
                var cfg = CoopMovesConfig.get(); var flash = BlackFlashConfig.get();
                cfg.dapChargeWindowMs = chargeWindow; cfg.dapReleaseWindowMs = releaseWindow; cfg.dapPerfectWindowMs = perfectWindow;
                flash.blackFlashChance = blackFlashChance; flash.blackFlashZoneChance = zoneChance;
                System.out.println("[Network Audit] Bound G non-facing perfect, native impact, PAL/first-person/movement recovery and interrupted replacement retention reached both clients");
                NormalFacingNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Perfect phase " + phase);
        }
    }
    private static void prepare(MinecraftServer server, UUID a, UUID b) {
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id);
            PlayerCleanupHandler.cleanup(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(Vec3.ZERO);
            player.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, id.equals(a) ? -65 : 115, 0);
            PoseNetworking.broadcastAnimState(player, CoopAnimationHandler.AnimState.NONE.ordinal());
            NetworkVerification.command(server, id, "charge_up"); NetworkVerification.command(server, id, "perfect_look_away");
        }
    }
    private static void animate(MinecraftServer server, UUID a, UUID b, CoopAnimationHandler.AnimState state) {
        for (var id : new UUID[]{a, b}) PoseNetworking.broadcastAnimState(server.getPlayerList().getPlayer(id), state.ordinal());
    }
    private static String animation(Minecraft client, UUID id) {
        var player = client.level.getPlayerByUUID(id); if (player == null) return "missing";
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        var instance = controller == null ? null : controller.getCurrentAnimationInstance();
        return controller != null && controller.isActive() && instance != null ? instance.getNameOrId() : "";
    }
    private static void invoke(Class<?> owner, String name, Class<?>[] types, Object... args) {
        try { var method = owner.getDeclaredMethod(name, types); method.setAccessible(true); method.invoke(null, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private PerfectDapNetworkAudit() {}
}
