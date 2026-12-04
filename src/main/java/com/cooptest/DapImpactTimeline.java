package com.cooptest;

import com.cooptest.client.CoopAnimationHandler.AnimState;
import com.cooptest.platform.ServerTickEvents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Pair-owned dap cues, drained on the server thread with real-time animation delays. */
final class DapImpactTimeline {
    private static final Map<UUID, Sequence> active = new HashMap<>();

    static void register() { ServerTickEvents.END_SERVER_TICK.register(DapImpactTimeline::tick); }
    static Sequence start(ServerPlayer first, ServerPlayer second, DapSession positioning) {
        return start(first, second, positioning, Kind.ORDINARY);
    }
    static Sequence startClean(ServerPlayer first, ServerPlayer second, DapSession positioning) {
        return start(first, second, positioning, Kind.CLEAN);
    }
    static Sequence startFacing(ServerPlayer first, ServerPlayer second) {
        return start(first, second, null, Kind.FACING);
    }
    static Sequence startNormalFacing(ServerPlayer first, ServerPlayer second) {
        return start(first, second, null, Kind.NORMAL_FACING);
    }
    static Sequence startPerfect(ServerPlayer first, ServerPlayer second, DapSession positioning) {
        return start(first, second, positioning, Kind.PERFECT);
    }
    private static Sequence start(ServerPlayer first, ServerPlayer second, DapSession positioning, Kind kind) {
        var continuing = Set.of(first.getUUID(), second.getUUID());
        abandon(first.getUUID(), continuing); abandon(second.getUUID(), continuing);
        var sequence = new Sequence(first, second, positioning, kind);
        active.put(first.getUUID(), sequence); active.put(second.getUUID(), sequence);
        return sequence;
    }
    static void cancel(UUID player) { var sequence = active.get(player); if (sequence != null) sequence.cancel(true); }
    static void abandon(UUID player) { abandon(player, Set.of(player)); }
    private static void abandon(UUID player, Set<UUID> continuing) {
        var sequence = active.get(player);
        if (sequence != null) sequence.cancel(true, continuing);
    }
    static void clear() { for (var sequence : new HashSet<>(active.values())) sequence.cancel(true); }
    static boolean queue(ServerPlayer first, ServerPlayer second, long delayMs, Runnable action) {
        var sequence = active.get(first.getUUID());
        if (sequence == null || active.get(second.getUUID()) != sequence) return false;
        if (sequence.isCurrent()) sequence.after(delayMs, action); else sequence.cancel(true);
        return true;
    }
    static Sequence perfectFor(ServerPlayer first, ServerPlayer second) {
        var sequence = active.get(first.getUUID());
        return sequence != null && sequence.kind == Kind.PERFECT && active.get(second.getUUID()) == sequence
            && sequence.includes(first) && sequence.includes(second) ? sequence : null;
    }
    private static void tick(MinecraftServer server) {
        for (var sequence : new HashSet<>(active.values())) {
            if (sequence.server != server) { sequence.cancel(false); continue; }
            if (!sequence.isCurrent()) { sequence.cancel(true); continue; }
            long now = System.nanoTime();
            for (var cue : new ArrayList<>(sequence.pending)) {
                if (cue.atNanos > now) break;
                if (!sequence.isCurrent()) { sequence.cancel(true); break; }
                sequence.pending.remove(cue);
                cue.action.run();
            }
            if (sequence.positioned && sequence.pending.isEmpty() && sequence.kind != Kind.NORMAL_FACING) sequence.detach();
        }
    }
    private static boolean ordinaryAnimation(UUID id) {
        int state = PoseNetworking.serverAnimation(id);
        return state == AnimState.NONE.ordinal() || state == AnimState.DAP_HIT_BAD.ordinal()
            || state == AnimState.DAP_HIT.ordinal() || state == AnimState.HIGHFIVE_HIT.ordinal();
    }

    static final class Sequence {
        private final ServerPlayer first, second;
        private final MinecraftServer server;
        private final ServerLevel world;
        private final DapSession positioning;
        private final Kind kind;
        private Runnable onRetire = () -> {};
        private Object flairToken;
        private final ArrayList<Cue> pending = new ArrayList<>();
        private boolean cancelled, positioned, freezeReleased;

        Sequence(ServerPlayer first, ServerPlayer second, DapSession positioning, Kind kind) {
            this.first = first; this.second = second; this.positioning = positioning; this.kind = kind;
            world = first.level(); server = world.getServer();
        }
        boolean isCurrent() {
            return !cancelled && (positioning == null || !positioning.isCancelled()) && CoopMovesConfig.get().enableDap
                && active.get(first.getUUID()) == this && active.get(second.getUUID()) == this
                && valid(first) && valid(second) && ownedAnimation(first.getUUID()) && ownedAnimation(second.getUUID())
                && (kind == Kind.ORDINARY || !positioned || freezeReleased || ChargedDapHandler.ownsDapFreeze(first, this) && ChargedDapHandler.ownsDapFreeze(second, this))
                && (kind != Kind.FACING && kind != Kind.PERFECT && kind != Kind.NORMAL_FACING
                    || !first.isPassenger() && !first.isVehicle() && !second.isPassenger() && !second.isVehicle())
                && PoseNetworking.poseStates.getOrDefault(first.getUUID(), PoseState.NONE) == PoseState.NONE
                && PoseNetworking.poseStates.getOrDefault(second.getUUID(), PoseState.NONE) == PoseState.NONE;
        }
        private boolean ownedAnimation(UUID player) {
            int state = PoseNetworking.serverAnimation(player);
            if (kind == Kind.FACING) return state == AnimState.NONE.ordinal()
                || state == (player.equals(first.getUUID()) ? AnimState.FACING_DAP_P1 : AnimState.FACING_DAP_P2).ordinal();
            if (kind == Kind.PERFECT) return state == AnimState.NONE.ordinal() || state == AnimState.PERFECT_DAP_HIT.ordinal()
                || !positioned && ordinaryAnimation(player);
            if (kind == Kind.NORMAL_FACING) return state == AnimState.NONE.ordinal() || state == AnimState.DAP_HIT_FACE.ordinal()
                || state == AnimState.DAP_LOOP.ordinal() || state == AnimState.DAP_HOLD_END_NEW.ordinal();
            return ordinaryAnimation(player) || kind == Kind.CLEAN && state == AnimState.MID_DAP_HIT.ordinal();
        }
        private boolean valid(ServerPlayer player) {
            return server.getPlayerList().getPlayer(player.getUUID()) == player && player.level() == world
                && player.isAlive() && !player.isRemoved() && !player.isSpectator();
        }
        void after(long delayMs, Runnable action) {
            pending.add(new Cue(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delayMs), action));
            pending.sort(Comparator.comparingLong(Cue::atNanos));
        }
        void positioned() { positioned = true; }
        void whenRetired(Runnable action) { onRetire = action; }
        void cancel() { cancel(true); }
        void flairOpened() { flairToken = DapFlair.windowToken(first.getUUID()); }
        void releaseFreeze() {
            releaseFreeze(true);
        }
        void releaseMovement() {
            ChargedDapHandler.releaseDapMovement(first, this);
            ChargedDapHandler.releaseDapMovement(second, this);
        }
        private void releaseFreeze(boolean notify) {
            ChargedDapHandler.releaseDapFreeze(first, this, notify);
            ChargedDapHandler.releaseDapFreeze(second, this, notify);
            freezeReleased = true;
        }
        boolean includes(ServerPlayer player) { return player == first || player == second; }
        void resetAnimations() { reset(first); reset(second); }
        private void reset(ServerPlayer player) {
            var owner = active.get(player.getUUID());
            if ((owner == null || owner == this) && valid(player) && !ChargedDapHandler.isCharging(player.getUUID())
                    && ownedAnimation(player.getUUID()) && (kind == Kind.ORDINARY || !ChargedDapHandler.hasOtherDapFreeze(player, this))
                    && PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) == PoseState.NONE) {
                PoseNetworking.broadcastAnimState(player, AnimState.NONE.ordinal());
            }
        }
        private void cancel(boolean notify) {
            cancel(notify, Set.of());
        }
        private void cancel(boolean notify, Set<UUID> continuing) {
            if (cancelled) return;
            detach(); pending.clear();
            if (positioning != null) positioning.cancel();
            if (kind != Kind.ORDINARY) {
                releaseFreeze(notify);
                if (flairToken != null) DapFlair.cleanup(first.getUUID(), flairToken, notify);
            }
            if (notify) {
                if (!continuing.contains(first.getUUID())) reset(first);
                if (!continuing.contains(second.getUUID())) reset(second);
            }
        }
        private void detach() {
            if (cancelled) return;
            cancelled = true;
            active.remove(first.getUUID(), this); active.remove(second.getUUID(), this);
            onRetire.run();
        }
    }
    private enum Kind { ORDINARY, CLEAN, FACING, PERFECT, NORMAL_FACING }
    private record Cue(long atNanos, Runnable action) {}
    private DapImpactTimeline() {}
}
