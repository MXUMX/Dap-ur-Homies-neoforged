package com.cooptest.gametest;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ServerPlayNetworking;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tests both direct registered callbacks (exceptions cannot be swallowed) and native transport. */
final class PosePacketClientAudit {
    private static PoseState poseBefore;
    private static Float progressBefore;
    private static CoopAnimationHandler.AnimState animationBefore;
    private static final UUID fenceId = UUID.randomUUID();

    static void tick(Minecraft client, int tick) {
        if (tick == 780) {
            UUID id = client.player.getUUID();
            poseBefore = PoseNetworking.poseStates.get(id);
            progressBefore = PoseNetworking.chargeProgress.get(id);
            animationBefore = CoopAnimationHandler.getAnimState(id);
            var malformed = new ArrayList<CustomPacketPayload>();
            for (int ordinal : new int[]{-1, PoseState.values().length, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                malformed.add(new PoseNetworking.PoseSyncPayload(id, ordinal));
            }
            for (int ordinal : new int[]{-1, CoopAnimationHandler.AnimState.values().length, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                malformed.add(new PoseNetworking.AnimStateSyncPayload(id, ordinal));
            }
            for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -.1f, -2f, 1.01f, Float.MAX_VALUE}) {
                malformed.add(new PoseNetworking.ChargeSyncPayload(id, value));
            }
            for (var payload : malformed) receive(client, payload);
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                for (var payload : malformed) ServerPlayNetworking.send(player, payload);
                ServerPlayNetworking.send(player, new PoseNetworking.ChargeSyncPayload(fenceId, -1f));
            });
        }
        if (tick == 790) {
            UUID id = client.player.getUUID();
            for (int ordinal : new int[]{-1, CoopAnimationHandler.AnimState.values().length, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                CoopAnimationHandler.setAnimStateFromNetwork(client.player, ordinal);
            }
            if (!Objects.equals(poseBefore, PoseNetworking.poseStates.get(id))
                    || !Objects.equals(progressBefore, PoseNetworking.chargeProgress.get(id))
                    || animationBefore != CoopAnimationHandler.getAnimState(id)) {
                throw new AssertionError("Malformed pose/animation/progress changed client state");
            }
            if (PoseNetworking.chargeProgress.getOrDefault(fenceId, 0f) != -1f) throw new AssertionError("Native malformed-packet delivery marker did not arrive");
            PoseNetworking.chargeProgress.remove(fenceId);
            System.out.println("[Client Audit] Malformed pose/animation/progress ignored through callbacks and fenced native transport");
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> void receive(Minecraft client, T payload) {
        try {
            var field = ClientPlayNetworking.class.getDeclaredField("HANDLERS");
            field.setAccessible(true);
            var handler = (ClientPlayNetworking.PlayPayloadHandler<T>)((Map<?, ?>)field.get(null)).get(payload.type().id());
            if (handler == null) throw new AssertionError("Client receiver missing for " + payload.type());
            handler.receive(payload, new ClientPlayNetworking.Context() {
                public Minecraft client() { return client; }
                public net.minecraft.client.player.LocalPlayer player() { return client.player; }
                public com.cooptest.platform.PacketSender responseSender() { return ClientPlayNetworking::send; }
            });
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private PosePacketClientAudit() {}
}
