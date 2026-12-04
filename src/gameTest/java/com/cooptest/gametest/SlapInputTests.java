package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.SlapHandler;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Registered charge receivers, seeded server charge age and original real-time slap impact. */
final class SlapInputTests {
    static final List<String> CASES = List.of("cod", "salmon", "pufferfish", "tropical_fish",
        "slap_only_empty", "slap_only_fish", "both_off_empty", "both_off_fish", "dap_only_empty", "dap_only_fish",
        "stick", "cooked", "miss", "short", "swap_empty", "swap_stick", "cleanup", "runtime_slap_disable",
        "sync", "partner_charge", "logout");
    static final List<String> CONTROLS = List.of("both_off_empty", "both_off_fish", "dap_only_empty", "dap_only_fish", "stick", "cooked");

    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var cfg = CoopMovesConfig.get();
        boolean dap = cfg.enableDap, slap = cfg.enableSlap, smooth = cfg.enableNormalSlapSmoothTp;
        var actors = new TestPlayers(helper, "slap-input-" + feature);
        var a = actors.first; var b = actors.second;
        Runnable close = () -> { actors.close(); cfg.enableDap = dap; cfg.enableSlap = slap; cfg.enableNormalSlapSmoothTp = smooth; };
        try {
            cfg.enableDap = !feature.startsWith("slap_only_") && !feature.startsWith("both_off_");
            cfg.enableSlap = !feature.startsWith("dap_only_") && !feature.startsWith("both_off_");
            cfg.enableNormalSlapSmoothTp = false;
            b.setPos(a.getX() + (feature.equals("miss") ? 10 : 1), a.getY(), a.getZ());
            a.setGameMode(GameType.SURVIVAL); b.setGameMode(GameType.SURVIVAL);
            a.setYRot(-90); a.setYHeadRot(-90); a.setXRot(0); a.setOnGround(true);
            b.setYRot(-90); b.setYHeadRot(-90); b.setXRot(0);
            var item = switch (feature) {
                case "salmon" -> Items.SALMON;
                case "pufferfish" -> Items.PUFFERFISH;
                case "tropical_fish" -> Items.TROPICAL_FISH;
                case "stick" -> Items.STICK;
                case "cooked" -> Items.COOKED_COD;
                default -> Items.COD;
            };
            boolean empty = List.of("slap_only_empty", "both_off_empty", "dap_only_empty").contains(feature);
            a.setItemInHand(InteractionHand.MAIN_HAND, empty ? ItemStack.EMPTY : new ItemStack(item, 3));
            if (feature.equals("partner_charge")) {
                start(b);
                check(helper, ChargedDapHandler.isCharging(b.getUUID()), "Empty-handed partner control did not charge");
                age(b);
            }
            start(a);
            boolean reject = feature.startsWith("both_off_") || feature.equals("dap_only_fish") || feature.equals("stick") || feature.equals("cooked");
            if (reject) {
                check(helper, !ChargedDapHandler.isCharging(a.getUUID()), "Forbidden slap input entered charge: " + feature);
                check(helper, TestPackets.received(a.getUUID(), ChargedDapHandler.ChargeSyncPayload.class).stream()
                    .anyMatch(p -> !p.isCharging()), "Rejected slap input did not cancel client charge");
                passed(helper, feature); close.run(); return;
            }
            check(helper, ChargedDapHandler.isCharging(a.getUUID()), "Slap input charge start was rejected: " + feature);
            check(helper, TestPackets.received(b.getUUID(), ChargedDapHandler.ChargeSyncPayload.class).stream()
                .anyMatch(p -> p.playerId().equals(a.getUUID()) && p.isCharging()), "Slap charge was not synchronized to observer");
            if (feature.equals("dap_only_empty")) { passed(helper, feature); close.run(); return; }
            if (!feature.equals("short")) age(a);
            switch (feature) {
                case "swap_empty" -> a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                case "swap_stick" -> a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                case "cleanup" -> PlayerCleanupHandler.cleanup(a);
                case "logout" -> GameTestPlatform.logout(a);
                case "runtime_slap_disable" -> { cfg.enableSlap = false; tick(a); }
                case "sync" -> {
                    ChargedDapHandler.fireLevel.put(a.getUUID(), 1f);
                    ChargedDapHandler.heavenReady.add(a.getUUID());
                    a.setDeltaMovement(.4, 0, 0); tick(a);
                    check(helper, ChargedDapHandler.fireLevel.getOrDefault(a.getUUID(), 0f) == 0
                        && !ChargedDapHandler.heavenReady.contains(a.getUUID()), "Fish-only charge built dap fire/Heaven readiness");
                    check(helper, TestPackets.received(b.getUUID(), ChargedDapHandler.ChargeSyncPayload.class).stream()
                        .anyMatch(p -> p.playerId().equals(a.getUUID()) && p.isCharging() && p.chargePercent() >= .95f && p.firePercent() == 0),
                        "Fish-only charge progress was not synchronized");
                }
                default -> { }
            }
            GameTestPlatform.receive(a, new ChargedDapHandler.ChargeReleasePayload());
            check(helper, !ChargedDapHandler.isCharging(a.getUUID()) && !ChargedDapHandler.waitingForPartner.containsKey(a.getUUID()),
                "Fish/slap-only release entered dap pairing or retained charge: " + feature);
            long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(700);
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= until, "Waiting for native slap impact")).thenExecute(() -> {
                try {
                    boolean hit = !List.of("miss", "short", "swap_stick", "cleanup", "logout", "runtime_slap_disable").contains(feature);
                    check(helper, TestPackets.received(b.getUUID(), SlapHandler.ScreenClosePayload.class).size() == (hit ? 1 : 0),
                        "Wrong slap impact count: " + feature);
                    boolean fish = hit && !empty && !feature.equals("swap_empty");
                    check(helper, TestPackets.received(b.getUUID(), SlapHandler.FishSlapPayload.class).size() == (fish ? 1 : 0),
                        "Wrong native fish reaction: " + feature);
                    check(helper, TestPackets.received(a.getUUID(), ChargedDapHandler.DapResultPayload.class).stream().noneMatch(p -> p.tier() >= 0),
                        "Fish/slap-only input created a dap result");
                    if (fish) check(helper, a.getMainHandItem().is(item) && a.getMainHandItem().getCount() == 3, "Fish slap consumed or replaced held fish");
                    passed(helper, feature);
                } finally { close.run(); }
            });
        } catch (Throwable error) { close.run(); throw error; }
    }
    private static void start(ServerPlayer player) { GameTestPlatform.receive(player, new ChargedDapHandler.ChargeStartPayload()); }
    private static void age(ServerPlayer player) {
        ChargedDapHandler.chargeStartTime.put(player.getUUID(), System.currentTimeMillis() - CoopMovesConfig.get().dapChargeWindowMs - 100);
    }
    private static void tick(ServerPlayer player) {
        for (var listener : com.cooptest.platform.ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(player.level().getServer());
    }
    private static void passed(GameTestHelper helper, String feature) { System.out.println("[Slap Input Audit] " + feature + " passed"); helper.succeed(); }
    private SlapInputTests() {}
}
