package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.FacingDapHandler;
import com.cooptest.MahitoItems;
import com.cooptest.MahitoTrollHandler;
import com.cooptest.ModEffects;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Seeded server boundaries; vanilla use duration and natural curse clocks belong to MahitoInputAudit. */
final class MahitoTests {
    static final List<String> CASES = List.of("potion_milk", "both", "start_handoff", "before_deadline", "lethal_callback", "cancel");
    static void run(GameTestHelper helper, String feature) {
        var config = CoopMovesConfig.get(); boolean enabled = config.enableMahito; config.enableMahito = true;
        try (var actors = new TestPlayers(helper, "mahito-" + feature)) {
            var a = actors.first; var b = actors.second; var server = a.level().getServer();
            for (var player : List.of(a, b)) {
                player.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(player, false);
                player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                player.removeAllEffects(); player.setHealth(20);
            }
            if (feature.equals("potion_milk")) {
                var bottle = MahitoItems.createMahitoPotion().finishUsingItem(a.level(), a);
                check(helper, a.hasEffect(ModEffects.MAHITO) && a.getEffect(ModEffects.MAHITO).getDuration() == 1200
                    && bottle.is(Items.GLASS_BOTTLE), "Vanilla potion consumption did not apply Mahito/return bottle");
                var bucket = new ItemStack(Items.MILK_BUCKET).finishUsingItem(a.level(), a);
                check(helper, !a.hasEffect(ModEffects.MAHITO) && bucket.is(Items.BUCKET), "Vanilla milk did not remove Mahito/return bucket");
                helper.succeed(); return;
            }
            a.addEffect(new MobEffectInstance(ModEffects.MAHITO, 1200));
            if (feature.equals("both")) {
                b.addEffect(new MobEffectInstance(ModEffects.MAHITO, 1200)); MahitoTrollHandler.checkForMahitoTroll(a, b);
                check(helper, a.hasEffect(ModEffects.MAHITO) && b.hasEffect(ModEffects.MAHITO)
                    && !MahitoTrollHandler.isBeingTrolled(a.getUUID()) && !MahitoTrollHandler.isBeingTrolled(b.getUUID()), "Two carriers incorrectly curse each other");
                helper.succeed(); return;
            }
            if (feature.equals("start_handoff")) FacingDapHandler.start(a, b);
            MahitoTrollHandler.checkForMahitoTroll(a, b);
            check(helper, !a.hasEffect(ModEffects.MAHITO) && MahitoTrollHandler.isBeingTrolled(b.getUUID()), "Native transfer did not consume effect/start curse");
            if (feature.equals("cancel")) {
                MahitoTrollHandler.cleanup(b.getUUID()); tick(server);
                check(helper, b.isAlive() && !MahitoTrollHandler.isBeingTrolled(b.getUUID()), "Cancelled curse remains active");
                helper.succeed(); return;
            }
            Object data = data(b.getUUID());
            set(data, "dapTime", System.currentTimeMillis() - (feature.equals("start_handoff") ? 2100 : feature.equals("before_deadline") ? 5500 : 6100));
            set(data, "trollStarted", !feature.equals("start_handoff"));
            if (feature.equals("lethal_callback")) check(helper, !b.isInvulnerableTo(b.level(), b.level().damageSources().magic()), "Mahito lethal fixture is protected from magic damage");
            tick(server);
            if (feature.equals("start_handoff")) {
                check(helper, PoseNetworking.serverAnimation(b.getUUID()) == CoopAnimationHandler.AnimState.MAHITO.ordinal()
                    && b.hasEffect(MobEffects.LEVITATION), "Curse did not take animation/effect ownership");
                tick(server);
                check(helper, PoseNetworking.serverAnimation(b.getUUID()) == CoopAnimationHandler.AnimState.MAHITO.ordinal()
                    && !FacingDapHandler.isActive(b.getUUID()), "Old facing dap erased the curse animation");
            } else if (feature.equals("before_deadline")) {
                check(helper, b.isAlive() && MahitoTrollHandler.isBeingTrolled(b.getUUID()), "Curse fires before six-second boundary");
            } else {
                check(helper, !b.isAlive() && !MahitoTrollHandler.isBeingTrolled(b.getUUID()), "Lethal callback did not retire curse/death safely");
            }
            helper.succeed();
        } finally { config.enableMahito = enabled; }
    }
    private static Object data(UUID player) {
        try { var field = MahitoTrollHandler.class.getDeclaredField("trolledPlayers"); field.setAccessible(true); return ((Map<?, ?>)field.get(null)).get(player); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void set(Object data, String name, Object value) {
        try { var field = data.getClass().getDeclaredField(name); field.setAccessible(true); field.set(data, value); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void tick(MinecraftServer server) {
        for (var listener : com.cooptest.platform.ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
    }
    private MahitoTests() {}
}
