package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import java.util.ArrayDeque;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;

/** Bounded passive records; no console I/O on the input/receipt path. */
public final class FireInputObservations {
    private static final ArrayDeque<String> events = new ArrayDeque<>();

    public static synchronized void record(String kind, String detail) {
        if (!Boolean.getBoolean("coopmoves.fireDapInputAudit")) return;
        if (events.size() == 24) events.removeFirst();
        events.addLast(System.currentTimeMillis() + " " + kind + " " + detail);
    }
    public static synchronized String snapshot() { return String.join("\n", events); }
    public static void serverPress(String stage, ServerPlayer player) {
        if (!Boolean.getBoolean("coopmoves.fireDapInputAudit")) return;
        record("server-press-" + stage, player.getName().getString() + " " + serverState(player));
    }
    public static void chargeRelease(String stage, ServerPlayer player) {
        if (!Boolean.getBoolean("coopmoves.fireDapInputAudit")) return;
        record("charge-release-" + stage, player.getName().getString() + " pos=" + player.position() + ", yaw=" + player.getYRot()
            + ", charge=" + ChargedDapHandler.getChargePercent(player.getUUID()) + ", fire=" + ChargedDapHandler.getFireLevel(player.getUUID())
            + ", known=" + player.getKnownMovement());
    }
    static String serverState(ServerPlayer player) {
        Object qte = ((Map<?, ?>)field(ChargedDapHandler.class, null, "fireComboQTEs")).get(player.getUUID());
        return "pos=" + player.position() + ", hit=" + ((Map<?, ?>)field(ChargedDapHandler.class, null, "inFireDapHit")).get(player.getUUID())
            + (qte == null ? ", qte=closed" : ", opens=" + field(qte.getClass(), qte, "opensAt")
                + ", closes=" + field(qte.getClass(), qte, "closesAt")
                + ", pressed=" + field(qte.getClass(), qte, "pressedA") + "/" + field(qte.getClass(), qte, "pressedB")
                + ", burned=" + field(qte.getClass(), qte, "burned") + ", done=" + field(qte.getClass(), qte, "done"));
    }
    private static Object field(Class<?> type, Object owner, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private FireInputObservations() {}
}
