package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.QTEButtonPressPayload;
import com.cooptest.StrongSlapHandler;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Actual back-facing entry, native lifecycle callbacks and captured movement/look releases. */
final class StrongSlapTests {
    static final List<String> CASES = List.of("short_charge", "front_gate", "start", "wrong_button", "attacker_leave", "victim_leave",
        "attacker_lifecycle", "victim_lifecycle", "missing_attacker", "missing_victim", "dead_attacker", "dead_victim",
        "spectator", "stale_actor", "dimension", "mount_cancel");
    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> {
            try (var actors = new TestPlayers(helper, "strong-" + feature)) {
                var a = actors.first; var b = actors.second;
                var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
                var cfg = CoopMovesConfig.get(); boolean smooth = cfg.enableStrongSlapSmoothTp;
                cfg.enableStrongSlapSmoothTp = true;
                try {
                    a.setYRot(-90); a.setYHeadRot(-90); b.setYRot(-90); b.setYHeadRot(-90);
                    if (feature.equals("short_charge")) {
                        check(helper, !StrongSlapHandler.tryStrongSlap(a, 299), "Strong slap accepted a short charge");
                    } else if (feature.equals("front_gate")) {
                        b.setYRot(90); b.setYHeadRot(90);
                        check(helper, !StrongSlapHandler.tryStrongSlap(a, 500), "Strong slap accepted a front-facing target");
                    } else {
                        check(helper, StrongSlapHandler.tryStrongSlap(a, 500), "Back-facing strong slap did not start");
                        for (int i = 0; i < 5; i++) tick(a.level().getServer());
                        check(helper, StrongSlapHandler.isAttackerInSession(a.getUUID()) && StrongSlapHandler.isVictimInSession(b.getUUID())
                            && freezes(a, true) == 1 && locks(a, true) == 1 && locks(b, true) == 1,
                            "Strong slap did not freeze/align the attacker and lock both roles");
                        if (feature.equals("wrong_button")) {
                            Object session = sessions().get(a.getUUID());
                            invoke("openQTEStage", new Class<?>[]{ServerPlayer.class, session.getClass()}, a, session);
                            GameTestPlatform.receive(a, new QTEButtonPressPayload("H"));
                        } else switch (feature) {
                            case "start" -> { }
                            case "attacker_leave" -> StrongSlapHandler.onPlayerLeave(a.getUUID());
                            case "victim_leave" -> StrongSlapHandler.onPlayerLeave(b.getUUID());
                            case "attacker_lifecycle" -> GameTestPlatform.logout(a);
                            case "victim_lifecycle" -> GameTestPlatform.logout(b);
                            case "missing_attacker" -> lookup.remove(a.getUUID());
                            case "missing_victim" -> lookup.remove(b.getUUID());
                            case "dead_attacker" -> a.setHealth(0);
                            case "dead_victim" -> b.setHealth(0);
                            case "spectator" -> b.setGameMode(GameType.SPECTATOR);
                            case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "strong-new-instance", b.getUUID()));
                            case "dimension" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                                b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "strong-new-world", b.getUUID()));
                            case "mount_cancel" -> check(helper, a.startRiding(b, true, true), "Strong mount fixture could not mount");
                            default -> throw new IllegalArgumentException(feature);
                        }
                        if (!feature.equals("start")) {
                            tick(a.level().getServer());
                            check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID()) && !StrongSlapHandler.isVictimInSession(b.getUUID()),
                                "Interrupted strong slap retained its pair: " + feature);
                            if (!feature.equals("missing_attacker")) check(helper, freezes(a, false) == 1 && locks(a, false) == 1,
                                "Strong slap stranded attacker movement/look state: " + feature);
                            if (!List.of("missing_victim", "stale_actor", "dimension").contains(feature)) check(helper, locks(b, false) == 1,
                                "Strong slap stranded victim look state: " + feature);
                            if (feature.equals("missing_attacker")) check(helper, locks(b, false) == 1,
                                "Absent attacker did not release surviving victim look state");
                            if (feature.equals("mount_cancel")) check(helper, a.getVehicle() == b, "Strong cancellation removed a new mount");
                        }
                    }
                    System.out.println("[Strong Slap Audit] " + feature + " passed"); helper.succeed();
                } finally { lookup.put(a.getUUID(), a); lookup.put(b.getUUID(), b); cfg.enableStrongSlapSmoothTp = smooth; }
            }
        });
    }
    private static long freezes(ServerPlayer p, boolean state) { return TestPackets.received(p.getUUID(), StrongSlapHandler.MoveFreezePayload.class)
        .stream().filter(packet -> packet.playerId().equals(p.getUUID()) && packet.frozen() == state).count(); }
    private static long locks(ServerPlayer p, boolean state) { return TestPackets.received(p.getUUID(), StrongSlapHandler.LookLockPayload.class)
        .stream().filter(packet -> packet.playerId().equals(p.getUUID()) && packet.locked() == state).count(); }
    private static Map<?, ?> sessions() {
        try { var field = StrongSlapHandler.class.getDeclaredField("sessions"); field.setAccessible(true); return (Map<?, ?>)field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void tick(MinecraftServer server) { invoke("tick", new Class<?>[]{MinecraftServer.class}, server); }
    private static void invoke(String name, Class<?>[] types, Object... args) {
        try { var method = StrongSlapHandler.class.getDeclaredMethod(name, types); method.setAccessible(true); method.invoke(null, args); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private StrongSlapTests() {}
}
