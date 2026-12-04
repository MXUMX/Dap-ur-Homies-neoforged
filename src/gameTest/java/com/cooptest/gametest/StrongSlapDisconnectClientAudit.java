package com.cooptest.gametest;

import com.cooptest.PoseNetworking;
import com.cooptest.StrongSlapHandler;
import com.cooptest.client.StrongSlapClientHandler;
import com.cooptest.platform.ServerPlayNetworking;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.sounds.SoundSource;

/** Native payload delivery followed by actual world teardown, not a posted disconnect callback. */
final class StrongSlapDisconnectClientAudit {
    private static final Map<SoundSource, Double> volumes = new EnumMap<>(SoundSource.class);
    private static UUID fence;
    private static int ticks;
    private static boolean running;
    private static boolean readyForOwnedClose;
    static boolean running() { return running; }
    static boolean readyForOwnedClose() { return readyForOwnedClose; }
    static void begin(Minecraft client) {
        running = true; readyForOwnedClose = false; ticks = 0; fence = UUID.randomUUID();
        for (SoundSource source : SoundSource.values()) {
            double volume = source == SoundSource.MASTER ? .27 : .3 + .02 * source.ordinal();
            client.options.getSoundSourceOptionInstance(source).set(volume);
            volumes.put(source, (Double)client.options.getSoundSourceOptionInstance(source).get());
        }
        var id = client.player.getUUID();
        client.getSingleplayerServer().execute(() -> {
            var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
            ServerPlayNetworking.send(player, new StrongSlapHandler.MoveFreezePayload(id, true));
            ServerPlayNetworking.send(player, new StrongSlapHandler.LookLockPayload(id, true, 123));
            ServerPlayNetworking.send(player, new StrongSlapHandler.NeckBrokenPayload(id, 180000));
            ServerPlayNetworking.send(player, new StrongSlapHandler.TortureTickPayload(id, 0xCC22AA));
            ServerPlayNetworking.send(player, new PoseNetworking.ChargeSyncPayload(fence, -1f));
        });
    }
    static boolean tick(Minecraft client) {
        if (readyForOwnedClose) return false;
        if (++ticks > 160) throw new AssertionError("Strong disconnect payload fence timed out");
        if (PoseNetworking.chargeProgress.getOrDefault(fence, 0f) != -1f) return false;
        PoseNetworking.chargeProgress.remove(fence);
        if (!StrongSlapClientHandler.isNeckBroken() || !StrongSlapClientHandler.isLocalPlayerFrozen()
            || !(boolean)field("lookLocked") || !(boolean)field("deafened") || (long)field("flashEndTime") == 0
            || !volumes.entrySet().stream().allMatch(e -> e.getKey() == SoundSource.MASTER
                ? e.getValue().equals(client.options.getSoundSourceOptionInstance(e.getKey()).get())
                : (Double)client.options.getSoundSourceOptionInstance(e.getKey()).get() == 0))
            throw new AssertionError("Strong disconnect fixture did not receive all native effects: " + detail(client));
        client.options.keyUp.setDown(true); client.player.input.tick();
        boolean frozen = !client.player.input.keyPresses.forward();
        client.options.keyUp.setDown(false); client.player.input.tick();
        if (!frozen) throw new AssertionError("Strong native movement freeze missing before teardown");
        System.out.println("[Strong Disconnect Audit] Native effects and movement fence verified; " + detail(client));
        if (ClientVerification.deferDisconnectToWorldOwner) {
            readyForOwnedClose = true;
            return false;
        }
        client.disconnect(new TitleScreen(), false);
        return verifyDisconnected(client);
    }
    static boolean verifyDisconnected(Minecraft client) {
        if (client.player != null || client.level != null) throw new AssertionError("Native disconnect did not clear the world");
        boolean restored = volumes.entrySet().stream().allMatch(e -> e.getValue().equals(client.options.getSoundSourceOptionInstance(e.getKey()).get()));
        if (StrongSlapClientHandler.isNeckBroken() || StrongSlapClientHandler.isLocalPlayerFrozen()
            || (boolean)field("lookLocked") || (boolean)field("deafened") || (long)field("lockEndTime") != 0
            || (long)field("flashEndTime") != 0 || !((Map<?, ?>)field("savedVolumes")).isEmpty() || !restored)
            throw new AssertionError("Strong disconnect retained local state; restored=" + restored + "; " + detail(client));
        System.out.println("[Strong Disconnect Audit] Actual disconnect restored every sound category and cleared movement/look/neck/flash state; player=null; level=null");
        running = false;
        readyForOwnedClose = false;
        return true;
    }
    private static String detail(Minecraft client) {
        return "neck=" + StrongSlapClientHandler.isNeckBroken() + ", frozen=" + StrongSlapClientHandler.isLocalPlayerFrozen()
            + ", look=" + field("lookLocked") + ", deafened=" + field("deafened") + ", saved=" + ((Map<?, ?>)field("savedVolumes")).size();
    }
    private static Object field(String name) {
        try { var f = StrongSlapClientHandler.class.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private StrongSlapDisconnectClientAudit() {}
}
