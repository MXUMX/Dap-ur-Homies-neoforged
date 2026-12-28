package com.cooptest.gametest;

import com.cooptest.HighFiveHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.SikeFollowUpHandler;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Immediate server ownership boundaries; timed entry/damage belong to SikeInputAudit. */
final class SikeFollowUpTests {
    static final List<String> CASES = List.of("pending", "owned_stun", "ordinary_stun", "cancel");
    static void run(GameTestHelper helper, String feature) {
        try (var actors = new TestPlayers(helper, "sike-" + feature)) {
            var a = actors.first; var b = actors.second; var server = a.level().getServer();
            if (!feature.equals("ordinary_stun")) {
                SikeFollowUpHandler.onSikeExecuted(a, b);
                check(helper, !SikeFollowUpHandler.ownsFreeze(a.getUUID()) && !SikeFollowUpHandler.ownsFreeze(b.getUUID()), "An unanswered prompt owns freeze");
                if (feature.equals("pending")) { helper.succeed(); return; }
                GameTestPlatform.receive(a, new SikeFollowUpHandler.SikePressPayload());
                check(helper, SikeFollowUpHandler.ownsFreeze(a.getUUID()) && SikeFollowUpHandler.ownsFreeze(b.getUUID())
                    && !SikeFollowUpHandler.ownsFreeze(UUID.randomUUID()), "Follow-up freeze ownership differs");
                if (feature.equals("cancel")) {
                    SikeFollowUpHandler.onPlayerLeave(b.getUUID(), server);
                    check(helper, !SikeFollowUpHandler.ownsFreeze(a.getUUID()) && !SikeFollowUpHandler.ownsFreeze(b.getUUID()), "Cancelled follow-up retains freeze ownership");
                    check(helper, TestPackets.received(b.getUUID(), HighFiveHandler.FreezeStatePayload.class).stream()
                        .anyMatch(p -> p.playerId().equals(b.getUUID()) && !p.frozen()), "Cancellation did not release victim freeze");
                    helper.succeed(); return;
                }
            }
            var freezes = TestPackets.received(b.getUUID(), HighFiveHandler.FreezeStatePayload.class);
            var animations = TestPackets.received(b.getUUID(), PoseNetworking.AnimStateSyncPayload.class);
            int beforeFreeze = freezes.size(), beforeAnimation = animations.size();
            stunEnds().put(b.getUUID(), System.currentTimeMillis() - 1);
            for (var listener : com.cooptest.platform.ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
            freezes = TestPackets.received(b.getUUID(), HighFiveHandler.FreezeStatePayload.class);
            animations = TestPackets.received(b.getUUID(), PoseNetworking.AnimStateSyncPayload.class);
            boolean thawed = freezes.subList(beforeFreeze, freezes.size()).stream().anyMatch(p -> p.playerId().equals(b.getUUID()) && !p.frozen());
            boolean reset = animations.subList(beforeAnimation, animations.size()).stream().anyMatch(p -> p.playerId().equals(b.getUUID()) && p.animStateOrdinal() == 0);
            boolean ordinary = feature.equals("ordinary_stun");
            check(helper, thawed == ordinary, "Old stun expiration changed the wrong freeze owner");
            check(helper, reset == ordinary, "Old animation reset changed the wrong freeze owner");
            helper.succeed();
        }
    }
    @SuppressWarnings("unchecked")
    private static Map<UUID, Long> stunEnds() {
        try { var field = HighFiveHandler.class.getDeclaredField("sikeStunEnd"); field.setAccessible(true); return (Map<UUID, Long>)field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private SikeFollowUpTests() {}
}
