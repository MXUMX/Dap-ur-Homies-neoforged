package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DapSessionManager;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import com.cooptest.highfive.ReadyPushHandler;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Accepted readiness handoff must complete a dap, not merely deliver a result packet. */
final class ReadyChargeTests {
    static final List<String> CASES = List.of("grab_rejected", "push_handoff", "push_complete",
        "active_push", "mid_push", "rejected_item", "rejected_cooldown", "late_pose", "pending_pose",
        "stale_start", "stale_release", "arm_cleanup", "normal_control");
    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "ready-charge-" + feature);
        var cfg = CoopMovesConfig.get(); long beforeWindow = cfg.dapChargeWindowMs;
        try {
            var a = actors.first; var b = actors.second; var id = a.getUUID();
            if (feature.equals("stale_start") || feature.equals("stale_release")) {
                if (feature.equals("stale_release")) start(a);
                Long charge = ChargedDapHandler.chargeStartTime.get(id);
                var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
                lookup.put(id, GameTestPlatform.testPlayer(a.level(), "replacement", id));
                try {
                    if (feature.equals("stale_start")) start(a); else release(a);
                    check(helper, java.util.Objects.equals(ChargedDapHandler.chargeStartTime.get(id), charge)
                        && !ChargedDapHandler.waitingForPartner.containsKey(id), "Superseded player instance changed charge state");
                } finally { lookup.put(id, a); }
                passed(helper, feature); actors.close(); return;
            }
            if (feature.equals("late_pose") || feature.equals("pending_pose")) {
                start(a); start(b);
                if (feature.equals("pending_pose")) release(a);
                for (var state : List.of(PoseState.GRAB_READY, PoseState.PUSH_IDLE)) {
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, state.ordinal()));
                    check(helper, PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE) == PoseState.NONE
                        && ChargedDapHandler.isCharging(id), "Ready-pose packet interrupted an accepted/pending charge");
                }
                if (feature.equals("pending_pose")) check(helper, b.getUUID().equals(ChargedDapHandler.waitingForPartner.get(id)), "Late pose stole pending pair");
                passed(helper, feature); actors.close(); return;
            }
            if (!feature.equals("normal_control")) {
                boolean pushing = feature.startsWith("push") || feature.equals("arm_cleanup") || feature.equals("mid_push")
                    || feature.equals("rejected_item") || feature.equals("rejected_cooldown");
                if (pushing) {
                    invoke(ReadyPushHandler.class, "arm", new Class<?>[]{ServerPlayer.class}, a);
                    input(a, true);
                } else PoseNetworking.broadcastPoseChange(a.level().getServer(), id, PoseState.GRAB_READY);
            }
            if (feature.equals("active_push")) PoseNetworking.broadcastPoseChange(a.level().getServer(), id, PoseState.PUSH_ACTION);
            if (feature.equals("mid_push")) {
                map("pushingUntil").put(id, System.currentTimeMillis() + 10_000);
                PoseNetworking.broadcastAnimState(a, AnimState.PUSHING.ordinal());
            }
            if (feature.equals("rejected_item")) a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            if (feature.equals("rejected_cooldown")) ChargedDapHandler.cooldowns.put(id, System.currentTimeMillis() + 8000);
            PoseState initial = PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE);
            long immunity = System.currentTimeMillis();
            if (feature.equals("push_handoff")) {
                com.cooptest.PushInteractionHandler.pushImmunity.put(id, immunity);
                com.cooptest.PushInteractionHandler.lastJumpTime.put(id, immunity);
                map("lastJumpTime").put(id, immunity);
                map(com.cooptest.PushInteractionHandler.class, "cooldowns").put(id, immunity);
            }
            start(a);
            if (List.of("grab_rejected", "active_push", "mid_push", "rejected_item", "rejected_cooldown").contains(feature)) {
                check(helper, !ChargedDapHandler.isCharging(id) && PoseNetworking.poseStates.get(id) == initial,
                    "Rejected charge stole an active action/readiness");
                if (initial == PoseState.PUSH_IDLE) check(helper, ReadyPushHandler.isArmed(id), "Rejected charge disarmed the current push");
                passed(helper, feature); actors.close(); return;
            }
            check(helper, ChargedDapHandler.isCharging(id) && PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE) == PoseState.NONE,
                "Accepted charge did not leave its passive ready pose: charge=" + ChargedDapHandler.isCharging(id)
                    + ", pose=" + PoseNetworking.poseStates.get(id) + ", grabbed=" + com.cooptest.GrabActionLock.isInGrab(id)
                    + ", raised=" + com.cooptest.HighFiveHandler.hasHandRaised(id) + ", blocking=" + com.cooptest.HighFiveHandler.isInBlockingAnimation(id));
            check(helper, !ReadyPushHandler.isArmed(id), "Accepted charge retained push arming");
            if (feature.equals("push_handoff")) check(helper, java.util.Objects.equals(com.cooptest.PushInteractionHandler.pushImmunity.get(id), immunity)
                && java.util.Objects.equals(com.cooptest.PushInteractionHandler.lastJumpTime.get(id), immunity)
                && java.util.Objects.equals(map("lastJumpTime").get(id), immunity)
                && java.util.Objects.equals(map(com.cooptest.PushInteractionHandler.class, "cooldowns").get(id), immunity),
                "Readiness handoff removed unrelated immunity/jump/cooldown history");
            if (feature.equals("arm_cleanup")) {
                input(a, false);
                invoke(ReadyPushHandler.class, "tick", new Class<?>[]{MinecraftServer.class}, a.level().getServer());
                check(helper, PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE) == PoseState.NONE,
                    "Late push-input release restored grab-ready during charge");
            }
            if (feature.endsWith("complete") || feature.equals("normal_control")) {
                cfg.dapChargeWindowMs = 1_000_000;
                start(b);
                long now = System.currentTimeMillis();
                ChargedDapHandler.chargeStartTime.put(id, now - 500_000);
                ChargedDapHandler.chargeStartTime.put(b.getUUID(), now - 500_000);
                release(a); release(b);
                invoke(DapSessionManager.class, "tick", new Class<?>[]{MinecraftServer.class}, a.level().getServer());
                check(helper, TestPackets.received(id, ChargedDapHandler.DapResultPayload.class).size() == 1, "Handoff did not resolve a pair");
                var midpoint = a.position().add(b.position()).scale(.5).add(0, 1.3, 0);
                var expected = new ClientboundSoundPacket(Holder.direct(SoundEvents.PLAYER_ATTACK_WEAK), SoundSource.PLAYERS,
                    midpoint.x, midpoint.y, midpoint.z, .9f, 1.1f, 0);
                TestPackets.watch(id);
                long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(2200);
                helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= until, "Waiting for original dap completion")).thenExecute(() -> {
                    try {
                        check(helper, TestPackets.packets(id, ClientboundSoundPacket.class).stream().filter(p -> p.getSound().value().location()
                            .equals(SoundEvents.PLAYER_ATTACK_WEAK.location()) && p.getX() == expected.getX() && p.getY() == expected.getY()
                            && p.getZ() == expected.getZ()).count() == 1, "Accepted ready-charge pair did not deliver its own delayed dap impact once");
                        check(helper, TestPackets.received(id, PoseNetworking.AnimStateSyncPayload.class).stream()
                            .filter(p -> p.playerId().equals(id) && p.animStateOrdinal() == 0).count() == 1, "Accepted ready-charge pair did not reset once after entry");
                        passed(helper, feature);
                    } finally { actors.close(); }
                }); return;
            }
            passed(helper, feature); actors.close();
        } catch (Throwable error) { actors.close(); throw error; }
        finally { cfg.dapChargeWindowMs = beforeWindow; }
    }
    private static void start(ServerPlayer player) { GameTestPlatform.receive(player, new ChargedDapHandler.ChargeStartPayload()); }
    private static void release(ServerPlayer player) { GameTestPlatform.receive(player, new ChargedDapHandler.ChargeReleasePayload()); }
    private static void input(ServerPlayer player, boolean shift) { GameTestPlatform.receive(player, new ReadyPushHandler.PushInputPayload(shift, false)); }
    private static Map<java.util.UUID, Long> map(String name) { return map(ReadyPushHandler.class, name); }
    @SuppressWarnings("unchecked") private static Map<java.util.UUID, Long> map(Class<?> owner, String name) {
        try { var field = owner.getDeclaredField(name); field.setAccessible(true); return (Map<java.util.UUID, Long>)field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void invoke(Class<?> owner, String name, Class<?>[] types, Object... args) {
        try { var method = owner.getDeclaredMethod(name, types); method.setAccessible(true); method.invoke(null, args); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Ready Charge Audit] " + feature + " passed"); helper.succeed(); }
    private ReadyChargeTests() {}
}
