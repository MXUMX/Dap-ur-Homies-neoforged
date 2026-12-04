package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DapSessionManager;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.highfive.HighFiveShakeHandler;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class ChargedDapTests {
    static final List<String> CASES = List.of("entry", "disabled", "repeat_start", "repeat_release", "frozen_charge",
        "expired_release", "partner_cleanup", "null_cancel", "spectator", "mounted", "handshake",
        "timeout", "missing_waiter", "reserved_pair", "triple_entry", "released_fire",
        "tier0", "tier1", "tier2", "tier3", "rejection_sync", "runtime_disable");

    static void run(GameTestHelper helper, String feature) {
        var cfg = CoopMovesConfig.get();
        boolean enabled = cfg.enableDap;
        boolean slapEnabled = cfg.enableSlap;
        long chargeWindow = cfg.dapChargeWindowMs, releaseWindow = cfg.dapReleaseWindowMs, perfectWindow = cfg.dapPerfectWindowMs;
        cfg.enableDap = true;
        cfg.dapChargeWindowMs = 1_000_000;
        cfg.dapReleaseWindowMs = 500_000;
        cfg.dapPerfectWindowMs = 85;
        try (var actors = new TestPlayers(helper, "dap")) {
            var a = actors.first;
            var b = actors.second;
            UUID id = a.getUUID(), partner = b.getUUID();
            switch (feature) {
                case "entry" -> {
                    a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                    start(a);
                    check(helper, !ChargedDapHandler.isCharging(id), "Item-holding player entered charged dap");
                    check(helper, TestPackets.received(id, ChargedDapHandler.ChargeSyncPayload.class).stream()
                        .anyMatch(p -> p.playerId().equals(id) && !p.isCharging()), "Item rejection did not cancel optimistic client charge");
                    a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    start(a);
                    check(helper, ChargedDapHandler.isCharging(id), "Empty-handed player could not charge");
                    check(helper, TestPackets.received(partner, ChargedDapHandler.ChargeSyncPayload.class).stream()
                        .anyMatch(p -> p.playerId().equals(id) && p.isCharging()), "Nearby partner did not receive charge start");
                }
                case "disabled" -> {
                    cfg.enableSlap = false;
                    cfg.enableDap = false;
                    start(a);
                    check(helper, !ChargedDapHandler.isCharging(id), "Disabled dap accepted start packet");
                    cfg.enableDap = true;
                    start(a);
                    cfg.enableDap = false;
                    release(a);
                    check(helper, ChargedDapHandler.waitingForPartner.isEmpty(), "Disabled dap accepted release packet");
                }
                case "repeat_start" -> {
                    start(a);
                    ChargedDapHandler.chargeStartTime.put(id, System.currentTimeMillis() - 200_000);
                    long original = ChargedDapHandler.chargeStartTime.get(id);
                    start(a);
                    check(helper, ChargedDapHandler.chargeStartTime.get(id) == original, "Repeat start reset an active charge");
                }
                case "repeat_release" -> {
                    prepare(a, b, .2f, .2f);
                    release(a);
                    long original = System.currentTimeMillis() - 100;
                    ChargedDapHandler.releaseTime.put(id, original);
                    release(a);
                    check(helper, ChargedDapHandler.releaseTime.get(id) == original, "Repeat release extended the matching window");
                }
                case "frozen_charge" -> {
                    prepare(a, b, .1f, 1f);
                    release(a);
                    check(helper, ChargedDapHandler.waitingForPartner.get(id).equals(partner), "First release did not wait for partner");
                    // Advance charge clocks consistently without sleeping through the real release window.
                    ChargedDapHandler.chargeStartTime.compute(id, (key, time) -> time - 400_000);
                    ChargedDapHandler.chargeStartTime.compute(partner, (key, time) -> time - 400_000);
                    ChargedDapHandler.releaseTime.compute(id, (key, time) -> time - 400_000);
                    release(b);
                    result(helper, a, b, 1);
                }
                case "expired_release" -> {
                    prepare(a, b, .2f, .2f);
                    release(a);
                    ChargedDapHandler.releaseTime.put(id, System.currentTimeMillis() - cfg.dapReleaseWindowMs - 1_000);
                    release(b);
                    check(helper, TestPackets.received(id, ChargedDapHandler.DapResultPayload.class).isEmpty(), "Expired release matched before maintenance tick");
                    check(helper, !ChargedDapHandler.isCharging(id) && !ChargedDapHandler.isCharging(partner), "Expired pair retained charge state");
                    check(helper, !ChargedDapHandler.waitingForPartner.containsKey(id), "Expired pair retained pending waiter");
                }
                case "partner_cleanup" -> {
                    prepare(a, b, .2f, .2f);
                    release(a);
                    PlayerCleanupHandler.cleanup(b);
                    check(helper, !ChargedDapHandler.waitingForPartner.containsKey(id) && !ChargedDapHandler.releaseTime.containsKey(id), "Partner cleanup retained inverse pending release");
                    check(helper, !ChargedDapHandler.isCharging(id), "Partner cleanup left waiter charging");
                    check(helper, TestPackets.received(id, ChargedDapHandler.ChargeSyncPayload.class).stream()
                        .anyMatch(p -> p.playerId().equals(id) && !p.isCharging()), "Partner cleanup did not notify surviving waiter");
                }
                case "null_cancel" -> ChargedDapHandler.broadcastChargeCancel(null);
                case "rejection_sync" -> {
                    ChargedDapHandler.cooldowns.put(id, System.currentTimeMillis() + 8_000);
                    start(a);
                    check(helper, !ChargedDapHandler.isCharging(id), "Server cooldown allowed charge");
                    check(helper, TestPackets.received(id, ChargedDapHandler.ChargeSyncPayload.class).stream()
                        .anyMatch(p -> p.playerId().equals(id) && !p.isCharging()), "Server cooldown did not cancel optimistic client charge");
                    int animation = com.cooptest.client.CoopAnimationHandler.AnimState.DAP_CHARGING.ordinal();
                    GameTestPlatform.receive(a, new com.cooptest.PoseNetworking.AnimStateSyncPayload(id, animation));
                    check(helper, TestPackets.received(partner, com.cooptest.PoseNetworking.AnimStateSyncPayload.class).stream()
                        .noneMatch(p -> p.animStateOrdinal() == animation), "Late charge animation resurrected a rejected gesture for observers");
                    ChargedDapHandler.cooldowns.remove(id);
                    start(a);
                    GameTestPlatform.receive(a, new com.cooptest.PoseNetworking.AnimStateSyncPayload(id, animation));
                    check(helper, TestPackets.received(partner, com.cooptest.PoseNetworking.AnimStateSyncPayload.class).stream()
                        .anyMatch(p -> p.animStateOrdinal() == animation), "Accepted charge animation was not relayed");
                }
                case "runtime_disable" -> {
                    prepare(a, b, .2f, .2f);
                    release(a);
                    cfg.enableDap = false;
                    release(b);
                    check(helper, !ChargedDapHandler.isCharging(id) && !ChargedDapHandler.isCharging(partner)
                        && !ChargedDapHandler.waitingForPartner.containsKey(id), "Runtime disable retained pending pair");
                }
                case "timeout", "missing_waiter" -> {
                    prepare(a, b, .2f, .2f);
                    release(a);
                    UUID waiter = id;
                    if (feature.equals("missing_waiter")) {
                        waiter = UUID.randomUUID();
                        ChargedDapHandler.waitingForPartner.remove(id);
                        ChargedDapHandler.waitingForPartner.put(waiter, partner);
                        ChargedDapHandler.releaseTime.remove(id);
                        ChargedDapHandler.chargeStartTime.put(waiter, System.currentTimeMillis() - 200_000);
                    }
                    ChargedDapHandler.releaseTime.put(waiter, System.currentTimeMillis() - cfg.dapReleaseWindowMs - 1_000);
                    tick(a);
                    check(helper, !ChargedDapHandler.waitingForPartner.containsKey(waiter)
                        && !ChargedDapHandler.releaseTime.containsKey(waiter)
                        && !ChargedDapHandler.isCharging(waiter) && !ChargedDapHandler.isCharging(partner), "Timeout retained pending pair state");
                }
                case "released_fire" -> {
                    prepare(a, b, 1f, 1f);
                    a.setDeltaMovement(.2, 0, 0);
                    ChargedDapHandler.fireLevel.put(id, .2f);
                    ChargedDapHandler.fireStartTime.put(id, System.currentTimeMillis() - 20_000);
                    release(a);
                    tick(a);
                    check(helper, ChargedDapHandler.getFireLevel(id) == .2f, "Fire continued building after release");
                }
                case "reserved_pair", "triple_entry" -> {
                    prepare(a, b, .2f, .2f);
                    if (feature.equals("reserved_pair")) release(a);
                    var third = actors.add("dap-third");
                    third.setPos(a.getX(), a.getY(), a.getZ());
                    third.setYRot(-90);
                    start(third);
                    ChargedDapHandler.chargeStartTime.put(third.getUUID(), System.currentTimeMillis() - 200_000);
                    release(third);
                    if (feature.equals("reserved_pair")) {
                        check(helper, ChargedDapHandler.isCharging(id) && ChargedDapHandler.isCharging(partner)
                            && partner.equals(ChargedDapHandler.waitingForPartner.get(id)), "Third player stole a pending pair");
                    } else {
                        for (var player : List.of(a, b, third)) {
                            check(helper, !ChargedDapHandler.isCharging(player.getUUID())
                                && ChargedDapHandler.cooldowns.containsKey(player.getUUID()), "Unreserved triple dap did not resolve all players");
                        }
                    }
                }
                case "spectator" -> {
                    prepare(a, b, .2f, .2f);
                    b.setGameMode(GameType.SPECTATOR);
                    release(a);
                    check(helper, !ChargedDapHandler.waitingForPartner.containsKey(id), "Spectator selected as charged-dap partner");
                    start(b);
                    check(helper, !ChargedDapHandler.isCharging(partner), "Spectator retained or started a charge");
                }
                case "mounted" -> {
                    check(helper, a.startRiding(b, true, true), "Fixture failed to mount player");
                    start(a);
                    start(b);
                    check(helper, !ChargedDapHandler.isCharging(id) && !ChargedDapHandler.isCharging(partner), "Mounted pair entered charged dap");
                }
                case "handshake" -> {
                    try {
                        var method = HighFiveShakeHandler.class.getDeclaredMethod("startHandshake", ServerPlayer.class, ServerPlayer.class, long.class);
                        method.setAccessible(true);
                        method.invoke(null, a, b, System.currentTimeMillis());
                    } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
                    check(helper, HighFiveShakeHandler.isInHandshake(id), "Fixture did not start handshake");
                    start(a);
                    check(helper, !ChargedDapHandler.isCharging(id), "Handshake participant entered charged dap");
                }
                case "tier0", "tier1", "tier2", "tier3" -> {
                    int tier = Integer.parseInt(feature.substring(4));
                    float charge = new float[]{.2f, .5f, .8f, 1f}[tier];
                    prepare(a, b, charge, charge);
                    release(a);
                    ChargedDapHandler.releaseTime.compute(id, (key, time) -> time - 150);
                    ChargedDapHandler.chargeStartTime.compute(id, (key, time) -> time - 150);
                    release(b);
                    result(helper, a, b, tier);
                }
                default -> throw new IllegalArgumentException(feature);
            }
            System.out.println("[Charged Dap Audit] " + feature + " passed");
            helper.succeed();
        } catch (RuntimeException exception) {
            exception.printStackTrace();
            throw new IllegalStateException("Charged dap " + feature + " failed: " + exception, exception);
        } finally {
            cfg.enableDap = enabled;
            cfg.enableSlap = slapEnabled;
            cfg.dapChargeWindowMs = chargeWindow;
            cfg.dapReleaseWindowMs = releaseWindow;
            cfg.dapPerfectWindowMs = perfectWindow;
        }
    }

    static void disabledReceivers(GameTestHelper helper) {
        if (CoopMovesConfig.get().enableDap || CoopMovesConfig.get().enableSlap) return;
        try (var actors = new TestPlayers(helper, "dap")) {
            check(helper, GameTestPlatform.hasReceiver(ChargedDapHandler.ChargeStartPayload.ID.id())
                && GameTestPlatform.hasReceiver(ChargedDapHandler.ChargeReleasePayload.ID.id()), "Disabled server lacks charge rejection receivers");
            start(actors.first);
            release(actors.first);
            var packets = TestPackets.received(actors.first.getUUID(), ChargedDapHandler.ChargeSyncPayload.class);
            check(helper, !ChargedDapHandler.isCharging(actors.first.getUUID()) && packets.size() == 2
                && packets.stream().allMatch(p -> !p.isCharging()), "Disabled server did not acknowledge both charge packets with cancellation");
            System.out.println("[Charged Dap Audit] Disabled server acknowledged charge start/release");
        }
    }

    private static void start(ServerPlayer player) { GameTestPlatform.receive(player, new ChargedDapHandler.ChargeStartPayload()); }
    private static void release(ServerPlayer player) { GameTestPlatform.receive(player, new ChargedDapHandler.ChargeReleasePayload()); }
    private static void tick(ServerPlayer player) {
        for (var listener : com.cooptest.platform.ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(player.level().getServer());
    }
    private static void prepare(ServerPlayer a, ServerPlayer b, float first, float second) {
        start(a);
        start(b);
        long now = System.currentTimeMillis();
        long window = CoopMovesConfig.get().dapChargeWindowMs;
        ChargedDapHandler.chargeStartTime.put(a.getUUID(), now - (long)(first * window));
        ChargedDapHandler.chargeStartTime.put(b.getUUID(), now - (long)(second * window));
    }
    private static void result(GameTestHelper helper, ServerPlayer a, ServerPlayer b, int tier) {
        for (var player : List.of(a, b)) {
            var packets = TestPackets.received(player.getUUID(), ChargedDapHandler.DapResultPayload.class);
            check(helper, packets.size() == 1 && packets.getFirst().tier() == tier, "Expected one tier " + tier + " result for " + player.getName().getString() + ", got " + packets);
        }
        check(helper, DapSessionManager.isInSession(a.getUUID()) && DapSessionManager.isInSession(b.getUUID()), "Dap did not create paired positioning session");
        check(helper, !ChargedDapHandler.isCharging(a.getUUID()) && !ChargedDapHandler.isCharging(b.getUUID()), "Completed release retained charge state");
    }

    private ChargedDapTests() {}
}
