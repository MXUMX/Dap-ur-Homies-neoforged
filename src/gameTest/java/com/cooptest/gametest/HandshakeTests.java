package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.HighFiveHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.highfive.HighFiveShakeHandler;
import com.cooptest.highfive.HighFiveShakeHandler.Dir;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class HandshakeTests {
    static final List<String> CASES = List.of("arm", "combos", "inputs", "clashes", "watchdog", "cleanup", "reentry", "invalid_input");

    static void run(GameTestHelper helper, String feature) {
        var level = helper.getLevel();
        var server = level.getServer();
        var a = CoopMovesGameTests.testPlayer(level, "shake-first");
        var b = CoopMovesGameTests.testPlayer(level, "shake-second");
        var first = a.getUUID().compareTo(b.getUUID()) < 0 ? a : b;
        var second = first == a ? b : a;
        first.setPos(0, 100, 0);
        second.setPos(1.3, 100, 0);
        var players = CoopMovesGameTests.testPlayers(server);
        players.put(a.getUUID(), a);
        players.put(b.getUUID(), b);
        boolean enabled = CoopMovesConfig.get().enableHighFive;
        CoopMovesConfig.get().enableHighFive = true;
        UUID id = first.getUUID(), partner = second.getUUID();
        long now = System.currentTimeMillis();
        try {
            if (feature.equals("arm")) {
                call("toggleArmed", new Class<?>[]{ServerPlayer.class}, first);
                check(helper, !HighFiveShakeHandler.isArmed(id), "Handshake armed without a raised hand");
                HighFiveHandler.handRaisedTime.put(id, now);
                call("toggleArmed", new Class<?>[]{ServerPlayer.class}, first);
                check(helper, HighFiveShakeHandler.isArmed(id), "Raised hand did not arm handshake");
                check(helper, HighFiveHandler.isInBlockingState(id), "Ordinary high five can steal a claimed player");
                call("toggleArmed", new Class<?>[]{ServerPlayer.class}, first);
                check(helper, !HighFiveShakeHandler.isArmed(id), "Second arm toggle did not disarm");
                call("toggleArmed", new Class<?>[]{ServerPlayer.class}, first);
                state("armedAt").put(id, now - 8000);
                tick(server);
                check(helper, !HighFiveShakeHandler.isArmed(id), "Handshake arming did not expire");
                returnSuccess(helper, feature);
                return;
            }
            start(first, second, now);
            check(helper, HighFiveShakeHandler.isInHandshake(id) && HighFiveShakeHandler.isInHandshake(partner), "Handshake did not claim both players");
            switch (feature) {
                case "combos" -> {
                    for (Dir[] directions : new Dir[][]{{Dir.W, Dir.S}, {Dir.S, Dir.W}, {Dir.A, Dir.A}, {Dir.D, Dir.D}}) {
                        resolve(server, first, second, directions[0], directions[1], now);
                        check(helper, state("sessionPhase").get(id).toString().equals("ANIMATING"), "Successful handshake combo did not animate");
                        check(helper, (int)state("streakCount").get(id) > 0, "Handshake streak did not advance");
                    }
                    check(helper, (int)state("streakCount").get(id) == 4, "Four original combo mappings were not retained");
                }
                case "inputs" -> {
                    call("enterIdle", new Class<?>[]{ServerPlayer.class, ServerPlayer.class, UUID.class, UUID.class, long.class},
                            first, second, id, partner, now - 500);
                    direction(first, Dir.W);
                    check(helper, state("lockedDirection").get(id) == Dir.W, "First rising directional input was not locked");
                    direction(first, Dir.NONE);
                    direction(first, Dir.D);
                    check(helper, state("lockedDirection").get(id) == Dir.W, "Fast second press overwrote the accepted input");
                    state("lockedDirection").remove(id);
                    state("prevRawDirection").put(id, Dir.NONE);
                    state("lastAcceptedPressTime").put(id, now - 1000);
                    state("recentInputs").put(id, new ArrayDeque<>(List.of(Dir.A, Dir.A)));
                    direction(first, Dir.A);
                    check(helper, !state("lockedDirection").containsKey(id), "Three consecutive identical directions were accepted");
                }
                case "clashes" -> {
                    resolve(server, first, second, Dir.W, Dir.W, now);
                    check(helper, HighFiveShakeHandler.isInHandshake(id), "First clash ended the handshake early");
                    resolve(server, first, second, Dir.W, Dir.W, now);
                    check(helper, !HighFiveShakeHandler.isInHandshake(id) && !HighFiveShakeHandler.isInHandshake(partner), "Two clashes did not release both players");
                    check(helper, list("scheduled").isEmpty() && list("pendingRepos").isEmpty(), "Clash cancellation retained delayed movement/effects");
                }
                case "watchdog" -> {
                    state("lastRealInputTime").put(id, now - 9000);
                    state("lastRealInputTime").put(partner, now - 9000);
                    tick(server);
                    check(helper, !HighFiveShakeHandler.isInHandshake(id), "Stalled handshake survived watchdog");
                }
                case "cleanup" -> {
                    resolve(server, first, second, Dir.D, Dir.D, now);
                    check(helper, !list("scheduled").isEmpty(), "Fixture did not schedule original impact/reposition timings");
                    PlayerCleanupHandler.cleanup(first);
                    check(helper, !HighFiveShakeHandler.isInHandshake(id) && !HighFiveShakeHandler.isInHandshake(partner), "Lifecycle cleanup retained partner");
                    check(helper, list("scheduled").isEmpty() && list("pendingRepos").isEmpty() && state("sessionTokens").isEmpty(), "Lifecycle cleanup retained owned work");
                }
                case "reentry" -> {
                    boolean[] ran = {false};
                    call("schedule", new Class<?>[]{ServerPlayer.class, ServerPlayer.class, long.class, Runnable.class}, first, second, now, (Runnable)() -> ran[0] = true);
                    Object stale = list("scheduled").getLast();
                    HighFiveShakeHandler.cleanup(server, id);
                    start(first, second, now);
                    list("scheduled").add(stale);
                    call("drainScheduled", new Class<?>[]{MinecraftServer.class, long.class}, server, now + 60000);
                    check(helper, !ran[0] && HighFiveShakeHandler.isInHandshake(id), "Old delayed work acted on a replacement handshake");
                }
                case "invalid_input" -> {
                    if (GameTestPlatform.hasReceiver(HighFiveShakeHandler.ShakeDirPayload.ID.id())) {
                        GameTestPlatform.receive(first, new HighFiveShakeHandler.ShakeDirPayload(-1));
                        GameTestPlatform.receive(first, new HighFiveShakeHandler.ShakeDirPayload(Integer.MAX_VALUE));
                        check(helper, state("heldDirection").isEmpty(), "Invalid direction mutated handshake input state");
                    } else check(helper, !enabled, "Enabled handshake has no server receiver");
                }
                default -> throw new IllegalArgumentException(feature);
            }
            returnSuccess(helper, feature);
        } finally {
            CoopMovesConfig.get().enableHighFive = enabled;
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player);
                players.remove(player.getUUID());
            }
        }
    }

    private static void returnSuccess(GameTestHelper helper, String feature) {
        System.out.println("[Handshake Audit] " + feature + " passed");
        helper.succeed();
    }
    private static void start(ServerPlayer first, ServerPlayer second, long now) {
        call("startHandshake", new Class<?>[]{ServerPlayer.class, ServerPlayer.class, long.class}, first, second, now);
    }
    private static void tick(MinecraftServer server) { call("tick", new Class<?>[]{MinecraftServer.class}, server); }
    private static void direction(ServerPlayer player, Dir dir) {
        call("onDirReceived", new Class<?>[]{ServerPlayer.class, UUID.class, Dir.class}, player, player.getUUID(), dir);
    }
    private static void resolve(MinecraftServer server, ServerPlayer first, ServerPlayer second, Dir a, Dir b, long now) {
        call("resolveMove", new Class<?>[]{MinecraftServer.class, ServerPlayer.class, ServerPlayer.class, UUID.class, UUID.class, Dir.class, Dir.class, boolean.class, long.class},
                server, first, second, first.getUUID(), second.getUUID(), a, b, false, now);
    }
    private static Object call(String name, Class<?>[] types, Object... arguments) {
        try {
            var method = HighFiveShakeHandler.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(null, arguments);
        } catch (InvocationTargetException exception) {
            throw new IllegalStateException("Handshake test call failed: " + name, exception.getCause());
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    @SuppressWarnings("unchecked")
    private static Map<Object, Object> state(String name) { return (Map<Object, Object>)field(name); }
    @SuppressWarnings("unchecked")
    private static List<Object> list(String name) { return (List<Object>)field(name); }
    private static Object field(String name) {
        try {
            var field = HighFiveShakeHandler.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
}
