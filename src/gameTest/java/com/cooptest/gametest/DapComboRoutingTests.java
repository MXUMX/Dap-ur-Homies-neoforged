package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.DapComboChain;
import com.cooptest.DapFlair;
import com.cooptest.QTEButtonPressPayload;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Real input router and combo clock, with selected buttons and a concurrent native flair window. */
final class DapComboRoutingTests {
    static final List<String> CASES = List.of("first_g", "first_h", "rapid_g", "flair_only", "disabled_combo", "configuration");
    static void run(GameTestHelper helper, String feature) {
        var cfg = CoopMovesConfig.get(); boolean dap = cfg.enableDap, combo = cfg.enableDapCombo;
        cfg.enableDap = true; cfg.enableDapCombo = true;
        try (var actors = new TestPlayers(helper, "combo-routing")) {
            if (feature.equals("configuration")) {
                check(helper, new CoopMovesConfig().enableDapCombo, "Fresh configs do not enable the modern combo default");
                check(helper, !new com.google.gson.Gson().fromJson("{\"enableDapCombo\":false}", CoopMovesConfig.class).enableDapCombo,
                    "Explicit existing disabled combo preference was overridden");
                helper.succeed(); return;
            }
            var a = actors.first; var b = actors.second;
            DapFlair.open(a.level(), a.position(), a, b, 0, 3, false);
            Object flair = map(DapFlair.class, "windows").get(a.getUUID());
            if (feature.equals("flair_only")) {
                press(a, "G"); press(b, "G");
                check(helper, flag(flair, "pressedA") && flag(flair, "pressedB"), "Ordinary flair no longer receives G outside a combo");
            } else {
                DapComboChain.startCombo(a, b, a.position());
                var session = (DapComboChain.ComboSession)map(DapComboChain.class, "activeCombos").get(a.getUUID());
                session.expectedButton = feature.equals("first_h") ? "H" : "G";
                tick(a, 8);
                if (feature.equals("disabled_combo")) cfg.enableDapCombo = false;
                press(a, session.expectedButton); press(b, session.expectedButton);
                if (feature.equals("disabled_combo")) {
                    check(helper, !session.p1Pressed && !session.p2Pressed && flag(flair, "pressedA") && flag(flair, "pressedB"),
                        "Disabled combo consumed input or suppressed ordinary flair");
                } else {
                    check(helper, session.p1Pressed && session.p2Pressed && !flag(flair, "pressedA") && !flag(flair, "pressedB"),
                        "Active combo lost its prompt input to the concurrent flair window");
                    tick(a, 10); check(helper, session.stage == 1, "Accepted first pair did not enter extend stage");
                    if (feature.equals("rapid_g")) {
                        session.expectedButton = "G"; press(a, "G"); press(b, "G"); tick(a, 24);
                        check(helper, session.stage == 2, "Accepted extend input did not enter rapid stage");
                        session.expectedButton = "G";
                        for (int i = 0; i < 3; i++) { press(a, "G"); press(b, "G"); }
                        check(helper, session.p1RapidCount == 3 && session.p2RapidCount == 3, "Rapid combo input was lost or counted twice");
                        tick(a, 42); check(helper, session.stage == 3, "Three rapid presses per player did not reach the finale");
                    }
                }
            }
            helper.succeed();
        } finally { cfg.enableDap = dap; cfg.enableDapCombo = combo; }
    }
    private static void press(ServerPlayer player, String button) { GameTestPlatform.receive(player, new QTEButtonPressPayload(button)); }
    private static void tick(ServerPlayer player, int count) { for (int i = 0; i < count; i++) DapComboChain.tick(player.level().getServer()); }
    private static Map<?, ?> map(Class<?> type, String name) {
        try { var f = type.getDeclaredField(name); f.setAccessible(true); return (Map<?, ?>)f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static boolean flag(Object object, String name) {
        try { var f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.getBoolean(object); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private DapComboRoutingTests() {}
}
