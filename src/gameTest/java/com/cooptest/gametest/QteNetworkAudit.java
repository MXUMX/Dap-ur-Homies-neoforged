package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.QTEManager;
import com.cooptest.QTEWindowPayload;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.client.QTEClientHandler;
import com.cooptest.platform.ServerPlayNetworking;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** Default QTE clocks and actual bound G/H paths; only configuration/expected buttons are seeded. */
final class QteNetworkAudit {
    private static final Set<String> STATES = Set.of("qte_idle", "qte_g_window", "qte_h_window", "qte_timeout_window", "qte_cleared");
    private static boolean serverDapBefore, clientDapBefore;
    private static int releaseTicks, successes, failures;
    private static String pendingButton;
    private static QTEManager.QTESession session;

    static boolean isState(String action) { return STATES.contains(action); }
    static int minimumTicks(String action) { return action.endsWith("window") ? 2 : 6; }
    static void clientTick() {
        if (pendingButton != null) {
            long now = System.currentTimeMillis();
            if (!QTEClientHandler.isActive() || now > QTEClientHandler.getWindowEnd()) throw new AssertionError("Client QTE window elapsed before key pulse");
            if (now >= QTEClientHandler.getWindowStart() + 10) {
                System.out.println("[QTE Timing Audit] Bound " + pendingButton + " pulse at window+"
                    + (now - QTEClientHandler.getWindowStart()) + "ms; remaining=" + (QTEClientHandler.getWindowEnd() - now) + "ms");
                (pendingButton.equals("G") ? ChargedDapClientHandler.getChargedDapKey() : HighFiveClientHandler.getHighFiveKey()).setDown(true);
                pendingButton = null;
                releaseTicks = 3;
            }
        }
        if (releaseTicks > 0 && --releaseTicks == 0) releaseKeys();
    }
    static boolean command(Minecraft client, String action) {
        switch (action) {
            case "qte_config_off" -> {
                clientDapBefore = CoopMovesConfig.get().enableDap;
                CoopMovesConfig.get().enableDap = false;
                releaseKeys();
            }
            case "qte_config_restore" -> {
                CoopMovesConfig.get().enableDap = client.getSingleplayerServer() != null ? serverDapBefore : clientDapBefore;
                releaseKeys();
            }
            case "qte_press_g", "qte_press_h" -> {
                pendingButton = action.endsWith("g") ? "G" : "H";
            }
            default -> { return false; }
        }
        return true;
    }
    static boolean matches(String action) {
        if (CoopMovesConfig.get().enableDap) return false;
        return switch (action) {
            case "qte_idle", "qte_cleared" -> !QTEClientHandler.isActive()
                && !ChargedDapClientHandler.getChargedDapKey().isDown() && !HighFiveClientHandler.getHighFiveKey().isDown()
                && !ChargedDapClientHandler.isLocalPlayerCharging();
            case "qte_g_window" -> QTEClientHandler.isActive() && "G".equals(QTEClientHandler.getExpectedButton());
            case "qte_h_window" -> QTEClientHandler.isActive() && "H".equals(QTEClientHandler.getExpectedButton());
            case "qte_timeout_window" -> QTEClientHandler.isActive();
            default -> throw new IllegalArgumentException(action);
        };
    }
    static String detail() {
        return "enableDap=" + CoopMovesConfig.get().enableDap + ", hud=" + QTEClientHandler.isActive()
            + ", expected=" + QTEClientHandler.getExpectedButton() + ", G=" + ChargedDapClientHandler.getChargedDapKey().isDown()
            + ", H=" + HighFiveClientHandler.getHighFiveKey().isDown();
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        successes = 0; failures = 0;
        serverDapBefore = CoopMovesConfig.get().enableDap;
        CoopMovesConfig.get().enableDap = false;
        for (var id : new UUID[]{a, b}) {
            QTEManager.cancelQTE(id);
            NetworkVerification.command(server, id, "qte_config_off");
        }
        NetworkVerification.expect(server, 37, "qte_idle");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        switch (phase) {
            case 37 -> { start(server, a, b, "G"); NetworkVerification.expect(server, 38, "qte_g_window"); }
            case 38 -> pressWhenActive(server, a, b, "qte_press_g", 39);
            case 39 -> {
                requireResult(a, b, 1, 0);
                start(server, a, b, "H"); NetworkVerification.expect(server, 40, "qte_h_window");
            }
            case 40 -> pressWhenActive(server, a, b, "qte_press_h", 41);
            case 41 -> {
                requireResult(a, b, 2, 0);
                start(server, a, b, "G"); NetworkVerification.expect(server, 42, "qte_timeout_window");
            }
            case 42 -> NetworkVerification.expect(server, 43, "qte_cleared");
            case 43 -> {
                requireResult(a, b, 2, 1);
                CoopMovesConfig.get().enableDap = serverDapBefore;
                for (var id : new UUID[]{a, b}) NetworkVerification.command(server, id, "qte_config_restore");
                System.out.println("[Network Audit] Shared QTE default-clock G/H completion and timeout cleared both clients with daps disabled");
                OrdinaryDapNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("QTE phase " + phase);
        }
    }
    private static void start(MinecraftServer server, UUID a, UUID b, String button) {
        session = QTEManager.triggerQTE(server.getPlayerList().getPlayer(a), server.getPlayerList().getPlayer(b), 1,
            (p, q) -> { successes++; logResult("success"); }, (p, q) -> { failures++; logResult("timeout"); }, null);
        if (session == null) throw new AssertionError("QTE test pair is still occupied");
        session.expectedButton = button;
        for (var id : new UUID[]{a, b}) ServerPlayNetworking.send(server.getPlayerList().getPlayer(id),
            new QTEWindowPayload(id, button, 1, session.delayTicks * 50L, (session.delayTicks + session.windowTicks) * 50L));
    }
    private static void pressWhenActive(MinecraftServer server, UUID a, UUID b, String action, int phase) {
        if (session.phase == QTEManager.QTESession.QTEPhase.WAIT) return;
        if (session.phase != QTEManager.QTESession.QTEPhase.ACTIVE) throw new AssertionError("Default QTE window elapsed before bound input");
        System.out.println("[QTE Timing Audit] Arming " + action + " at server ACTIVE+" + session.ticksInStage + " ticks");
        for (var id : new UUID[]{a, b}) NetworkVerification.command(server, id, action);
        NetworkVerification.expect(server, phase, "qte_cleared");
    }
    private static void requireResult(UUID a, UUID b, int success, int failure) {
        if (successes != success || failures != failure || QTEManager.isInQTE(a) || QTEManager.isInQTE(b))
            throw new AssertionError("QTE result/cleanup mismatch: " + successes + "/" + failures);
    }
    private static void logResult(String result) {
        System.out.println("[QTE Timing Audit] " + session.expectedButton + " " + result + "; pressed="
            + session.player1Pressed + "/" + session.player2Pressed + "; phase=" + session.phase + "; ticks=" + session.ticksInStage);
    }
    private static void releaseKeys() {
        pendingButton = null;
        releaseTicks = 0;
        ChargedDapClientHandler.getChargedDapKey().setDown(false);
        HighFiveClientHandler.getHighFiveKey().setDown(false);
    }
    private QteNetworkAudit() {}
}
