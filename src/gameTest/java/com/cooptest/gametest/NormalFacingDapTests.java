package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.NormalFacingDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Actual normal-facing entry and native packet capture, distinct from facing-perfect. */
final class NormalFacingDapTests {
    static final List<String> CASES = List.of("start", "duplicate_start", "missing_player", "death", "cleanup", "lifecycle",
        "spectator", "stale_actor", "dimension", "superseded_animation", "mount_cancel", "runtime_disable", "invalid_same_player", "stale_hold");
    static void run(GameTestHelper helper, String feature) {
        helper.runAfterDelay(20, () -> {
            try (var actors = new TestPlayers(helper, "normal-" + feature)) {
                var a = actors.first; var b = actors.second;
                var lookup = CoopMovesGameTests.testPlayers(a.level().getServer());
                try {
                    if (feature.equals("invalid_same_player")) {
                        NormalFacingDapHandler.start(a, a);
                        check(helper, !NormalFacingDapHandler.isActive(a.getUUID()) && freezes(a, true) == 0,
                            "Normal-facing entry accepted the same player twice");
                    } else {
                        NormalFacingDapHandler.start(a, b);
                        check(helper, NormalFacingDapHandler.isActive(a.getUUID()) && NormalFacingDapHandler.isActive(b.getUUID())
                            && freezes(a, true) == 1 && freezes(b, true) == 1 && sessions(a, true) == 1 && sessions(b, true) == 1,
                            "Normal-facing entry did not notify/freeze both roles");
                        if (feature.equals("duplicate_start")) {
                            NormalFacingDapHandler.start(a, b);
                            check(helper, freezes(a, true) == 1 && sessions(a, true) == 1, "Duplicate normal-facing start repeated its freeze/session");
                        } else if (feature.equals("stale_hold")) {
                            var stale = GameTestPlatform.testPlayer(b.level(), "normal-stale-input", b.getUUID());
                            NormalFacingDapHandler.onLoopHold(stale);
                            Object session = session(b.getUUID());
                            String field = b.getUUID().equals(value(session, "a")) ? "holdA" : "holdB";
                            check(helper, (long)value(session, field) == 0, "Stale player instance refreshed a normal-facing hold");
                        } else if (!feature.equals("start")) {
                            switch (feature) {
                                case "cleanup" -> NormalFacingDapHandler.cleanup(b.getUUID());
                                case "lifecycle" -> PlayerCleanupHandler.cleanup(b);
                                case "missing_player" -> lookup.remove(b.getUUID());
                                case "death" -> b.setHealth(0);
                                case "spectator" -> b.setGameMode(GameType.SPECTATOR);
                                case "stale_actor" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(b.level(), "normal-new-instance", b.getUUID()));
                                case "dimension" -> lookup.put(b.getUUID(), GameTestPlatform.testPlayer(
                                    b.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), "normal-new-world", b.getUUID()));
                                case "superseded_animation" -> PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
                                case "mount_cancel" -> check(helper, a.startRiding(b, true, true), "Normal-facing mount fixture failed");
                                case "runtime_disable" -> {
                                    var cfg = CoopMovesConfig.get(); boolean before = cfg.enableDap;
                                    try { cfg.enableDap = false; tick(a.level().getServer()); } finally { cfg.enableDap = before; }
                                }
                                default -> throw new IllegalArgumentException(feature);
                            }
                            if (!feature.equals("runtime_disable")) tick(a.level().getServer());
                            check(helper, !NormalFacingDapHandler.isActive(a.getUUID()) && !NormalFacingDapHandler.isActive(b.getUUID()),
                                "Cancelled/invalid normal-facing pair retained its session: " + feature);
                            check(helper, freezes(a, false) == 1 && sessions(a, false) == 1,
                                "Normal-facing cancellation stranded the surviving freeze/client session: " + feature);
                            if (feature.equals("superseded_animation")) check(helper, TestPackets.received(a.getUUID(), PoseNetworking.AnimStateSyncPayload.class)
                                .stream().noneMatch(packet -> packet.playerId().equals(a.getUUID()) && packet.animStateOrdinal() == AnimState.NONE.ordinal()),
                                "Normal-facing cancellation reset a replacement animation");
                            if (feature.equals("mount_cancel")) check(helper, a.getVehicle() == b, "Normal-facing cancellation removed a newer mount");
                        }
                    }
                    System.out.println("[Normal Facing Audit] " + feature + " passed");
                    helper.succeed();
                } finally { lookup.put(b.getUUID(), b); }
            }
        });
    }
    private static long freezes(ServerPlayer player, boolean frozen) {
        return TestPackets.received(player.getUUID(), ChargedDapHandler.PerfectDapFreezePayload.class).stream()
            .filter(packet -> packet.frozen() == frozen).count();
    }
    private static long sessions(ServerPlayer player, boolean active) {
        return TestPackets.received(player.getUUID(), NormalFacingDapHandler.FaceDapSessionPayload.class).stream()
            .filter(packet -> packet.active() == active).count();
    }
    @SuppressWarnings("unchecked")
    private static Object session(UUID player) {
        try { var field = NormalFacingDapHandler.class.getDeclaredField("sessions"); field.setAccessible(true);
            return ((Map<UUID, ?>)field.get(null)).get(player); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static Object value(Object session, String name) {
        try { var field = session.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(session); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void tick(MinecraftServer server) {
        try { var method = NormalFacingDapHandler.class.getDeclaredMethod("tick", MinecraftServer.class);
            method.setAccessible(true); method.invoke(null, server); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private NormalFacingDapTests() {}
}
