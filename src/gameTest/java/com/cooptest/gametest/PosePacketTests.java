package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.GrabMechanic;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class PosePacketTests {
    static final List<String> CASES = List.of("actor_pose", "actor_progress", "actor_throw", "actor_animation",
        "pose_ordinals", "animation_ordinals", "progress_values", "roundtrip", "gates", "disabled", "stale_sender",
        "ready_visual_allowed", "ready_visual_mounted", "ready_visual_dropped");

    static void run(GameTestHelper helper, String feature) {
        var cfg = CoopMovesConfig.get();
        boolean grab = cfg.enableGrab, push = cfg.enablePush;
        try (var actors = new TestPlayers(helper, "pose")) {
            var a = actors.first;
            UUID id = a.getUUID(), other = actors.second.getUUID();
            switch (feature) {
                case "ready_visual_allowed", "ready_visual_mounted", "ready_visual_dropped" -> {
                    PoseNetworking.poseStates.put(id, PoseState.GRAB_READY);
                    boolean allowed = feature.equals("ready_visual_allowed");
                    if (!allowed) {
                        check(helper, GrabMechanic.tryGrab(a, actors.second), "Could not create native grab for late-ready regression");
                        if (feature.equals("ready_visual_dropped")) check(helper, GrabMechanic.tryDrop(a), "Could not drop native grabbed player");
                    }
                    for (var state : List.of(AnimState.GRAB_READY, AnimState.GRAB_READY_IDLE))
                        GameTestPlatform.receive(a, new PoseNetworking.AnimStateSyncPayload(id, state.ordinal()));
                    long received = TestPackets.received(other, PoseNetworking.AnimStateSyncPayload.class).stream()
                        .filter(packet -> packet.playerId().equals(id) && (packet.animStateOrdinal() == AnimState.GRAB_READY.ordinal()
                            || packet.animStateOrdinal() == AnimState.GRAB_READY_IDLE.ordinal())).count();
                    check(helper, received == (allowed ? 2 : 0), "Late ready visual was relayed after authoritative grab readiness ended: " + received);
                    GameTestPlatform.receive(a, new PoseNetworking.AnimStateSyncPayload(id, AnimState.SHIELD.ordinal()));
                    check(helper, TestPackets.received(other, PoseNetworking.AnimStateSyncPayload.class).getLast().animStateOrdinal() == AnimState.SHIELD.ordinal(),
                        "Ready guard suppressed an unrelated existing visual relay");
                }
                case "actor_pose" -> {
                    PoseNetworking.poseStates.put(other, PoseState.GRAB_READY);
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(other, PoseState.PUSH_ACTION.ordinal()));
                    check(helper, PoseNetworking.poseStates.get(other) == PoseState.GRAB_READY && count(id) == 0 && count(other) == 0,
                        "Client changed another player's pose");
                }
                case "actor_progress" -> {
                    PoseNetworking.chargeProgress.put(other, .25f);
                    GameTestPlatform.receive(a, new PoseNetworking.ChargeSyncPayload(other, .75f));
                    check(helper, PoseNetworking.chargeProgress.get(other) == .25f && count(id) == 0 && count(other) == 0,
                        "Client changed another player's charge progress");
                }
                case "actor_throw" -> {
                    GameTestPlatform.receive(a, new PoseNetworking.ThrowAnimPayload(other));
                    check(helper, count(id) == 0 && count(other) == 0, "Client relayed another player's throw animation");
                }
                case "actor_animation" -> {
                    GameTestPlatform.receive(a, new PoseNetworking.AnimStateSyncPayload(other, AnimState.SHIELD.ordinal()));
                    check(helper, count(id) == 0 && count(other) == 0, "Client relayed another player's animation state");
                }
                case "stale_sender" -> {
                    var players = CoopMovesGameTests.testPlayers(helper.getLevel().getServer());
                    var replacement = GameTestPlatform.testPlayer(helper.getLevel(), "replacement", id);
                    players.put(id, replacement);
                    try {
                        GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, PoseState.GRAB_READY.ordinal()));
                        GameTestPlatform.receive(a, new PoseNetworking.ChargeSyncPayload(id, .5f));
                        GameTestPlatform.receive(a, new PoseNetworking.ThrowAnimPayload(id));
                        GameTestPlatform.receive(a, new PoseNetworking.AnimStateSyncPayload(id, AnimState.SHIELD.ordinal()));
                        check(helper, !PoseNetworking.poseStates.containsKey(id) && !PoseNetworking.chargeProgress.containsKey(id)
                            && count(id) == 0 && count(other) == 0, "Superseded player session mutated or relayed state");
                    } finally { players.put(id, a); }
                }
                case "pose_ordinals" -> {
                    for (int ordinal : new int[]{-1, PoseState.values().length, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                        GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, ordinal));
                        check(helper, !PoseNetworking.poseStates.containsKey(id) && count(id) == 0 && count(other) == 0,
                            "Invalid pose ordinal mutated or relayed state: " + ordinal);
                    }
                }
                case "animation_ordinals" -> {
                    for (int ordinal : new int[]{-1, AnimState.values().length, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                        GameTestPlatform.receive(a, new PoseNetworking.AnimStateSyncPayload(id, ordinal));
                        check(helper, count(id) == 0 && count(other) == 0, "Invalid animation ordinal was relayed: " + ordinal);
                    }
                }
                case "progress_values" -> {
                    PoseNetworking.chargeProgress.put(id, .25f);
                    for (float progress : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -.1f, -2f, 1.01f, Float.MAX_VALUE}) {
                        GameTestPlatform.receive(a, new PoseNetworking.ChargeSyncPayload(id, progress));
                        check(helper, PoseNetworking.chargeProgress.get(id) == .25f && count(id) == 0 && count(other) == 0,
                            "Invalid progress mutated or relayed state: " + progress);
                    }
                }
                case "roundtrip" -> {
                    cfg.enableGrab = true;
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, PoseState.GRAB_READY.ordinal()));
                    check(helper, PoseNetworking.poseStates.get(id) == PoseState.GRAB_READY
                        && TestPackets.received(id, PoseNetworking.PoseSyncPayload.class).size() == 1
                        && TestPackets.received(other, PoseNetworking.PoseSyncPayload.class).size() == 1, "Legitimate pose did not reach sender and observer");
                    for (float progress : new float[]{0f, .5f, 1f, -1f}) {
                        GameTestPlatform.receive(a, new PoseNetworking.ChargeSyncPayload(id, progress));
                        var packets = TestPackets.received(other, PoseNetworking.ChargeSyncPayload.class);
                        check(helper, PoseNetworking.chargeProgress.get(id) == progress && packets.getLast().progress() == progress,
                            "Legitimate progress/sentinel did not relay: " + progress);
                    }
                    GameTestPlatform.receive(a, new PoseNetworking.ThrowAnimPayload(id));
                    GameTestPlatform.receive(a, new PoseNetworking.AnimStateSyncPayload(id, AnimState.GRAB_READY.ordinal()));
                    check(helper, TestPackets.received(other, PoseNetworking.ThrowAnimPayload.class).size() == 1
                        && TestPackets.received(other, PoseNetworking.AnimStateSyncPayload.class).size() == 1
                        && TestPackets.received(id, PoseNetworking.ThrowAnimPayload.class).isEmpty()
                        && TestPackets.received(id, PoseNetworking.AnimStateSyncPayload.class).isEmpty(), "Legitimate visual relay echoed or disappeared");
                }
                case "gates" -> {
                    cfg.enablePush = true;
                    a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, PoseState.PUSH_IDLE.ordinal()));
                    check(helper, PoseNetworking.poseStates.get(id) != PoseState.PUSH_IDLE, "Occupied main hand entered push pose");
                    a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    ChargedDapHandler.setBlockingAnimation(id, 1_000);
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, PoseState.GRAB_READY.ordinal()));
                    check(helper, PoseNetworking.poseStates.get(id) != PoseState.GRAB_READY, "Blocking interaction entered grab pose");
                    check(helper, TestPackets.received(id, PoseNetworking.PoseSyncPayload.class).size() == 2
                        && TestPackets.received(other, PoseNetworking.PoseSyncPayload.class).isEmpty(), "Rejected pose was not corrected only to its sender");
                }
                case "disabled" -> {
                    cfg.enableGrab = false;
                    cfg.enablePush = false;
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, PoseState.GRAB_READY.ordinal()));
                    GameTestPlatform.receive(a, new PoseNetworking.PoseSyncPayload(id, PoseState.PUSH_IDLE.ordinal()));
                    check(helper, PoseNetworking.poseStates.get(id) != PoseState.GRAB_READY && PoseNetworking.poseStates.get(id) != PoseState.PUSH_IDLE
                        && TestPackets.received(other, PoseNetworking.PoseSyncPayload.class).isEmpty(), "Disabled interaction accepted a ready pose");
                }
                default -> throw new IllegalArgumentException(feature);
            }
            System.out.println("[Pose Packet Audit] " + feature + " passed");
            helper.succeed();
        } catch (RuntimeException exception) {
            exception.printStackTrace();
            throw new IllegalStateException("Pose packet " + feature + " failed: " + exception, exception);
        } finally {
            cfg.enableGrab = grab;
            cfg.enablePush = push;
        }
    }

    private static int count(UUID id) { return TestPackets.received(id, CustomPacketPayload.class).size(); }
    private PosePacketTests() {}
}
