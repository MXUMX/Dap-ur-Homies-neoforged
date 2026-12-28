package com.cooptest.gametest;

import com.cooptest.*;
import com.cooptest.blackflash.BlackFlashConfig;
import com.cooptest.blackflash.BlackFlashDap;
import com.cooptest.bros.BrosHandler;
import com.cooptest.highfive.ReadyFiveHandler;
import com.cooptest.highfive.ReadyHugHandler;
import com.cooptest.spin.HandSpinHandler;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class UpstreamFeatureTests {
    static void run(GameTestHelper helper, String feature) {
        var level = helper.getLevel();
        var server = level.getServer();
        var a = CoopMovesGameTests.testPlayer(level, "new-move-a");
        var b = CoopMovesGameTests.testPlayer(level, "new-move-b");
        a.setPos(0, 100, 0);
        b.setPos(1, 100, 0);
        var players = CoopMovesGameTests.testPlayers(server);
        players.put(a.getUUID(), a);
        players.put(b.getUUID(), b);
        try {
            switch (feature) {
                case "pact_config" -> {
                    var cfg = CoopMovesConfig.get();
                    long before = cfg.pactSealHoldMs;
                    try {
                        cfg.pactSealHoldMs = 1234;
                        check(helper, PactHandler.sealHoldMs() == 1234, "Pact ignores its configured hold duration");
                        cfg.pactSealHoldMs = -1;
                        check(helper, PactHandler.sealHoldMs() == 0, "Pact allows a negative hold duration");
                    } finally { cfg.pactSealHoldMs = before; }
                }
                case "pass_cleanup" -> {
                    var cfg = CoopMovesConfig.get();
                    boolean before = cfg.enableHighFivePass;
                    var modifier = net.minecraft.resources.Identifier.fromNamespaceAndPath("testcoop", "highfive_pass_slow");
                    try {
                        cfg.enableHighFivePass = false;
                        HighFivePassHandler.executePassHighFive(a, b, a.position(), b.position());
                        check(helper, list(HighFivePassHandler.class, "pendingCleanup").isEmpty(), "Disabled high-five pass still starts");
                        cfg.enableHighFivePass = true;
                        HighFivePassHandler.executePassHighFive(a, b, a.position(), b.position());
                        check(helper, !list(HighFivePassHandler.class, "pendingCleanup").isEmpty(), "Enabled high-five pass did not start");
                        for (var player : List.of(a, b)) {
                            invoke(HighFivePassHandler.class, "applySlow", new Class<?>[]{ServerPlayer.class}, player);
                            check(helper, player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).hasModifier(modifier),
                                    "High-five pass slow fixture was not applied");
                        }
                        PlayerCleanupHandler.cleanup(a);
                        for (var name : List.of("pendingFlinch", "pendingSlow", "pendingCleanup", "pendingReposition")) {
                            check(helper, list(HighFivePassHandler.class, name).isEmpty(), "Interrupted high-five pass retained " + name);
                        }
                        for (var player : List.of(a, b)) {
                            check(helper, !player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).hasModifier(modifier),
                                    "Interrupted high-five pass retained a participant's slow modifier");
                        }
                    } finally { cfg.enableHighFivePass = before; HighFivePassHandler.cleanup(a.getUUID()); }
                }
                case "spin_yeet_cleanup" -> {
                    var ticks = state(com.cooptest.meme.SpinYeetHandler.class, "yeetedTicks");
                    var worlds = state(com.cooptest.meme.SpinYeetHandler.class, "yeetedWorlds");
                    ((java.util.Map)ticks).put(a.getUUID(), 100);
                    ((java.util.Map)worlds).put(a.getUUID(), level);
                    a.setSwimming(true);
                    PlayerCleanupHandler.cleanup(a);
                    check(helper, !ticks.containsKey(a.getUUID()) && !worlds.containsKey(a.getUUID()), "Interrupted Spin Yeet retained its destructive trail");
                    check(helper, !a.isSwimming(), "Interrupted Spin Yeet retained swimming pose");
                }
                case "blackflash_roll" -> {
                    var cfg = BlackFlashConfig.get();
                    double chance = cfg.blackFlashChance, zoneChance = cfg.blackFlashZoneChance;
                    try {
                        cfg.blackFlashChance = 0;
                        check(helper, !BlackFlashDap.rollPerfect(a, b, 0, 85), "Zero chance must not produce a Black Flash");
                        cfg.blackFlashChance = 1;
                        check(helper, BlackFlashDap.rollPerfect(a, b, 0, 85), "Guaranteed Black Flash did not trigger");
                        BlackFlashDap.enterZone(a);
                        cfg.blackFlashZoneChance = 0;
                        check(helper, !BlackFlashDap.rollPerfect(a, b, 0, 85), "Black Flash zone chance ignored");
                    } finally {
                        cfg.blackFlashChance = chance;
                        cfg.blackFlashZoneChance = zoneChance;
                    }
                }
                case "todo_slide" -> {
                    var cfg = BlackFlashConfig.get();
                    boolean enabled = cfg.todoSlideEnabled, water = cfg.slideWalkOnWater, lava = cfg.slideWalkOnLava;
                    var waterState = net.minecraft.world.level.material.Fluids.WATER.defaultFluidState();
                    var lavaState = net.minecraft.world.level.material.Fluids.LAVA.defaultFluidState();
                    var step = a.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
                    double before = step.getValue();
                    try {
                        cfg.todoSlideEnabled = true;
                        cfg.slideWalkOnWater = true;
                        cfg.slideWalkOnLava = false;
                        check(helper, com.cooptest.blackflash.BlackFlashTodo.onSwap(a, b, true, Vec3.ZERO), "Todo slide rejected a thrown partner");
                        check(helper, step.getValue() > before, "Todo step-height boost missing");
                        check(helper, a.canStandOnFluid(waterState) && !b.canStandOnFluid(waterState), "Server fluid walking is not scoped to the slider");
                        check(helper, !a.canStandOnFluid(lavaState), "Slide ignores disabled lava walking");
                        cfg.slideWalkOnLava = true;
                        check(helper, a.canStandOnFluid(lavaState), "Enabled server lava walking missing");
                        PlayerCleanupHandler.cleanup(a);
                        check(helper, step.getValue() == before && !a.canStandOnFluid(waterState), "Interrupted slide leaked step height or fluid walking");
                    } finally {
                        cfg.todoSlideEnabled = enabled;
                        cfg.slideWalkOnWater = water;
                        cfg.slideWalkOnLava = lava;
                    }
                }
                case "readyfive_arm" -> {
                    check(helper, !ReadyFiveHandler.onHandRaise(a), "Ready five accepted an unready player");
                    PoseNetworking.poseStates.put(a.getUUID(), PoseState.GRAB_READY);
                    check(helper, ReadyFiveHandler.onHandRaise(a), "Ready five did not handle a ready player");
                    ReadyFiveHandler.cleanup(a.getUUID());
                    check(helper, !state(ReadyFiveHandler.class, "handRaised").containsKey(a.getUUID()), "Ready-five arm state leaked");
                }
                case "readyhug_keepalive" -> {
                    TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID());
                    try {
                        invoke(ReadyHugHandler.class, "applyEffects", new Class<?>[]{ServerPlayer.class, ServerPlayer.class}, a, b);
                        for (var player : List.of(a, b)) {
                            var signals = TestPackets.received(player.getUUID(), ReadyHugHandler.HugSessionPayload.class);
                            check(helper, signals.size() == 1 && signals.getFirst().active()
                                    && signals.getFirst().partner().equals(player == a ? b.getUUID() : a.getUUID()),
                                "Ongoing hug effects did not refresh the correct partner's client watchdog");
                            check(helper, player.hasEffect(MobEffects.REGENERATION), "Hug refresh lost the regeneration reward");
                        }
                    } finally { TestPackets.forget(a.getUUID()); TestPackets.forget(b.getUUID()); }
                }
                case "readyhug_cleanup" -> {
                    invoke(ReadyHugHandler.class, "start", new Class<?>[]{MinecraftServer.class, ServerPlayer.class, ServerPlayer.class}, server, a, b);
                    check(helper, ReadyHugHandler.isInSession(a.getUUID()) && ReadyHugHandler.isInSession(b.getUUID()), "Hug did not pair both players");
                    PlayerCleanupHandler.cleanup(a);
                    check(helper, !ReadyHugHandler.isInSession(a.getUUID()) && !ReadyHugHandler.isInSession(b.getUUID()), "Hug partner leaked");
                }
                case "handspin_cleanup" -> {
                    invoke(HandSpinHandler.class, "startSpin", new Class<?>[]{MinecraftServer.class, ServerPlayer.class, ServerPlayer.class}, server, a, b);
                    check(helper, HandSpinHandler.isInSession(a.getUUID()) && HandSpinHandler.isInSession(b.getUUID()), "Hand spin did not pair both players");
                    PlayerCleanupHandler.cleanup(b);
                    check(helper, !HandSpinHandler.isInSession(a.getUUID()) && !HandSpinHandler.isInSession(b.getUUID()), "Hand-spin partner leaked");
                }
                case "bros_cleanup" -> {
                    invoke(BrosHandler.class, "start", new Class<?>[]{LivingEntity.class, LivingEntity.class}, a, b);
                    check(helper, BrosHandler.isEngaged(a.getUUID()) && BrosHandler.isEngaged(b.getUUID()), "Bros did not pair both players");
                    PlayerCleanupHandler.cleanup(a);
                    check(helper, !BrosHandler.isEngaged(a.getUUID()) && !BrosHandler.isEngaged(b.getUUID()), "Bros partner leaked");
                }
                case "flair_barrier" -> {
                    var cfg = CoopMovesConfig.get();
                    boolean enabled = cfg.enableFlairBarrier;
                    try {
                        cfg.enableFlairBarrier = false;
                        FlairBarrierHandler.raise(level, a.position(), 5000);
                        check(helper, !FlairBarrierHandler.isProtected(a), "Disabled barrier protects a player");
                        cfg.enableFlairBarrier = true;
                        FlairBarrierHandler.raise(level, a.position(), 5000);
                        check(helper, FlairBarrierHandler.isProtected(a), "Barrier does not protect its centre");
                        b.setPos(8, 100, 0);
                        check(helper, !FlairBarrierHandler.isProtected(b), "Barrier protects outside its radius");
                    } finally {
                        cfg.enableFlairBarrier = enabled;
                        FlairBarrierHandler.clearAll();
                    }
                }
                case "hype_streak" -> {
                    var cfg = CoopMovesConfig.get();
                    for (int i = 0; i < cfg.hypeMaxStacks + 2; i++) HighFiveStreakHandler.onFastFive(a);
                    var speed = a.getEffect(MobEffects.SPEED);
                    check(helper, speed != null && speed.getAmplifier() == Math.min(cfg.hypeMaxSpeedAmp, cfg.hypeMaxStacks - 1), "Hype speed stack cap incorrect");
                    HighFiveStreakHandler.cleanup(a.getUUID());
                    check(helper, !state(HighFiveStreakHandler.class, "streaks").containsKey(a.getUUID()), "Hype streak leaked");
                }
                case "pact_cleanup" -> {
                    var bond = PactHandler.bond(a.getUUID(), b.getUUID());
                    PactHandler.onHandshakeCounted(a, b);
                    check(helper, bond.daps == 1, "Pact handshake count missing");
                    PactHandler.onHandshakeStart(a, b);
                    check(helper, PactHandler.isSealing(a.getUUID()) && PactHandler.isSealing(b.getUUID()), "Pact seal did not pair players");
                    PlayerCleanupHandler.cleanup(b);
                    check(helper, !PactHandler.isSealing(a.getUUID()) && !PactHandler.isSealing(b.getUUID()), "Pact seal partner leaked");
                }
                case "mahito_crafting" -> crafting(helper, a);
                default -> throw new IllegalArgumentException(feature);
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        } finally {
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player);
                players.remove(player.getUUID());
            }
        }
        helper.succeed();
    }

    private static void crafting(GameTestHelper helper, ServerPlayer player) {
        var menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
        var inputs = menu.getInputGridSlots();
        var grid = (CraftingContainer)inputs.getFirst().container;
        grid.setItem(0, new ItemStack(Items.ROTTEN_FLESH, 64));
        grid.setItem(1, new ItemStack(Items.ROTTEN_FLESH, 16));
        grid.setItem(2, new ItemStack(Items.GHAST_TEAR, 3));
        var water = new ItemStack(Items.POTION);
        water.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
        grid.setItem(3, water);
        menu.slotsChanged(grid);
        check(helper, ItemStack.isSameItemSameComponents(menu.getResultSlot().getItem(), MahitoItems.createMahitoPotion()), "Crafting menu did not produce Mahito potion");
        ItemStack result = menu.getResultSlot().remove(1);
        menu.getResultSlot().onTake(player, result);
        check(helper, grid.getItem(0).isEmpty() && grid.getItem(1).getCount() == 16, "Crafting did not consume exactly 64 flesh");
        check(helper, grid.getItem(2).getCount() == 2 && grid.getItem(3).isEmpty(), "Crafting consumed wrong tear or water amount");
        check(helper, menu.getResultSlot().getItem().isEmpty(), "Crafting left an invalid repeat result");
    }

    private static void invoke(Class<?> owner, String name, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        var method = owner.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(null, args);
    }

    private static java.util.Map<?, ?> state(Class<?> owner, String name) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return (java.util.Map<?, ?>)field.get(null);
    }
    private static java.util.List<?> list(Class<?> owner, String name) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return (java.util.List<?>)field.get(null);
    }
    private UpstreamFeatureTests() {}
}
