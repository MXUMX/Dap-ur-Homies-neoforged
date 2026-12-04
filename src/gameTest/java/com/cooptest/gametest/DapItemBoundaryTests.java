package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.NormalFacingDapHandler;
import com.cooptest.platform.UseEntityCallback;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Registered charge/use-entity callbacks; server charge age is seeded, not native key input. */
final class DapItemBoundaryTests {
    static final List<String> CASES = List.of("preconfirm_target_stick", "preconfirm_target_fish_unready",
        "preconfirm_source_nonfish_swap", "preconfirm_empty_control", "reject_source_fish_swap",
        "reject_target_fish_charge", "release_nonfish_swap");

    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        var cfg = CoopMovesConfig.get(); boolean dap = cfg.enableDap, slap = cfg.enableSlap;
        try (var actors = new TestPlayers(helper, "dap-item-" + feature)) {
            cfg.enableDap = true; cfg.enableSlap = true;
            var a = actors.first; var b = actors.second;
            a.setGameMode(GameType.SURVIVAL); b.setGameMode(GameType.SURVIVAL);
            b.setPos(a.getX() + 1.8, a.getY(), a.getZ());
            a.setYRot(-90); a.setYHeadRot(-90); a.setXRot(0); a.setOnGround(true);
            b.setYRot(90); b.setYHeadRot(90); b.setXRot(0); b.setOnGround(true);
            a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            b.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (List.of("reject_target_fish_charge", "release_nonfish_swap").contains(feature)) start(helper, b);
            start(helper, a);
            switch (feature) {
                case "preconfirm_target_stick" -> b.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                case "preconfirm_target_fish_unready", "reject_target_fish_charge" -> b.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD));
                case "preconfirm_source_nonfish_swap", "release_nonfish_swap" -> a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                case "reject_source_fish_swap" -> a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD));
                default -> { }
            }
            if (feature.equals("release_nonfish_swap")) {
                GameTestPlatform.receive(a, new ChargedDapHandler.ChargeReleasePayload());
                check(helper, b.getUUID().equals(ChargedDapHandler.waitingForPartner.get(a.getUUID())),
                    "Legacy non-fish release lost its pending dap");
            } else {
                for (var callback : UseEntityCallback.EVENT.listeners()) {
                    if (callback.interact(a, a.level(), InteractionHand.MAIN_HAND, b, null) != InteractionResult.PASS) break;
                }
                boolean confirmed = NormalFacingDapHandler.isConfirmedOneSide(a.getUUID(), b.getUUID());
                check(helper, feature.startsWith("reject_") ? !confirmed : confirmed, feature.startsWith("reject_")
                    ? "Fish charge entered normal-facing preconfirmation: " + feature
                    : "Legacy normal-facing preconfirmation was rejected: " + feature);
            }
            System.out.println("[Dap Item Audit] " + feature + " passed"); helper.succeed();
        } finally { cfg.enableDap = dap; cfg.enableSlap = slap; }
    }
    private static void start(GameTestHelper helper, ServerPlayer player) {
        GameTestPlatform.receive(player, new ChargedDapHandler.ChargeStartPayload());
        check(helper, ChargedDapHandler.isCharging(player.getUUID()), "Empty-hand item-boundary charge control was rejected");
        ChargedDapHandler.chargeStartTime.put(player.getUUID(), System.currentTimeMillis() - CoopMovesConfig.get().dapChargeWindowMs - 100);
    }
    private DapItemBoundaryTests() {}
}
