package com.cooptest.gametest;

import com.cooptest.StrongSlapHandler;
import com.cooptest.client.StrongSlapClientHandler;
import com.cooptest.platform.ServerLifecycleEvents;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.storage.LevelResource;

/** Earned status crosses a real integrated-server stop and a different save in the same JVM. */
final class StrongSlapWorldSwitchAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Map<SoundSource, Double> volumes = new EnumMap<>(SoundSource.class);
    private static volatile MinecraftServer departedServer, nextServer;
    private static volatile boolean sawServerStopped;
    private static volatile int stage;
    private static UUID attackerId, victimId;
    private static ServerPlayer departedVictim;
    private static Path departedSave;
    private static long earnedDeadline, nextOpenAt;
    private static boolean opening, listenerRequested, awaitingReconnect, sawOffline, reconnectStarted;
    private static ClientPacketListener departedConnection;

    static boolean enabled() { return Boolean.getBoolean("coopmoves.strongWorldSwitchAudit"); }
    static boolean isState(String action) { return enabled() && (action.equals("world_switch_clean") || action.equals("world_switch_prepared")); }
    static void init() {
        if (!enabled() || !HOST) return;
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (server == departedServer) {
                sawServerStopped = true;
                System.out.println("[World Switch Audit] Actual former integrated server stopped");
            }
        });
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        departedServer = server; attackerId = a; victimId = b;
        departedSave = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        departedVictim = server.getPlayerList().getPlayer(b);
        Long expiry = neck().get(b);
        if (expiry == null || expiry - System.currentTimeMillis() < 170000)
            throw new AssertionError("World switch must begin with a naturally earned three-minute neck status");
        earnedDeadline = expiry;
        stage = 4;
        NetworkVerification.command(server, b, "world_switch_wait");
        NetworkVerification.command(server, a, "world_switch_wait");
        NetworkVerification.expect(server, 134, "world_switch_prepared");
        System.out.println("[World Switch Audit] Earned status retained without reseeding; remainingMs=" + (expiry - System.currentTimeMillis()));
    }
    static boolean command(Minecraft client, String action) {
        if (!enabled()) return false;
        if (action.equals("world_switch_wait")) {
            volumes.putAll(StrongSlapWorkflowNetworkAudit.expectedVolumes());
            departedConnection = client.getConnection();
            awaitingReconnect = true;
            return true;
        }
        if (action.equals("world_switch_leave")) {
            volumes.putAll(StrongSlapWorkflowNetworkAudit.expectedVolumes());
            departedConnection = client.getConnection();
            client.disconnectWithSavingScreen();
            if (client.player != null || client.level != null || !clear() || !restored(client))
                throw new AssertionError("Host world exit retained native level or strong client state: " + detail(client));
            nextOpenAt = System.currentTimeMillis() + 1000;
            System.out.println("[World Switch Audit] Host actually left first save; client state/audio restored");
            return true;
        }
        return false;
    }
    static void clientTick(Minecraft client) {
        if (!enabled()) return;
        if (HOST) {
            if (nextOpenAt != 0 && !opening && System.currentTimeMillis() >= nextOpenAt) {
                if (!sawServerStopped || departedServer.isRunning()) throw new AssertionError("Opening replacement before former server stopped");
                opening = true;
                client.createWorldOpenFlows().openWorld("world-switch-next", () -> {
                    throw new AssertionError("Native replacement world-open flow returned without opening the save");
                });
                System.out.println("[World Switch Audit] Opened different save through native WorldOpenFlows");
            }
            var server = client.getSingleplayerServer();
            if (opening && !listenerRequested && client.player != null && server != null && server != departedServer) {
                listenerRequested = true; nextServer = server;
                server.execute(() -> {
                    try {
                        if (server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(departedSave))
                            throw new AssertionError("Replacement reused the former save path");
                        server.setUsesAuthentication(false);
                        server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                        // Files coordinate readiness only; guest gameplay still travels over native loopback transport.
                        Files.writeString(control(), "replacement-listening");
                        System.out.println("[World Switch Audit] Different native server/save listening; former server stopped=" + sawServerStopped);
                    } catch (java.io.IOException e) { throw new IllegalStateException(e); }
                });
            }
        } else if (awaitingReconnect) {
            if (client.player == null && !sawOffline) {
                if (!clear() || !restored(client)) throw new AssertionError("Guest menu retained strong state/audio: " + detail(client));
                sawOffline = true;
                System.out.println("[World Switch Audit] Guest actually disconnected with first server; state/audio restored");
            }
            if (sawOffline && !reconnectStarted && Files.exists(control())) {
                reconnectStarted = true;
                String address = "127.0.0.1:" + Integer.getInteger("coopmoves.networkAuditPort", 25579);
                ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(address),
                    new ServerData("Different-world audit", address, ServerData.Type.OTHER), false, null);
                System.out.println("[World Switch Audit] Guest reconnecting to replacement server through native ConnectScreen");
            }
        }
    }
    static boolean serverTick(MinecraftServer server) {
        if (!enabled() || stage == 0) return false;
        if (stage == 4 && server == departedServer && NetworkVerification.acknowledgedByBoth()) {
            stage = 1;
            NetworkVerification.waitForRejoin(133);
            NetworkVerification.command(server, attackerId, "world_switch_leave");
        } else if (stage == 1 && server == nextServer) {
            var victim = server.getPlayerList().getPlayer(victimId);
            var attacker = server.getPlayerList().getPlayer(attackerId);
            if (victim != null && attacker != null) {
                if (!sawServerStopped || victim == departedVictim || server == departedServer
                    || System.currentTimeMillis() >= earnedDeadline)
                    throw new AssertionError("Replacement must be a genuinely new live server/player before old status expiry");
                System.out.println("[World Switch Audit] Replacement native player joined; old unexpired status present=" + neck().containsKey(victimId));
                stage = 2;
                NetworkVerification.expect(server, 133, "world_switch_clean");
            }
        } else if (stage == 2 && server == nextServer && NetworkVerification.acknowledgedByBoth()) {
            for (String name : new String[]{"neckBroken", "neckServers", "lastTortureMs", "lastResistDamageMs"}) {
                if (map(name).containsKey(victimId)) throw new AssertionError("Former world retained strong state: " + name);
            }
            stage = 3;
            StrongSlapWorkflowNetworkAudit.restoreConfiguration();
            System.out.println("[World Switch Audit] PASS: naturally earned status did not cross actual server stop, different save and native guest reconnect");
            NetworkVerification.finish(server);
        }
        return true;
    }
    static boolean matches(Minecraft client, String action) {
        if (action.equals("world_switch_prepared")) return awaitingReconnect && client.getConnection() == departedConnection && !volumes.isEmpty();
        return client.getConnection() != departedConnection && (HOST || sawOffline && reconnectStarted)
            && clear() && restored(client);
    }
    static String detail(Minecraft client) {
        return "worldSwitchNeck=" + StrongSlapClientHandler.isNeckBroken() + ", strongFrozen=" + StrongSlapClientHandler.isLocalPlayerFrozen()
            + ", look=" + field("lookLocked") + ", deafened=" + field("deafened") + ", restored=" + restored(client)
            + ", changedConnection=" + (client.getConnection() != departedConnection) + ", sawOffline=" + sawOffline;
    }
    private static boolean clear() {
        return !StrongSlapClientHandler.isNeckBroken() && !StrongSlapClientHandler.isLocalPlayerFrozen()
            && !(boolean)field("lookLocked") && !(boolean)field("deafened");
    }
    private static boolean restored(Minecraft client) {
        return !volumes.isEmpty() && volumes.entrySet().stream().allMatch(e ->
            e.getValue().equals(client.options.getSoundSourceOptionInstance(e.getKey()).get()));
    }
    private static Path control() { return Path.of(System.getProperty("coopmoves.worldSwitchControl")); }
    @SuppressWarnings("unchecked")
    private static Map<UUID, Long> neck() {
        return (Map<UUID, Long>)map("neckBroken");
    }
    private static Map<?, ?> map(String name) {
        try { var f = StrongSlapHandler.class.getDeclaredField(name); f.setAccessible(true); return (Map<?, ?>)f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object field(String name) {
        try { var f = StrongSlapClientHandler.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private StrongSlapWorldSwitchAudit() {}
}
