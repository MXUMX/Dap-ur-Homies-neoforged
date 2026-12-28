package com.cooptest.gametest;

import com.cooptest.ClapHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import net.minecraft.gametest.framework.GameTestHelper;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class ClapTests {
    static void run(GameTestHelper helper, boolean busy) {
        var actors = new TestPlayers(helper, busy ? "clap-ready" : "clap-idle");
        var player = actors.first;
        try {
            PoseNetworking.poseStates.put(player.getUUID(), busy ? PoseState.GRAB_READY : PoseState.NONE);
            GameTestPlatform.receive(player, new ClapHandler.ClapRequestPayload());
            helper.runAfterDelay(6, () -> {
                try {
                    boolean clapped = TestPackets.received(player.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
                        .anyMatch(packet -> packet.playerId().equals(player.getUUID()) && packet.animStateOrdinal() == AnimState.CLAP.ordinal());
                    check(helper, clapped != busy, busy ? "Clap overwrote active grab/catch readiness" : "Idle clap was rejected");
                    helper.succeed();
                } finally { actors.close(); }
            });
        } catch (RuntimeException | Error error) { actors.close(); throw error; }
    }
    private ClapTests() {}
}
