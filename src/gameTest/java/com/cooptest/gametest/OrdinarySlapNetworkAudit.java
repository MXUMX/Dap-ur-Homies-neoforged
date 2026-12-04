package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.StrongSlapCommand;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.SlapClientHandler;
import com.cooptest.platform.ClientAccess;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Actual bound G and native hotbar selection, without injected results or seeded gesture clocks. */
final class OrdinarySlapNetworkAudit {
    private static final String[] TYPES = {"weak", "front", "fish"};
    private static boolean fishRelease;
    private static long selectedAt;
    static boolean heldFishEnabled() { return System.getProperty("coopmoves.ordinarySlapHeldFishAudit") != null; }
    static boolean enabled() { return Boolean.getBoolean("coopmoves.ordinarySlapOnlyAudit") || heldFishEnabled(); }
    private static net.minecraft.world.item.Item heldFish() {
        return switch (System.getProperty("coopmoves.ordinarySlapHeldFishAudit", "cod")) {
            case "cod" -> Items.COD;
            case "salmon" -> Items.SALMON;
            case "pufferfish" -> Items.PUFFERFISH;
            case "tropical_fish" -> Items.TROPICAL_FISH;
            default -> throw new IllegalArgumentException("Unsupported held-fish audit item");
        };
    }
    static boolean isState(String action) { return action.matches("slap_flow_(weak|front|fish)_(idle|charge|hit|recovered)"); }
    static boolean command(Minecraft client, String action) {
        switch (action) {
            case "slap_flow_reset" -> { fishRelease = false; StrongSlapWorkflowNetworkAudit.finishClientTracking(); }
            case "slap_flow_open" -> ClientAccess.setScreen(client, new InventoryScreen(client.player));
            case "slap_flow_press" -> ChargedDapClientHandler.getChargedDapKey().setDown(true);
            case "slap_flow_release" -> ChargedDapClientHandler.getChargedDapKey().setDown(false);
            case "slap_flow_fish_release" -> {
                client.player.getInventory().setSelectedSlot(1);
                selectedAt = System.currentTimeMillis(); fishRelease = true;
                System.out.println("[Ordinary Slap Network Audit] Selected native hotbar fish while G remained held");
            }
            default -> { return false; }
        }
        return true;
    }
    static void clientTick(Minecraft client) {
        if (fishRelease && client.player.getMainHandItem().is(Items.COD) && System.currentTimeMillis() - selectedAt >= 100) {
            fishRelease = false;
            if (!ChargedDapClientHandler.getChargedDapKey().isDown()) throw new AssertionError("Fish hotbar switch did not retain bound G");
            ChargedDapClientHandler.getChargedDapKey().setDown(false);
            System.out.println("[Ordinary Slap Network Audit] Released bound G with native selected fish");
        }
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        String[] parts = action.split("_"); String type = parts[2], stage = parts[3];
        boolean attacker = client.player.getUUID().equals(a);
        if (stage.equals("idle")) return !ChargedDapClientHandler.isLocalPlayerCharging() && !FirstPersonAnimationTest.isActive()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE && Math.abs(client.player.getXRot()) < .1
            && Math.abs(client.player.getY() - 81) < .01 && client.level.getBlockState(new BlockPos(1, 80, 0)).is(Blocks.GRASS_BLOCK)
            && (attacker ? ClientAccess.screen(client) == null && (heldFishEnabled() ? client.player.getMainHandItem().is(heldFish()) : client.player.getMainHandItem().isEmpty()) : ClientAccess.screen(client) instanceof InventoryScreen
                && Math.abs(client.player.getYRot() - (type.equals("front") ? 90 : -90)) < .1);
        if (stage.equals("charge")) return ChargedDapClientHandler.isPlayerCharging(a) && ChargedDapClientHandler.isLocalPlayerCharging() == attacker
            && (!attacker || ChargedDapClientHandler.getChargedDapKey().isDown() && FirstPersonAnimationTest.isActive()
                && System.currentTimeMillis() - (long)field(ChargedDapClientHandler.class, "chargeStartTime") >= 400);
        if (stage.equals("hit")) {
            var expected = type.equals("front") ? CoopAnimationHandler.AnimState.SLAP_FRONT : CoopAnimationHandler.AnimState.SLAP;
            boolean reaction = attacker || ClientAccess.screen(client) == null && (type.equals("front") ? Math.abs(client.player.getYRot() - 135) < .1
                : Math.abs(client.player.getXRot() - 70) < .1 && SlapClientHandler.isOnSlapCooldown());
            boolean fish = !type.equals("fish") || attacker || (long)field(SlapClientHandler.class, "fishFlashEndTime") > System.currentTimeMillis()
                && !client.level.getEntitiesOfClass(Cod.class, client.player.getBoundingBox().inflate(6)).isEmpty();
            return CoopAnimationHandler.getAnimState(a) == expected && FirstPersonAnimationTest.isActive() == attacker && reaction && fish
                && StrongSlapInputNetworkAudit.animation(client, a).equals(type.equals("front") ? "slap_front" : "slap");
        }
        if (stage.equals("recovered")) return !ChargedDapClientHandler.isLocalPlayerCharging() && !ChargedDapClientHandler.getChargedDapKey().isDown()
            && !FirstPersonAnimationTest.isActive() && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE
            && StrongSlapInputNetworkAudit.animation(client, a).isEmpty() && !SlapClientHandler.isOnSlapCooldown()
            && (long)field(SlapClientHandler.class, "fishFlashEndTime") <= System.currentTimeMillis()
            && !client.player.hasEffect(MobEffects.SLOWNESS) && !client.player.hasEffect(MobEffects.NAUSEA);
        throw new IllegalArgumentException(action);
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        if ((!CoopMovesConfig.get().enableDap && !heldFishEnabled()) || !CoopMovesConfig.get().enableSlap) throw new AssertionError("Ordinary slap focus requires enabled input gates");
        prepare(server, a, b, heldFishEnabled() ? 2 : 0);
    }
    private static void prepare(MinecraftServer server, UUID a, UUID b, int branch) {
        String type = TYPES[branch];
        var world = server.getPlayerList().getPlayer(a).level();
        for (int x = 0; x <= 2; x++) for (int z = -1; z <= 1; z++) world.setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        System.out.println("[Ordinary Slap Network Audit] Restored fixture footing after earlier mining rescue; branch=" + type);
        for (UUID id : new UUID[]{a, b}) {
            var p = server.getPlayerList().getPlayer(id); PlayerCleanupHandler.cleanup(p); StrongSlapCommand.disarm(id);
            p.removeAllEffects();
            p.getInventory().setSelectedSlot(0);
            p.getInventory().setItem(0, id.equals(a) && heldFishEnabled() ? new ItemStack(heldFish(), 3) : ItemStack.EMPTY);
            p.getInventory().setItem(1, id.equals(a) && type.equals("fish") && !heldFishEnabled() ? new ItemStack(Items.COD) : ItemStack.EMPTY);
            p.inventoryMenu.broadcastChanges();
            p.setGameMode(id.equals(a) ? GameType.CREATIVE : GameType.SURVIVAL); p.setHealth(20); p.setAbsorptionAmount(0);
            p.getFoodData().setFoodLevel(18); p.getFoodData().setSaturation(0); p.setDeltaMovement(0, 0, 0);
            p.connection.teleport(id.equals(a) ? .5 : 1.5, 81, .5, !id.equals(a) && type.equals("front") ? 90 : -90, 0);
            PoseNetworking.broadcastAnimState(p, CoopAnimationHandler.AnimState.NONE.ordinal());
            NetworkVerification.command(server, id, "slap_flow_reset");
            NetworkVerification.command(server, id, "charge_up");
        }
        NetworkVerification.command(server, b, "slap_flow_open");
        NetworkVerification.expect(server, 121 + branch * 4, "slap_flow_" + type + "_idle");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        int branch = (phase - 121) / 4, stage = (phase - 121) % 4;
        String type = TYPES[branch]; var attacker = server.getPlayerList().getPlayer(a); var victim = server.getPlayerList().getPlayer(b);
        switch (stage) {
            case 0 -> { NetworkVerification.command(server, a, "slap_flow_press"); NetworkVerification.expect(server, phase + 1, "slap_flow_" + type + "_charge"); }
            case 1 -> {
                if (Math.abs(attacker.getY() - 81) > .01 || Math.abs(victim.getY() - 81) > .01) throw new AssertionError("Ordinary slap fixture lost equal-height footing");
                if (!ChargedDapHandler.isCharging(a) || System.currentTimeMillis() - ChargedDapHandler.chargeStartTime.get(a) < 300)
                    throw new AssertionError("Ordinary slap did not reach native server charge");
                NetworkVerification.command(server, a, type.equals("fish") && !heldFishEnabled() ? "slap_flow_fish_release" : "slap_flow_release");
                NetworkVerification.expect(server, phase + 1, "slap_flow_" + type + "_hit");
            }
            case 2 -> {
                int amplifier = type.equals("front") ? 5 : type.equals("fish") ? 3 : 6;
                if (victim.getEffect(MobEffects.SLOWNESS) == null || victim.getEffect(MobEffects.SLOWNESS).getAmplifier() != amplifier
                    || victim.getHealth() != 20 || type.equals("fish") && !attacker.getMainHandItem().is(heldFishEnabled() ? heldFish() : Items.COD))
                    throw new AssertionError("Native ordinary slap server effect mismatch: " + type);
                System.out.println("[Ordinary Slap Network Audit] Native " + type + " impact, victim screen/camera and PAL roles reached both clients");
                NetworkVerification.expect(server, phase + 1, "slap_flow_" + type + "_recovered");
            }
            case 3 -> {
                System.out.println("[Ordinary Slap Network Audit] Native " + type + " PAL/first-person/input/effect recovery passed");
                if (branch < 2) prepare(server, a, b, branch + 1);
                else {
                    if (heldFishEnabled()) System.out.println("[Network Audit] Initially held-fish bound G charge/release, native reaction and PAL recovery passed; fish="
                        + System.getProperty("coopmoves.ordinarySlapHeldFishAudit") + "; enableDap=" + CoopMovesConfig.get().enableDap);
                    else System.out.println("[Network Audit] Bound G weak/front/fish slaps, native inventory closure/camera/flash/entity and PAL/first-person recovery passed");
                    NetworkVerification.finish(server);
                }
            }
            default -> throw new IllegalArgumentException("Ordinary slap phase " + phase);
        }
    }
    static String detail(Minecraft client, UUID a, UUID b) {
        return StrongSlapInputNetworkAudit.detail(client, a, b) + ", screen=" + (ClientAccess.screen(client) == null ? "none" : ClientAccess.screen(client).getClass().getSimpleName())
            + ", pitch=" + client.player.getXRot() + ", yaw=" + client.player.getYRot() + ", fishFlashMs="
            + ((long)field(SlapClientHandler.class, "fishFlashEndTime") - System.currentTimeMillis()) + ", slot=" + client.player.getInventory().getSelectedSlot();
    }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private OrdinarySlapNetworkAudit() {}
}
