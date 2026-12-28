package com.cooptest.gametest;

import com.cooptest.StrongSlapHandler;
import com.cooptest.client.StrongSlapClientHandler;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ClientPlayConnectionEvents;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Separate long-running socket probe: earned status, actual reconnect, unshortened expiry and native enchanted cure. */
final class StrongSlapRejoinNetworkAudit {
    private static final Set<String> STATES = Set.of("strong_rejoin_online", "strong_rejoin_expired", "strong_rejoin_reapplied", "strong_rejoin_cured");
    private static final Map<SoundSource, Double> volumes = new EnumMap<>(SoundSource.class);
    private static ClientPacketListener departedConnection;
    private static UUID localId, victimId;
    private static long reconnectAt, originalClientDeadline, originalServerDeadline;
    private static boolean reconnectPending, reconnectStarted, sawOffline, waitServerRejoin, useEnchanted;
    private static ServerPlayer departedPlayer;
    static boolean enabled() { return Boolean.getBoolean("coopmoves.strongRejoinOnlyAudit"); }
    static boolean isState(String action) { return STATES.contains(action); }
    static int timeoutTicks(String action) { return action.equals("strong_rejoin_expired") ? 4200 : 160; }
    static boolean command(Minecraft client, String action) {
        if (action.equals("strong_rejoin_disconnect")) {
            volumes.putAll(StrongSlapWorkflowNetworkAudit.expectedVolumes());
            departedConnection = client.getConnection(); localId = client.player.getUUID();
            originalClientDeadline = (long)field("lockEndTime");
            client.disconnectFromWorld(Component.literal("Strong rejoin audit"));
            if (client.player != null || client.level != null)
                throw new AssertionError("Normal guest quit did not close its native world: " + detail(client));
            reconnectAt = System.currentTimeMillis() + 1000; reconnectPending = true;
            return true;
        }
        if (action.equals("strong_rejoin_enchanted")) { useEnchanted = true; return true; }
        if (action.equals("strong_rejoin_stale")) {
            var listeners = ClientPlayConnectionEvents.DISCONNECT.listeners().stream()
                .filter(listener -> listener.getClass().getNestHost() == StrongSlapClientHandler.class).toList();
            if (listeners.size() != 1) throw new AssertionError("Expected one strong disconnect owner");
            listeners.getFirst().onPlayDisconnect(departedConnection, client);
            client.execute(() -> {
                if (!StrongSlapClientHandler.isNeckBroken() || !(boolean)field("deafened"))
                    throw new AssertionError("Stale old-connection callback erased the actual rejoined effect");
                System.out.println("[Strong Rejoin Audit] Synthetic stale old-connection callback preserved the actual rejoined status");
            });
            return true;
        }
        return false;
    }
    static void clientTick(Minecraft client) {
        if (!enabled()) return;
        if (reconnectPending && System.currentTimeMillis() >= reconnectAt) {
            if (client.player != null || !clear() || !restored(client)) throw new AssertionError("Menu tick retained strong state");
            System.out.println("[Strong Rejoin Audit] Guest actually disconnected; native world absent; sound and controls restored");
            String address = "127.0.0.1:" + Integer.getInteger("coopmoves.networkAuditPort", 25579);
            reconnectPending = false; reconnectStarted = true;
            ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(address),
                new ServerData("Strong rejoin audit", address, ServerData.Type.OTHER), false, null);
            System.out.println("[Strong Rejoin Audit] Reconnecting through native ConnectScreen to loopback");
        }
        if (useEnchanted && client.player != null && client.player.getMainHandItem().is(Items.ENCHANTED_GOLDEN_APPLE)) {
            useEnchanted = false;
            client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            System.out.println("[Strong Rejoin Audit] Native enchanted golden apple used");
        }
    }
    static boolean matches(Minecraft client, String action, UUID a, UUID b) {
        boolean attacker = client.player.getUUID().equals(a);
        if (attacker) return !StrongSlapClientHandler.isNeckBroken() && !StrongSlapClientHandler.isLocalPlayerFrozen();
        if (action.equals("strong_rejoin_online")) return reconnectStarted && client.getConnection() != departedConnection
            && client.player.getUUID().equals(localId) && StrongSlapClientHandler.isNeckBroken() && (boolean)field("deafened")
            && !(boolean)field("lookLocked") && !StrongSlapClientHandler.isLocalPlayerFrozen() && client.player.getXRot() == 90
            && (long)field("lockEndTime") <= originalClientDeadline + 1000;
        if (action.equals("strong_rejoin_reapplied")) return StrongSlapClientHandler.isNeckBroken() && (boolean)field("deafened") && client.player.getXRot() == 90;
        if (action.equals("strong_rejoin_expired")) return System.currentTimeMillis() >= originalClientDeadline - 100
            && clear() && restored(client);
        if (action.equals("strong_rejoin_cured")) return clear() && restored(client);
        throw new IllegalArgumentException(action);
    }
    static void begin(MinecraftServer server, UUID a, UUID b) {
        victimId = b; departedPlayer = server.getPlayerList().getPlayer(b);
        originalServerDeadline = neck().get(b); waitServerRejoin = true; sawOffline = false;
        if (originalServerDeadline - System.currentTimeMillis() < 170000) throw new AssertionError("Rejoin did not begin from the earned three-minute status");
        NetworkVerification.waitForRejoin(121);
        NetworkVerification.command(server, b, "strong_rejoin_disconnect");
    }
    static void serverTick(MinecraftServer server) {
        if (!enabled() || !waitServerRejoin) return;
        var player = server.getPlayerList().getPlayer(victimId);
        if (player == null) { sawOffline = true; return; }
        if (player != departedPlayer) {
            if (!sawOffline || neck().get(victimId) == null || neck().get(victimId) != originalServerDeadline)
                throw new AssertionError("Actual disconnect/rejoin erased or restarted the server neck timer");
            waitServerRejoin = false;
            System.out.println("[Strong Rejoin Audit] New native ServerPlayer retained original neck expiry; remainingMs=" + (originalServerDeadline - System.currentTimeMillis()));
            NetworkVerification.expect(server, 121, "strong_rejoin_online");
        }
    }
    static void serverStep(MinecraftServer server, int phase, UUID a, UUID b) {
        var victim = server.getPlayerList().getPlayer(b);
        switch (phase) {
            case 121 -> {
                if (victim == departedPlayer || !sawOffline || neck().get(b) != originalServerDeadline) throw new AssertionError("Expected genuine guest replacement and remaining timer");
                NetworkVerification.command(server, b, "strong_rejoin_stale");
                NetworkVerification.expect(server, 122, "strong_rejoin_expired");
            }
            case 122 -> {
                if (System.currentTimeMillis() < originalServerDeadline || neck().containsKey(b)) throw new AssertionError("Original three-minute status did not expire naturally");
                System.out.println("[Strong Rejoin Audit] Original 180000ms status expired without reseeding clocks");
                // This second status is a separate item-cure fixture, not another earned six-stage slap.
                neck().put(b, System.currentTimeMillis() + 180000);
                try {
                    var owner = StrongSlapHandler.class.getDeclaredField("neckServers"); owner.setAccessible(true);
                    @SuppressWarnings("unchecked") var servers = (Map<UUID, MinecraftServer>)owner.get(null);
                    servers.put(b, server);
                } catch (NoSuchFieldException ignored) {
                    // Retained pre-ownership artifacts remain valid negative/control producers.
                } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
                ServerPlayNetworking.send(victim, new StrongSlapHandler.NeckBrokenPayload(b, 180000));
                NetworkVerification.expect(server, 123, "strong_rejoin_reapplied");
            }
            case 123 -> {
                victim.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
                victim.inventoryMenu.broadcastChanges();
                NetworkVerification.command(server, b, "strong_rejoin_enchanted");
                NetworkVerification.expect(server, 124, "strong_rejoin_cured");
            }
            case 124 -> {
                if (neck().containsKey(b)) throw new AssertionError("Native enchanted apple did not clear server status");
                StrongSlapWorkflowNetworkAudit.restoreConfiguration();
                System.out.println("[Network Audit] Actual strong-slap guest reconnect, unchanged server deadline, full three-minute expiry and native enchanted cure passed");
                NetworkVerification.finish(server);
            }
            default -> throw new IllegalArgumentException("Strong rejoin phase " + phase);
        }
    }
    static String detail(Minecraft client) { return "neck=" + StrongSlapClientHandler.isNeckBroken()
        + ", strongFrozen=" + StrongSlapClientHandler.isLocalPlayerFrozen() + ", strongLook=" + field("lookLocked")
        + ", deafened=" + field("deafened") + ", remainingMs=" + ((long)field("lockEndTime") - System.currentTimeMillis())
        + ", restored=" + restored(client) + ", reconnected=" + (reconnectStarted && client.getConnection() != departedConnection); }
    private static boolean restored(Minecraft client) { return !volumes.isEmpty() && volumes.entrySet().stream()
        .allMatch(e -> e.getValue().equals(client.options.getSoundSourceOptionInstance(e.getKey()).get())); }
    private static boolean clear() { return !StrongSlapClientHandler.isNeckBroken() && !StrongSlapClientHandler.isLocalPlayerFrozen()
        && !(boolean)field("lookLocked") && !(boolean)field("deafened"); }
    private static Map<UUID, Long> neck() {
        try { var f = StrongSlapHandler.class.getDeclaredField("neckBroken"); f.setAccessible(true); return (Map<UUID, Long>)f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object field(String name) {
        try { var f = StrongSlapClientHandler.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private StrongSlapRejoinNetworkAudit() {}
}
