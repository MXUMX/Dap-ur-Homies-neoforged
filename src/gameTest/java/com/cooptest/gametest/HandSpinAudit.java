package com.cooptest.gametest;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.platform.ClientInputs;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.spin.HandSpinHandler;
import com.cooptest.spin.client.HandSpinClientHandler;
import com.cooptest.spin.client.HandSpinRenderSync;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Opt-in observations only: receiver delegates and gameplay clocks/input are unchanged. */
final class HandSpinAudit {
    private static boolean installed;
    private static String lastServer = "", lastClient = "";
    private static int serverLines, clientLines;
    static boolean enabled() { return Boolean.getBoolean("coopmoves.handSpinTrace"); }
    static void server(MinecraftServer server, int phase) {
        if (!enabled() || phase < 9 || phase > 11) return;
        if (!installed) {
            installed = true;
            wrap(HandSpinHandler.HandSpinFHoldPayload.ID);
            wrap(PoseNetworking.PoseSyncPayload.ID);
            wrap(PoseNetworking.AnimStateSyncPayload.ID);
        }
        String state = "phase=" + phase + "; " + serverPlayer(server.getPlayerList().getPlayerByName("AuditHost"))
            + "; " + serverPlayer(server.getPlayerList().getPlayerByName("AuditGuest"));
        if (!state.equals(lastServer) && serverLines++ < 500) System.out.println("[Hand Spin Trace] Server " + state);
        lastServer = state;
    }
    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> void wrap(CustomPacketPayload.Type<T> type) {
        var handlers = (Map<Identifier, ServerPlayNetworking.PlayPayloadHandler<?>>)field(ServerPlayNetworking.class, "HANDLERS");
        var delegate = (ServerPlayNetworking.PlayPayloadHandler<T>)handlers.get(type.id());
        if (delegate == null) throw new AssertionError("Hand-spin trace missing original receiver " + type.id());
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            if (serverLines++ < 500) System.out.println("[Hand Spin Trace] Receiver before " + payload + "; " + serverPlayer(context.player()));
            delegate.receive(payload, context);
            if (serverLines++ < 500) System.out.println("[Hand Spin Trace] Receiver after " + payload + "; " + serverPlayer(context.player()));
        });
    }
    static void client(Minecraft client, String action) {
        if (!enabled() || !(action.startsWith("handspin") || action.startsWith("bros"))) return;
        String state = action + "; " + clientDetail(client);
        if (!state.equals(lastClient) && clientLines++ < 500) System.out.println("[Hand Spin Trace] Client " + state);
        lastClient = state;
    }
    static String clientDetail(Minecraft client) {
        if (client.player == null) return "player=null";
        UUID id = client.player.getUUID();
        return "spin=" + HandSpinClientHandler.isLocalPlayerSpinning() + ", track=" + HandSpinRenderSync.isActive()
            + ", pose=" + PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE)
            + ", held=" + client.player.getMainHandItem() + ", yaw=" + client.player.getYRot()
            + ", gWasHeld=" + field(HandSpinClientHandler.class, "gWasHeld") + ", rawG=" + ClientInputs.keyDown(71)
            + ", signalTicks=" + field(HandSpinClientHandler.class, "ticksSinceServerSignal");
    }
    static String serverDetail(MinecraftServer server) {
        return serverPlayer(server.getPlayerList().getPlayerByName("AuditHost")) + "; "
            + serverPlayer(server.getPlayerList().getPlayerByName("AuditGuest"));
    }
    private static String serverPlayer(ServerPlayer player) {
        if (player == null) return "player=null";
        UUID id = player.getUUID();
        var ready = (Map<?, ?>)field(HandSpinHandler.class, "readyFHoldStart");
        var held = (java.util.Set<?>)field(HandSpinHandler.class, "fHeld");
        return player.getName().getString() + "{pose=" + PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE)
            + ", fHeld=" + held.contains(id) + ", readyAge=" + (ready.get(id) instanceof Long start ? System.currentTimeMillis() - start : -1)
            + ", session=" + HandSpinHandler.isInSession(id) + ", held=" + player.getMainHandItem()
            + ", yaw=" + player.getYRot() + ", pos=" + player.position() + "}";
    }
    private static Object field(Class<?> owner, String name) {
        try { var field = owner.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private HandSpinAudit() {}
}
