package com.cooptest.gametest;

import com.cooptest.StrongSlapHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.FusionClientHandler;
import com.cooptest.platform.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** Test-only observation of the actual input callbacks, with an opt-in post-acceptance stall. */
final class StrongQteTimingAudit {
    private static boolean installed, stalled, beforeStalled;
    private static String lastServerState = "";
    private static int lastConsumedStage = -1;
    private static int nativeInputIndex = -1;
    private static Window lastConsumedWindow;
    static boolean enabled() { return Boolean.getBoolean("coopmoves.strongQteTimingAudit"); }

    static void install() {
        if (installed) return;
        installed = true;
        var listeners = ClientTickEvents.END_CLIENT_TICK.listeners();
        int auditIndex = -1, wrapped = 0;
        for (int i = 0; i < listeners.size(); i++) {
            var listener = listeners.get(i);
            if (listener.getClass().getNestHost() == NetworkVerification.class) auditIndex = i;
            if (listener.getClass().getNestHost() != ChargedDapClientHandler.class) continue;
            int index = i;
            listeners.set(i, client -> {
                if (!FusionClientHandler.isQTEOpen() || !ChargedDapClientHandler.getChargedDapKey().isDown()
                    || (int)value(FusionClientHandler.class, null, "qteType") != 1) {
                    listener.onEndTick(client);
                    return;
                }
                var before = state();
                int beforeMs = Integer.getInteger("coopmoves.strongQteBeforeStallMs", 0);
                if (beforeMs < 0 || beforeMs > 1000) throw new AssertionError("Invalid pre-input stall");
                if (enabled() && beforeMs > 0 && !beforeStalled && index == nativeInputIndex && before.stage == 2) {
                    beforeStalled = true;
                    System.out.println("[Strong QTE Trace] Stalling BEFORE native stage=2 input; ms=" + beforeMs);
                    pause(beforeMs);
                }
                listener.onEndTick(client);
                var after = state();
                if (enabled() && before.type == 1 && before.key && before.open) {
                    System.out.println("[Strong QTE Trace] Input callback=" + index + "; before=" + before + "; after=" + after);
                }
                if (before.type == 1 && before.open && !before.pressed && after.pressed) {
                    lastConsumedStage = before.stage;
                    nativeInputIndex = index;
                    lastConsumedWindow = new Window(before.stage, before.greenStart);
                    if (enabled()) System.out.println("[Strong QTE Trace] Native input consumed stage=" + lastConsumedStage);
                    int ms = Integer.getInteger("coopmoves.strongQteAcceptedStallMs", 0);
                    if (ms < 0 || ms > 1000) throw new AssertionError("Invalid accepted-input stall");
                    if (enabled() && ms > 0 && !stalled && lastConsumedStage == 2) {
                        stalled = true;
                        System.out.println("[Strong QTE Trace] Stalling AFTER native accepted stage=2; ms=" + ms);
                        pause(ms);
                    }
                }
            });
            wrapped++;
            if (enabled()) System.out.println("[Strong QTE Trace] Original charged callback index=" + i);
        }
        if (wrapped != 2 || auditIndex < 0) throw new AssertionError("Unexpected input callback inventory: " + wrapped + "/" + auditIndex);
        if (enabled()) System.out.println("[Strong QTE Trace] Network audit index=" + auditIndex + "; wrapped=" + wrapped);
    }

    static Window currentWindow() { return new Window((int)value(FusionClientHandler.class, null, "currentStage"),
        (long)value(FusionClientHandler.class, null, "greenZoneStart")); }
    static boolean accepted(Window window) { return window != null && window.equals(lastConsumedWindow); }
    static void resetHistory() { lastConsumedWindow = null; lastConsumedStage = -1; }
    record Window(int stage, long greenStart) {}

    static void observe(String event) {
        if (enabled()) System.out.println("[Strong QTE Trace] " + event + "; lastConsumedStage=" + lastConsumedStage + "; state=" + state());
    }

    static void serverTick() {
        if (!enabled()) return;
        var sessions = (java.util.Map<?, ?>)value(StrongSlapHandler.class, null, "sessions");
        String current = sessions.values().stream().map(session -> "stage=" + value(session.getClass(), session, "currentStage")
            + "; open=" + value(session.getClass(), session, "qteOpen")).sorted().toList().toString();
        if (!current.equals(lastServerState)) {
            lastServerState = current;
            System.out.println("[Strong QTE Trace] Native server session " + current);
        }
    }

    private static State state() {
        var client = Minecraft.getInstance();
        return new State(System.currentTimeMillis(), ChargedDapClientHandler.getChargedDapKey().isDown(),
            (boolean)value(ChargedDapClientHandler.class, null, "wasKeyPressed"), FusionClientHandler.isQTEOpen(),
            (boolean)value(FusionClientHandler.class, null, "pressedThisWindow"),
            (int)value(FusionClientHandler.class, null, "qteType"), (int)value(FusionClientHandler.class, null, "currentStage"),
            (long)value(FusionClientHandler.class, null, "greenZoneStart"), (long)value(FusionClientHandler.class, null, "greenZoneEnd"),
            com.cooptest.platform.ClientAccess.screen(client) == null ? "none" : com.cooptest.platform.ClientAccess.screen(client).getClass().getSimpleName());
    }
    private static Object value(Class<?> type, Object owner, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }
    private record State(long now, boolean key, boolean wasKey, boolean open, boolean pressed, int type, int stage,
                         long greenStart, long greenEnd, String screen) {}
    private static void pause(int ms) {
        try { Thread.sleep(ms); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new AssertionError(error); }
    }
    private StrongQteTimingAudit() {}
}
