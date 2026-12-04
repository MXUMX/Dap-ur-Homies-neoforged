package com.cooptest.slap.client;

import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.slap.SlapBuryHandler;

public final class SlapBuryClient {
    private static boolean buried;
    private static long canEscapeAt;
    private static boolean lastJumpDown;

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(SlapBuryHandler.BuryStatePayload.ID, (payload, context) ->
            context.client().execute(() -> {
                buried = payload.buried();
                canEscapeAt = System.currentTimeMillis() + Math.clamp(payload.stuckMs(), 0, 15000);
                lastJumpDown = context.client().options.keyJump.isDown();
            }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!buried || client.player == null) return;
            boolean down = client.options.keyJump.isDown();
            if (ClientAccess.screen(client) == null && down && !lastJumpDown && System.currentTimeMillis() >= canEscapeAt) {
                ClientPlayNetworking.send(new SlapBuryHandler.BuryJumpPayload());
            }
            lastJumpDown = down;
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
    }

    public static boolean isBuried() { return buried; }

    private static void reset() {
        buried = false;
        canEscapeAt = 0;
        lastJumpDown = false;
    }

    private SlapBuryClient() {}
}
