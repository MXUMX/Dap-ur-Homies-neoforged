package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.StrongSlapCommand;
import com.cooptest.StrongSlapHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.FusionClientHandler;
import com.cooptest.client.StrongSlapClientHandler;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Natural command/charge entry, six bound-key windows, status resistance and native item-use cure. */
final class StrongSlapWorkflowNetworkAudit {
    private static final Map<SoundSource, Double> volumes = new EnumMap<>(SoundSource.class);
    private static boolean pulse, down, cure, usedApple;
    private static int presses;
    private static StrongQteTimingAudit.Window pendingPress;
    private static boolean smooth;
    private static float resistancePoolBefore, clientResistancePoolBefore = Float.NaN;
    static boolean isState(String action) { return action.startsWith("strong_flow_") && !action.equals("strong_flow_arm")
        && !action.equals("strong_flow_green") && !action.equals("strong_flow_resist") && !action.equals("strong_flow_cure"); }
    static boolean command(Minecraft client, String action) {
        switch (action) {
            case "strong_flow_arm" -> { client.getConnection().sendCommand("slap"); ChargedDapClientHandler.getChargedDapKey().setDown(true); }
            case "strong_flow_green" -> pulse = true;
            case "strong_flow_resist" -> {
                clientResistancePoolBefore = client.player.getHealth() + client.player.getAbsorptionAmount();
                client.player.setXRot(0);
            }
            case "strong_flow_cure" -> { cure = true; usedApple = false; }
            default -> { return false; }
        }
        return true;
    }
    static void clientTick(Minecraft client) {
        if (down) {
            StrongQteTimingAudit.observe("Before audit acknowledgement");
            ChargedDapClientHandler.getChargedDapKey().setDown(false); down = false;
            if (!StrongQteTimingAudit.accepted(pendingPress)) throw new AssertionError("Natural strong QTE rejected bound G; expectedStage="
                + presses + "; currentStage=" + field(FusionClientHandler.class, "currentStage") + "; open=" + FusionClientHandler.isQTEOpen()
                + "; age=" + (System.currentTimeMillis() - (long)field(FusionClientHandler.class, "greenZoneStart"))
                + "; endRemaining=" + ((long)field(FusionClientHandler.class, "greenZoneEnd") - System.currentTimeMillis())
                + "; wasKeyPressed=" + field(ChargedDapClientHandler.class, "wasKeyPressed"));
            System.out.println("[Strong Workflow Audit] Accepted bound G stage=" + ++presses);
        }
        if (pulse && FusionClientHandler.isQTEOpen()) {
            long age = System.currentTimeMillis() - (long)field(FusionClientHandler.class, "greenZoneStart");
            long end = (long)field(FusionClientHandler.class, "greenZoneEnd");
            if (age >= 100 && System.currentTimeMillis() <= end - 50) {
                pendingPress = StrongQteTimingAudit.currentWindow();
                if (pendingPress.stage() != presses) throw new AssertionError("Unexpected strong QTE input window: " + pendingPress);
                ChargedDapClientHandler.getChargedDapKey().setDown(true); pulse = false; down = true;
                StrongQteTimingAudit.observe("Injected bound G");
                System.out.println("[Strong Workflow Audit] Bound G green age=" + age + "; stage=" + presses);
            }
        }
        if (cure && client.player.getMainHandItem().is(Items.GOLDEN_APPLE)) {
            cure = false;
            client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            usedApple = true;
            System.out.println("[Strong Workflow Audit] Used real golden apple through native game mode");
        }
        if (usedApple && !StrongSlapClientHandler.isNeckBroken()) client.player.setXRot(0);
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        boolean attacker = client.player.getUUID().equals(a);
        boolean frozen = StrongSlapClientHandler.isLocalPlayerFrozen();
        boolean look = (boolean)field(StrongSlapClientHandler.class, "lookLocked");
        if (action.equals("strong_flow_idle")) {
            if (StrongSlapClientHandler.isNeckBroken() || frozen || look || FirstPersonAnimationTest.isActive()) return false;
            volumes.clear();
            // Distinct nonzero categories make restoration meaningful even in a muted audit profile.
            for (SoundSource source : SoundSource.values()) {
                double volume = source == SoundSource.MASTER ? .31 : .35 + source.ordinal() * .02;
                client.options.getSoundSourceOptionInstance(source).set(volume);
                volumes.put(source, (Double)client.options.getSoundSourceOptionInstance(source).get());
            }
            presses = 0;
            pendingPress = null; StrongQteTimingAudit.resetHistory();
            return true;
        }
        if (action.equals("strong_flow_charge")) return ChargedDapClientHandler.isLocalPlayerCharging() == attacker
            && ChargedDapClientHandler.isPlayerCharging(a) && !ChargedDapClientHandler.isPlayerCharging(b)
            && (!attacker || FirstPersonAnimationTest.isActive() && ChargedDapClientHandler.getChargedDapKey().isDown()
                && System.currentTimeMillis() - (long)field(ChargedDapClientHandler.class, "chargeStartTime") >= 400);
        if (action.startsWith("strong_flow_stage_")) {
            int stage = Integer.parseInt(action.substring("strong_flow_stage_".length()));
            return frozen == attacker && look && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.STRONG_SLAP_CHARGE
                && StrongSlapInputNetworkAudit.animation(client, a).equals("slap_charge")
                && FirstPersonAnimationTest.isActive() == attacker && (!attacker || FusionClientHandler.isQTEOpen()
                    && (int)field(FusionClientHandler.class, "qteType") == 1 && (int)field(FusionClientHandler.class, "currentStage") == stage
                    && presses == stage);
        }
        if (action.equals("strong_flow_hit")) return frozen == attacker && look && !FusionClientHandler.isQTEOpen()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.STRONG_SLAP_HIT
            && StrongSlapInputNetworkAudit.animation(client, a).equals("slap_hit")
            && FirstPersonAnimationTest.isActive() == attacker && (!attacker || presses == 6);
        boolean broken = StrongSlapClientHandler.isNeckBroken();
        if (action.equals("strong_flow_status")) return attacker || broken && !look && client.player.getXRot() == 90 && muted(client);
        if (action.equals("strong_flow_recovered") || action.equals("strong_flow_resisted")) return !frozen && !look && !FusionClientHandler.isQTEOpen()
            && !ChargedDapClientHandler.isLocalPlayerCharging() && !ChargedDapClientHandler.getChargedDapKey().isDown()
            && CoopAnimationHandler.getAnimState(a) == CoopAnimationHandler.AnimState.NONE && !FirstPersonAnimationTest.isActive()
            && StrongSlapInputNetworkAudit.animation(client, a).isEmpty() && StrongSlapInputNetworkAudit.animation(client, b).isEmpty()
            && (attacker ? !broken && restored(client) : broken && client.player.getXRot() == 90 && muted(client)
                && (!action.equals("strong_flow_resisted") || client.player.getHealth() + client.player.getAbsorptionAmount() == clientResistancePoolBefore - 1));
        if (action.equals("strong_flow_cured")) return !broken && !frozen && !look && restored(client)
            && !FirstPersonAnimationTest.isActive() && !FusionClientHandler.isQTEOpen() && client.player.getXRot() == 0;
        throw new IllegalArgumentException(action);
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        smooth = CoopMovesConfig.get().enableStrongSlapSmoothTp; CoopMovesConfig.get().enableStrongSlapSmoothTp = true;
        for (UUID id : new UUID[]{a, b}) {
            var p = server.getPlayerList().getPlayer(id); PlayerCleanupHandler.cleanup(p); StrongSlapCommand.disarm(id);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setDeltaMovement(0, 0, 0);
            p.connection.teleport(id.equals(a) ? .5 : 1.9, 81, .5, -90, 0);
            p.setGameMode(id.equals(a) ? GameType.CREATIVE : GameType.SURVIVAL); p.setHealth(20);
            p.getFoodData().setFoodLevel(18); p.getFoodData().setSaturation(0);
            PoseNetworking.broadcastAnimState(p, CoopAnimationHandler.AnimState.NONE.ordinal());
            NetworkVerification.command(server, id, "charge_up");
        }
        NetworkVerification.expect(server, 108, "strong_flow_idle");
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        var attacker = server.getPlayerList().getPlayer(a); var victim = server.getPlayerList().getPlayer(b);
        if (phase >= 110 && phase <= 115) {
            Object session = ((Map<?, ?>)field(StrongSlapHandler.class, "sessions")).get(a);
            if (session == null || (int)value(session, "currentStage") != phase - 110) throw new AssertionError("Natural strong stage mismatch " + phase);
            NetworkVerification.command(server, a, "strong_flow_green");
            NetworkVerification.expect(server, phase + 1, phase == 115 ? "strong_flow_hit" : "strong_flow_stage_" + (phase - 109));
            return;
        }
        switch (phase) {
            case 108 -> { NetworkVerification.command(server, a, "strong_flow_arm"); NetworkVerification.expect(server, 109, "strong_flow_charge"); }
            case 109 -> {
                if (!StrongSlapCommand.isArmed(a) || !ChargedDapHandler.isCharging(a)
                    || System.currentTimeMillis() - ChargedDapHandler.chargeStartTime.get(a) < 300) throw new AssertionError("Natural /slap charge did not reach server");
                NetworkVerification.command(server, a, "charge_up"); NetworkVerification.expect(server, 110, "strong_flow_stage_0");
            }
            case 116 -> NetworkVerification.expect(server, 117, "strong_flow_status");
            case 117 -> {
                if (!((Map<?, ?>)field(StrongSlapHandler.class, "neckBroken")).containsKey(b)) throw new AssertionError("Strong impact omitted neck status");
                NetworkVerification.expect(server, 118, "strong_flow_recovered");
            }
            case 118 -> {
                if (StrongSlapCommand.isArmed(a) || !((Map<?, ?>)field(StrongSlapHandler.class, "sessions")).isEmpty()) throw new AssertionError("Strong completion retained session/arming");
                if (victim.getHealth() != 20 || ((Map<?, ?>)field(StrongSlapHandler.class, "lastResistDamageMs")).containsKey(b)) throw new AssertionError("Neck lock damaged idle victim without resistance");
                if (StrongSlapWorldSwitchAudit.enabled()) { StrongSlapWorldSwitchAudit.begin(server, a, b); return; }
                if (StrongSlapRejoinNetworkAudit.enabled()) { StrongSlapRejoinNetworkAudit.begin(server, a, b); return; }
                resistancePoolBefore = victim.getHealth() + victim.getAbsorptionAmount();
                System.out.println("[Strong Workflow Audit] Server resistance baseline health=" + victim.getHealth()
                    + "; absorption=" + victim.getAbsorptionAmount() + "; total=" + resistancePoolBefore);
                NetworkVerification.command(server, b, "strong_flow_resist"); NetworkVerification.expect(server, 119, "strong_flow_resisted");
            }
            case 119 -> {
                if (victim.getHealth() + victim.getAbsorptionAmount() != resistancePoolBefore - 1
                    || !((Map<?, ?>)field(StrongSlapHandler.class, "lastResistDamageMs")).containsKey(b)) throw new AssertionError("Native pitch resistance did not cause one damage");
                System.out.println("[Strong Workflow Audit] Server resistance damage=1.0; health=" + victim.getHealth()
                    + "; absorption=" + victim.getAbsorptionAmount());
                victim.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE)); victim.inventoryMenu.broadcastChanges();
                NetworkVerification.command(server, b, "strong_flow_cure"); NetworkVerification.expect(server, 120, "strong_flow_cured");
            }
            case 120 -> {
                if (((Map<?, ?>)field(StrongSlapHandler.class, "neckBroken")).containsKey(b)) throw new AssertionError("Native golden apple did not cure server neck state");
                CoopMovesConfig.get().enableStrongSlapSmoothTp = smooth;
                System.out.println("[Network Audit] Natural /slap arming, charge release, six bound G stages, hit recovery, neck resistance and golden apple audio restoration reached both clients");
                if (Boolean.getBoolean("coopmoves.strongWorkflowOnlyAudit")) NetworkVerification.finish(server);
                else OrdinarySlapNetworkAudit.begin(server, a, b);
            }
            default -> throw new IllegalArgumentException("Strong workflow phase " + phase);
        }
    }
    static String detail(Minecraft client, UUID a, UUID b) { return StrongSlapInputNetworkAudit.detail(client, a, b)
        + ", flowPresses=" + presses + ", neck=" + StrongSlapClientHandler.isNeckBroken() + ", pitch=" + client.player.getXRot()
        + ", health=" + client.player.getHealth() + ", absorption=" + client.player.getAbsorptionAmount()
        + ", resistanceDelta=" + (clientResistancePoolBefore - client.player.getHealth() - client.player.getAbsorptionAmount())
        + ", muted=" + muted(client) + ", restored=" + restored(client); }
    static Map<SoundSource, Double> expectedVolumes() { return Map.copyOf(volumes); }
    static void finishClientTracking() { cure = false; usedApple = false; }
    static void restoreConfiguration() { CoopMovesConfig.get().enableStrongSlapSmoothTp = smooth; }
    static void verifyMovement(Minecraft client, String action, UUID a) {
        if (action.equals("strong_flow_status")) return;
        client.options.keyUp.setDown(true); client.player.input.tick();
        boolean frozen = !client.player.input.keyPresses.forward();
        client.options.keyUp.setDown(false); client.player.input.tick();
        boolean expected = client.player.getUUID().equals(a) && (action.startsWith("strong_flow_stage_") || action.equals("strong_flow_hit"));
        if (frozen != expected) throw new AssertionError("Natural strong workflow movement did not follow role: " + action);
        System.out.println("[Network Audit] Strong workflow movement verified: " + action + "; frozen=" + frozen);
    }
    private static boolean restored(Minecraft client) { return !volumes.isEmpty() && volumes.entrySet().stream()
        .allMatch(e -> e.getValue().equals(client.options.getSoundSourceOptionInstance(e.getKey()).get())); }
    private static boolean muted(Minecraft client) { return !volumes.isEmpty() && volumes.entrySet().stream().allMatch(e -> e.getKey() == SoundSource.MASTER
        ? e.getValue().equals(client.options.getSoundSourceOptionInstance(e.getKey()).get())
        : (Double)client.options.getSoundSourceOptionInstance(e.getKey()).get() == 0); }
    private static Object field(Class<?> type, String name) {
        try { var f = type.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object value(Object object, String name) {
        try { var f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private StrongSlapWorkflowNetworkAudit() {}
}
