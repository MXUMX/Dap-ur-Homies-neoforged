package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.StrongSlapHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.FusionClientHandler;
import com.cooptest.client.StrongSlapClientHandler;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Focused real bound-G regression; actual back-facing entry and original type-1 green clock. */
final class StrongSlapInputNetworkAudit {
    private static final Set<String> STATES = Set.of("strong_input_idle", "strong_input_window", "strong_input_pressed", "strong_input_clear");
    private static boolean pulseArmed, pulseDown, pressObserved;
    private static boolean smooth;
    static boolean isState(String action) { return STATES.contains(action); }
    static boolean command(String action) {
        if (!action.equals("strong_input_green")) return false;
        pulseArmed = true; pulseDown = false; pressObserved = false;
        return true;
    }
    static void clientTick() {
        if (pulseDown) {
            ChargedDapClientHandler.getChargedDapKey().setDown(false); pulseDown = false;
            pressObserved = (boolean)field(FusionClientHandler.class, "pressedThisWindow");
            System.out.println("[Strong Input Audit] Bound G pulse observed success=" + pressObserved);
        }
        if (pulseArmed && FusionClientHandler.isQTEOpen()) {
            long now = System.currentTimeMillis(), start = (long)field(FusionClientHandler.class, "greenZoneStart");
            long end = (long)field(FusionClientHandler.class, "greenZoneEnd");
            if (now >= start + 100 && now <= end - 50) {
                ChargedDapClientHandler.getChargedDapKey().setDown(true);
                pulseArmed = false; pulseDown = true;
                System.out.println("[Strong Input Audit] Bound G pulse at green age=" + (now - start));
            }
        }
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        boolean attacker = client.player.getUUID().equals(a), frozen = StrongSlapClientHandler.isLocalPlayerFrozen();
        boolean look = (boolean)field(StrongSlapClientHandler.class, "lookLocked");
        if (action.equals("strong_input_window")) return frozen == attacker && look
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.STRONG_SLAP_CHARGE
            && animation(client, a).equals("slap_charge") && FirstPersonAnimationTest.isActive() == attacker
            && (!attacker || FusionClientHandler.isQTEOpen() && (int)field(FusionClientHandler.class, "qteType") == 1);
        if (action.equals("strong_input_pressed")) return frozen == attacker && look && (!attacker || pressObserved);
        return !frozen && !look && !FusionClientHandler.isQTEOpen() && !ChargedDapClientHandler.isLocalPlayerCharging()
            && !ChargedDapClientHandler.getChargedDapKey().isDown()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
            && CoopAnimationHandler.getAnimState(b) == CoopAnimationHandler.AnimState.NONE
            && animation(client, a).isEmpty() && animation(client, b).isEmpty() && !FirstPersonAnimationTest.isActive();
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return CleanDapNetworkAudit.detail(client, a, b) + ", strongFrozen=" + StrongSlapClientHandler.isLocalPlayerFrozen()
            + ", strongLook=" + field(StrongSlapClientHandler.class, "lookLocked") + ", fusionQte=" + FusionClientHandler.isQTEOpen()
            + ", qteType=" + field(FusionClientHandler.class, "qteType") + ", pressed=" + pressObserved;
    }
    static void verifyMovement(Minecraft client, String action, UUID a) {
        client.options.keyUp.setDown(true); client.player.input.tick();
        boolean frozen = !client.player.input.keyPresses.forward();
        client.options.keyUp.setDown(false); client.player.input.tick();
        boolean expected = client.player.getUUID().equals(a) && (action.equals("strong_input_window") || action.equals("strong_input_pressed"));
        if (frozen != expected) throw new AssertionError("Strong movement lock did not follow its attacking role: " + action);
        System.out.println("[Network Audit] Strong role movement verified: " + action + "; frozen=" + frozen);
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        smooth = CoopMovesConfig.get().enableStrongSlapSmoothTp; CoopMovesConfig.get().enableStrongSlapSmoothTp = true;
        for (var id : new UUID[]{a, b}) {
            var p = server.getPlayerList().getPlayer(id); PlayerCleanupHandler.cleanup(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setDeltaMovement(Vec3.ZERO);
            p.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, -90, 0);
            PoseNetworking.broadcastAnimState(p, CoopAnimationHandler.AnimState.NONE.ordinal());
            NetworkVerification.command(server, id, "charge_up");
        }
        NetworkVerification.expect(server, 104, "strong_input_idle");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 104 -> {
                if (!StrongSlapHandler.tryStrongSlap(server.getPlayerList().getPlayer(a), 500)) throw new AssertionError("Strong input fixture failed actual back-facing entry");
                NetworkVerification.expect(server, 105, "strong_input_window");
            }
            case 105 -> { NetworkVerification.command(server, a, "strong_input_green"); NetworkVerification.expect(server, 106, "strong_input_pressed"); }
            case 106 -> {
                Object session = sessions().get(a);
                if (session == null || ((Number)value(session, "currentStage")).intValue() != 1)
                    throw new AssertionError("Bound G did not advance the real strong-slap stage");
                StrongSlapHandler.onPlayerLeave(b); NetworkVerification.expect(server, 107, "strong_input_clear");
            }
            case 107 -> {
                CoopMovesConfig.get().enableStrongSlapSmoothTp = smooth;
                System.out.println("[Network Audit] Strong-slap bound G reached the real type-1 QTE and cleared both clients");
                if (Boolean.getBoolean("coopmoves.strongInputOnlyAudit")) NetworkVerification.finish(server);
                else StrongSlapWorkflowNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Strong input phase " + phase);
        }
    }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object value(Object value, String name) {
        try { var field = value.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(value); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Map<?, ?> sessions() { return (Map<?, ?>)field(StrongSlapHandler.class, "sessions"); }
    static String animation(Minecraft client, UUID id) {
        var p = client.level.getPlayerByUUID(id); if (p == null) return "missing";
        var controller = (PlayerAnimationController)PlayerAnimationAccess.getPlayerAnimationLayer(p, CoopAnimationHandler.ANIMATION_LAYER_ID);
        var instance = controller == null ? null : controller.getCurrentAnimationInstance();
        return controller != null && controller.isActive() && instance != null ? instance.getNameOrId() : "";
    }
    private StrongSlapInputNetworkAudit() {}
}
