package com.cooptest.gametest;

import com.cooptest.DapFlair;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.DapFlairClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;

/** Two socket clients observe cancellation/reentry, the native HUD clock, and perfect-flair rewards. */
final class FlairNetworkAudit {
    private static boolean slowTickLogged;
    private static long replacementObservedAt;
    private static final Set<String> STATES = Set.of("flair_armed", "flair_cancelled", "flair_replaced", "flair_retained", "flair_prompt", "flair_reward");
    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return 2; }
    static void clientTick(String action) {
        if (action.equals("flair_retained") && Boolean.getBoolean("coopmoves.flairSlowTickAudit")) {
            if (!slowTickLogged) { slowTickLogged = true; System.out.println("[Flair Clock Audit] Retained-state client ticks delayed by 80ms"); }
            java.util.concurrent.locks.LockSupport.parkNanos(80_000_000);
        }
    }
    static boolean command(String action) {
        if (!action.equals("flair_press")) return false;
        ClientPlayNetworking.send(new DapFlair.FlairPressPayload());
        return true;
    }
    static boolean matches(Minecraft client, String action) {
        boolean armed = DapFlairClientHandler.isArmed();
        return switch (action) {
            case "flair_cancelled" -> !armed;
            case "flair_reward" -> !armed && client.player.hasEffect(MobEffects.HASTE) && client.player.hasEffect(MobEffects.SPEED)
                && client.player.hasEffect(MobEffects.STRENGTH) && client.player.getEffect(MobEffects.SPEED).getAmplifier() == 2
                && client.player.getEffect(MobEffects.STRENGTH).getAmplifier() == 1;
            case "flair_prompt" -> armed && System.currentTimeMillis() >= promptFrom();
            case "flair_replaced" -> {
                if (armed) replacementObservedAt = System.nanoTime();
                yield armed;
            }
            case "flair_retained" -> armed && replacementObservedAt != 0
                && System.nanoTime() - replacementObservedAt >= java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(2800);
            default -> armed;
        };
    }
    static String detail() { return "armed=" + DapFlairClientHandler.isArmed() + ", promptFrom=" + promptFrom()
        + ", replacementAgeMs=" + (replacementObservedAt == 0 ? 0 : java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - replacementObservedAt)); }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        for (var id : new UUID[]{a, b}) {
            var player = server.getPlayerList().getPlayer(id);
            PlayerCleanupHandler.cleanup(player);
            player.removeEffect(MobEffects.SPEED); player.removeEffect(MobEffects.STRENGTH); player.removeEffect(MobEffects.HASTE);
        }
        open(server, a, b, 2000);
        NetworkVerification.expect(server, 48, "flair_armed");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 48 -> {
                PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(b));
                NetworkVerification.expect(server, 49, "flair_cancelled");
            }
            case 49 -> { open(server, a, b, 4500); NetworkVerification.expect(server, 50, "flair_replaced"); }
            case 50 -> NetworkVerification.expect(server, 51, "flair_retained");
            case 51 -> NetworkVerification.expect(server, 52, "flair_prompt");
            case 52 -> {
                NetworkVerification.command(server, a, "flair_press"); NetworkVerification.command(server, b, "flair_press");
                NetworkVerification.expect(server, 53, "flair_reward");
            }
            case 53 -> {
                if (DapFlair.hasWindow(a) || DapFlair.hasWindow(b)) throw new AssertionError("Completed flair retained its pair");
                System.out.println("[Network Audit] Flair prompt cancellation, replacement retention past the old deadline and perfect rewards reached both clients");
                CleanDapNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Flair phase " + phase);
        }
    }
    private static void open(MinecraftServer server, UUID a, UUID b, long impactDelay) {
        var first = server.getPlayerList().getPlayer(a); var second = server.getPlayerList().getPlayer(b);
        DapFlair.open(first.level(), first.position(), first, second, impactDelay, 3, false, true);
    }
    private static long promptFrom() {
        try { var field = DapFlairClientHandler.class.getDeclaredField("promptFrom"); field.setAccessible(true); return field.getLong(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private FlairNetworkAudit() {}
}
