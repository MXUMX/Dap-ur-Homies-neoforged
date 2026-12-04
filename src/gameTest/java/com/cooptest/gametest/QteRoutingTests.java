package com.cooptest.gametest;

import com.cooptest.*;
import com.cooptest.platform.ServerTickEvents;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Registered input and tick paths; ability QTE windows are seeded, not full ability playthroughs. */
final class QteRoutingTests {
    static final List<String> CASES = List.of("paired", "solo", "timeout", "strong_slap", "huddle",
        "disabled_routes", "invalid_input", "stale_sender");

    static void bootCheck(GameTestHelper helper) {
        check(helper, GameTestPlatform.hasReceiver(QTEButtonPressPayload.ID.id()), "Shared QTE input receiver missing");
        System.out.println("[QTE Routing Audit] Shared receiver registered; enableDap=" + CoopMovesConfig.get().enableDap);
    }

    static void run(GameTestHelper helper, String feature) {
        bootCheck(helper);
        var cfg = CoopMovesConfig.get();
        boolean dap = cfg.enableDap, slap = cfg.enableSlap, highFive = cfg.enableHighFive;
        boolean smooth = cfg.enableStrongSlapSmoothTp;
        try (var actors = new TestPlayers(helper, "qte")) {
            cfg.enableDap = false;
            cfg.enableSlap = true;
            cfg.enableHighFive = true;
            var a = actors.first;
            var b = actors.second;
            var server = helper.getLevel().getServer();
            switch (feature) {
                case "paired" -> {
                    int[] stages = {0}, success = {0}, failure = {0};
                    var session = QTEManager.triggerQTE(a, b, 3, (p, q) -> success[0]++, (p, q) -> failure[0]++,
                        (p, q, stage) -> { check(helper, stage == ++stages[0], "QTE stage ran out of order or twice"); });
                    for (int stage = 1; stage <= 3; stage++) {
                        press(a, session.expectedButton);
                        check(helper, !session.player1Pressed && !session.player2Pressed, "Early QTE input counted");
                        ticks(server, session.delayTicks);
                        check(helper, session.phase == QTEManager.QTESession.QTEPhase.ACTIVE, "QTE clock stopped with daps disabled");
                        press(a, session.expectedButton.equals("G") ? "H" : "G");
                        check(helper, !session.player1Pressed, "Wrong button counted");
                        press(a, session.expectedButton);
                        press(a, session.expectedButton);
                        check(helper, stages[0] == stage - 1, "One player completed the pair's QTE");
                        press(b, session.expectedButton);
                        check(helper, stages[0] == stage && failure[0] == 0, "Pair input failed to advance QTE");
                        if (stage < 3) ticks(server, 10);
                    }
                    ticks(server, 2);
                    check(helper, success[0] == 1 && failure[0] == 0 && !QTEManager.isInQTE(a.getUUID())
                        && !QTEManager.isInQTE(b.getUUID()), "Completed QTE did not clean both participants exactly once");
                    check(helper, TestPackets.received(a.getUUID(), QTEWindowPayload.class).size() == 3
                        && TestPackets.received(b.getUUID(), QTEWindowPayload.class).size() == 3
                        && TestPackets.received(a.getUUID(), QTEClearPayload.class).size() == 3
                        && TestPackets.received(b.getUUID(), QTEClearPayload.class).size() == 3, "QTE window/clear delivery changed");
                }
                case "solo" -> {
                    int[] success = {0};
                    var session = QTEManager.triggerQTESolo(a, 1, (p, q) -> success[0]++, (p, q) -> {}, null);
                    ticks(server, session.delayTicks);
                    press(a, session.expectedButton);
                    ticks(server, 3);
                    check(helper, success[0] == 0, "Solo QTE completed before its synthetic partner delay");
                    ticks(server, 1);
                    check(helper, success[0] == 1 && !QTEManager.isInQTE(a.getUUID()), "Solo QTE stopped when daps were disabled");
                }
                case "timeout" -> {
                    int[] success = {0}, failure = {0};
                    var session = QTEManager.triggerQTE(a, b, 1, (p, q) -> success[0]++, (p, q) -> failure[0]++, null);
                    ticks(server, session.delayTicks + session.windowTicks + 4);
                    check(helper, success[0] == 0 && failure[0] == 1 && !QTEManager.isInQTE(a.getUUID())
                        && !QTEManager.isInQTE(b.getUUID()), "Unanswered QTE did not time out/clean both players with daps disabled");
                    check(helper, TestPackets.received(a.getUUID(), QTEClearPayload.class).size() == 1
                        && TestPackets.received(b.getUUID(), QTEClearPayload.class).size() == 1, "QTE timeout did not clear both clients");
                }
                case "strong_slap" -> {
                    cfg.enableStrongSlapSmoothTp = true;
                    var session = strongSlap(helper, a, b);
                    press(a, "G");
                    check(helper, field(session, "currentStage").getInt(session) == 1
                        && !field(session, "qteOpen").getBoolean(session), "Strong slap did not receive shared G input");
                    openStrongSlap(a, session);
                    press(a, "H");
                    check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID())
                        && !StrongSlapHandler.isVictimInSession(b.getUUID()), "Wrong-button strong slap did not cancel both roles");
                    for (var p : List.of(a, b)) {
                        var packets = TestPackets.received(p.getUUID(), StrongSlapHandler.MoveFreezePayload.class);
                        check(helper, !packets.isEmpty() && !packets.getLast().frozen(), "Strong slap cancellation retained movement freeze");
                    }
                }
                case "huddle" -> {
                    Object session = huddle(a, b);
                    press(a, "G"); press(b, "G");
                    check(helper, hits(session).containsAll(List.of(a.getUUID(), b.getUUID())), "Huddle did not receive both players' shared QTE input");
                    press(a, "FAIL");
                    check(helper, !HuddleHandler.isInHuddle(a.getUUID()) && !HuddleHandler.isInHuddle(b.getUUID()),
                        "Explicit huddle failure did not clean both participants");
                }
                case "disabled_routes" -> {
                    cfg.enableStrongSlapSmoothTp = true;
                    Object strong = strongSlap(helper, a, b);
                    var c = actors.add("qte-huddle-c"); var d = actors.add("qte-huddle-d");
                    Object huddle = huddle(c, d);
                    cfg.enableSlap = false; cfg.enableHighFive = false;
                    press(a, "G"); press(c, "G");
                    check(helper, field(strong, "qteOpen").getBoolean(strong) && hits(huddle).isEmpty(),
                        "Disabled feature still consumed shared QTE input");
                }
                case "invalid_input" -> {
                    cfg.enableStrongSlapSmoothTp = true;
                    Object session = strongSlap(helper, a, b);
                    for (String button : new String[]{"", "g", "invalid", "G".repeat(300)}) press(a, button);
                    check(helper, StrongSlapHandler.isAttackerInSession(a.getUUID())
                        && field(session, "qteOpen").getBoolean(session), "Malformed button was dispatched into an ability");
                    press(a, "FAIL");
                    check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID()), "Legitimate FAIL no longer reaches the active ability");
                }
                case "stale_sender" -> {
                    var session = QTEManager.triggerQTE(a, b, 1, (p, q) -> {}, (p, q) -> {}, null);
                    session.phase = QTEManager.QTESession.QTEPhase.ACTIVE;
                    var players = CoopMovesGameTests.testPlayers(server);
                    players.put(a.getUUID(), GameTestPlatform.testPlayer(helper.getLevel(), "qte-replacement", a.getUUID()));
                    try {
                        press(a, session.expectedButton);
                        check(helper, !session.player1Pressed, "Superseded player session supplied QTE input");
                    } finally { players.put(a.getUUID(), a); }
                }
                default -> throw new IllegalArgumentException(feature);
            }
            System.out.println("[QTE Routing Audit] " + feature + " passed; enableDap=false");
            helper.succeed();
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
        finally {
            cfg.enableDap = dap; cfg.enableSlap = slap; cfg.enableHighFive = highFive;
            cfg.enableStrongSlapSmoothTp = smooth;
        }
    }

    private static void press(ServerPlayer player, String button) { GameTestPlatform.receive(player, new QTEButtonPressPayload(button)); }
    private static void ticks(MinecraftServer server, int count) {
        for (int i = 0; i < count; i++) for (var listener : ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
    }
    private static Object strongSlap(GameTestHelper helper, ServerPlayer a, ServerPlayer b) throws ReflectiveOperationException {
        a.setYHeadRot(a.getYRot());
        b.setYRot(a.getYRot());
        b.setYHeadRot(a.getYRot());
        check(helper, StrongSlapHandler.tryStrongSlap(a, 500), "Back-facing strong slap fixture did not start");
        Object session = map(StrongSlapHandler.class, "sessions").get(a.getUUID());
        openStrongSlap(a, session);
        return session;
    }
    private static void openStrongSlap(ServerPlayer player, Object session) throws ReflectiveOperationException {
        var method = StrongSlapHandler.class.getDeclaredMethod("openQTEStage", ServerPlayer.class, session.getClass());
        method.setAccessible(true); method.invoke(null, player, session);
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object huddle(ServerPlayer a, ServerPlayer b) throws ReflectiveOperationException {
        var type = Class.forName("com.cooptest.HuddleHandler$HuddleSession");
        var constructor = type.getDeclaredConstructor(List.class); constructor.setAccessible(true);
        Object session = constructor.newInstance(List.of(a.getUUID(), b.getUUID()));
        var stage = field(session, "stage");
        stage.set(session, Enum.valueOf((Class)stage.getType(), "QTE"));
        field(session, "qteOpen").setBoolean(session, true);
        field(session, "qteStep").setInt(session, 1);
        field(session, "qteBtn1").set(session, "G");
        field(session, "center").set(session, a.position().add(b.position()).scale(.5));
        String key = a.getUUID().compareTo(b.getUUID()) < 0 ? a.getUUID() + ":" + b.getUUID() : b.getUUID() + ":" + a.getUUID();
        map(HuddleHandler.class, "sessions").put(key, session);
        map(HuddleHandler.class, "playerSession").put(a.getUUID(), key);
        map(HuddleHandler.class, "playerSession").put(b.getUUID(), key);
        return session;
    }
    @SuppressWarnings("unchecked") private static Set<UUID> hits(Object session) throws ReflectiveOperationException {
        return (Set<UUID>)field(session, "qteHits").get(session);
    }
    private static Field field(Object object, String name) throws ReflectiveOperationException {
        var field = object.getClass().getDeclaredField(name); field.setAccessible(true); return field;
    }
    @SuppressWarnings("unchecked") private static Map<Object, Object> map(Class<?> owner, String name) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name); field.setAccessible(true); return (Map<Object, Object>)field.get(null);
    }
    private QteRoutingTests() {}
}
