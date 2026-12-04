package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Seed ordinary server entry, interrupt it, and retain a replacement visual beyond the old timer. */
final class OrdinaryDapNetworkAudit {
    private static final Set<String> STATES = Set.of("timeline_active", "timeline_replaced", "timeline_retained", "timeline_recovered");
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.equals("timeline_retained") ? 45 : 2; }
    static String detail(UUID a, UUID b) {
        return "anim=" + CoopAnimationHandler.getAnimState(a) + "/" + CoopAnimationHandler.getAnimState(b)
            + ", fp=" + FirstPersonAnimationTest.isActive();
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        var expected = action.equals("timeline_active") ? CoopAnimationHandler.AnimState.DAP_HIT_BAD
            : action.equals("timeline_recovered") ? CoopAnimationHandler.AnimState.NONE : CoopAnimationHandler.AnimState.SHIELD;
        if (CoopAnimationHandler.getAnimState(a) != expected || CoopAnimationHandler.getAnimState(b) != expected) return false;
        if (action.equals("timeline_recovered")) return !FirstPersonAnimationTest.isActive() && stopped(client, a) && stopped(client, b);
        return true;
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        var first = server.getPlayerList().getPlayer(a); var second = server.getPlayerList().getPlayer(b);
        PlayerCleanupHandler.cleanup(first); PlayerCleanupHandler.cleanup(second);
        first.connection.teleport(.5, 81, .5, -90, 0);
        second.connection.teleport(1.9, 81, .5, 90, 0);
        animate(server, a, b, CoopAnimationHandler.AnimState.DAP_HIT_BAD);
        try {
            var method = ChargedDapHandler.class.getDeclaredMethod("executeTier1", ServerLevel.class, Vec3.class, ServerPlayer.class, ServerPlayer.class);
            method.setAccessible(true); method.invoke(null, first.level(), first.position().add(second.position()).scale(.5), first, second);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
        NetworkVerification.expect(server, 44, "timeline_active");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 44 -> {
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                animate(server, a, b, CoopAnimationHandler.AnimState.SHIELD);
                NetworkVerification.expect(server, 45, "timeline_replaced");
            }
            case 45 -> NetworkVerification.expect(server, 46, "timeline_retained");
            case 46 -> {
                animate(server, a, b, CoopAnimationHandler.AnimState.NONE);
                NetworkVerification.expect(server, 47, "timeline_recovered");
            }
            case 47 -> {
                System.out.println("[Network Audit] Interrupted ordinary dap preserved both clients replacement animation past the old reset deadline and recovered PAL/first-person state");
                FlairNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Ordinary dap phase " + phase);
        }
    }
    private static void animate(MinecraftServer server, UUID a, UUID b, CoopAnimationHandler.AnimState state) {
        for (var id : new UUID[]{a, b}) PoseNetworking.broadcastAnimState(server.getPlayerList().getPlayer(id), state.ordinal());
    }
    private static boolean stopped(Minecraft client, UUID id) {
        var player = client.level.getPlayerByUUID(id);
        if (player == null) return false;
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(player, CoopAnimationHandler.ANIMATION_LAYER_ID);
        return controller == null || !controller.isActive();
    }
    private OrdinaryDapNetworkAudit() {}
}
