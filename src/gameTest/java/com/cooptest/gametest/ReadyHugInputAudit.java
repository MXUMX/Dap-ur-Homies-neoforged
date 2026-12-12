package com.cooptest.gametest;

import com.google.gson.Gson;
import com.cooptest.GrabInputHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.highfive.ReadyHugHandler;
import com.cooptest.highfive.client.ReadyHugClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Actual R registration and crouch polling; sustained hug and cancellation use default clocks. */
public final class ReadyHugInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final long R_HOLD_MS = Long.getLong("coopmoves.readyHugRHoldMs", 120L);
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, trackingLosses;
    private static boolean listening, sentReady, pulsed, shiftDown, started;
    private static long releaseAt, sustainSince;

    private static void trace(String event) {
        System.out.println("[Ready Hug Input] Input: " + new Gson().toJson(Map.of("event", event, "phase", pending,
            "now", System.currentTimeMillis(), "releaseAt", releaseAt, "shiftDown", shiftDown, "grabDown", grabKey().isDown())));
    }

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.readyHugInputAudit"); }
    public static void recordTrackingLoss() { if (enabled() && started) trackingLosses++; }
    public static Boolean rawKeyOverride(int code) {
        var client = Minecraft.getInstance();
        if (!enabled() || client.options == null) return null;
        return code == KeyBindingHelper.getBoundKeyOf(client.options.keyShift).getValue() ? shiftDown : null;
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 6) {
                grabKey().setDown(false); shiftDown = false; started = false;
                System.out.println("[Ready Hug Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; pulsed = false;
                if (pending == 1) started = true;
                if (pending == 3) sustainSince = System.currentTimeMillis();
                trace("request");
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Ready hug client " + context.player().getName().getString() + ": " + packet.detail
                + "; serverHugging=" + ReadyHugHandler.isHugging(context.player().getUUID()));
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Ready Hug Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(ReadyHugInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(ReadyHugInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Ready hug client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Ready Hug Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) {
            trace("release");
            grabKey().setDown(false); shiftDown = false; releaseAt = 0;
        }
        if (pending == 0) return;
        pendingTicks++;
        if (!pulsed && (pending == 1 || pending == 5)) {
            grabKey().setDown(true); pulsed = true; releaseAt = System.currentTimeMillis() + (pending == 1 ? R_HOLD_MS : 120);
            trace("hold-r");
        }
        if (pending == 2) {
            if (!pulsed) { shiftDown = true; pulsed = true; trace("hold-shift"); }
            if (ReadyHugClientHandler.isLocalPlayerInHug()) shiftDown = false;
        }
        if (pending == 4 && !pulsed) { shiftDown = true; pulsed = true; releaseAt = System.currentTimeMillis() + 120; }
        var id = client.player.getUUID();
        var actors = client.level.players().stream().filter(player -> Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())).toList();
        var clips = actors.stream().map(player -> StrongSlapInputNetworkAudit.animation(client, player.getUUID())).toList();
        var state = CoopAnimationHandler.getAnimState(id);
        var pose = PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE);
        boolean hugging = ReadyHugClientHandler.isLocalPlayerInHug(), firstPerson = FirstPersonAnimationTest.isActive();
        boolean loop = hugging && (state == CoopAnimationHandler.AnimState.HUGGING || state == CoopAnimationHandler.AnimState.HUGGING2)
            && new HashSet<>(clips).equals(Set.of("hugging", "hugging2")) && firstPerson
            && actors.stream().anyMatch(player -> player != client.player && player.getUUID().equals(ReadyHugClientHandler.getPartnerId()));
        long sustained = sustainSince == 0 ? 0 : System.currentTimeMillis() - sustainSince;
        boolean matched = switch (pending) {
            case -4 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> client.player.onGround() && actors.size() == 2 && clips.stream().allMatch(String::isEmpty)
                && actors.stream().allMatch(player -> player.distanceTo(client.player) < 3 && Math.abs(player.getY() - 81) < .1)
                && client.level.getBlockState(BlockPos.containing(client.player.getX(), client.player.getBoundingBox().minY - .05, client.player.getZ())).is(Blocks.GRASS_BLOCK);
            case 1 -> pulsed && releaseAt == 0 && !grabKey().isDown() && actors.size() == 2
                && actors.stream().allMatch(player -> PoseNetworking.poseStates.get(player.getUUID()) == PoseState.GRAB_READY);
            case 2 -> pulsed && !shiftDown && loop;
            case 3 -> sustained >= 6500 && loop && client.player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
            case 4 -> pulsed && !hugging && ReadyHugClientHandler.getPartnerId() == null && firstPerson
                && state == CoopAnimationHandler.AnimState.GRAB_READY_IDLE && pose == PoseState.GRAB_READY
                && clips.size() == 2 && clips.stream().allMatch("grab_ready_idle"::equals);
            case 5 -> pulsed && releaseAt == 0 && actors.size() == 2
                && actors.stream().allMatch(player -> PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) == PoseState.NONE)
                && state == CoopAnimationHandler.AnimState.NONE && !hugging && !firstPerson && clips.stream().allMatch(String::isEmpty);
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        boolean lostSustainedHug = pending == 3 && !loop;
        if (matched && pendingTicks >= 2 || lostSustainedHug || pendingTicks > 240) {
            client.options.keyUp.setDown(true); client.player.input.tick();
            boolean blocked = !client.player.input.keyPresses.forward();
            client.options.keyUp.setDown(false); client.player.input.tick();
            if (matched && pending != -4 && (blocked != (pending == 2 || pending == 3) || trackingLosses != 0))
                throw new AssertionError("Ready hug movement/tracking mismatch at " + pending + "; blocked=" + blocked
                    + ", trackingLosses=" + trackingLosses + ", actors=" + actors.size() + ", onGround=" + client.player.onGround());
            String detail = "state=" + state + ", pose=" + pose + ", pal=" + clips + ", hugging=" + hugging
                + ", firstPerson=" + firstPerson + ", movementBlocked=" + blocked + ", trackingLosses=" + trackingLosses
                + ", sustainedMs=" + sustained + ", clientWatchdogTicks=" + field(ReadyHugClientHandler.class, "ticksSinceSignal")
                + ", ground=" + client.player.onGround() + ", groundedTicks=" + groundedTicks;
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Ready hug server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost");
        var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 0) {
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.CREATIVE); player.removeAllEffects();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(0, 0, 0);
                player.connection.teleport(player == a ? .5 : 1.9, 81, .5, player == a ? -90 : 90, 0);
            }
            expect(server, -4);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -4 -> {
                    for (var player : List.of(a, b)) player.connection.teleport(player == a ? .5 : 1.9, 81, .5, player == a ? -90 : 90, 0);
                    expect(server, -1);
                }
                case -1 -> expect(server, 1);
                case 1 -> {
                    for (var player : List.of(a, b)) if (PoseNetworking.poseStates.get(player.getUUID()) != PoseState.GRAB_READY)
                        throw new AssertionError("R did not reach actual server readiness");
                    expect(server, 2);
                }
                case 2, 3 -> {
                    for (var player : List.of(a, b)) if (!ReadyHugHandler.isHugging(player.getUUID())) throw new AssertionError("Native hug is absent on server");
                    expect(server, phase + 1);
                }
                case 4 -> {
                    for (var player : List.of(a, b)) if (ReadyHugHandler.isInSession(player.getUUID())) throw new AssertionError("Cancelled hug session survived");
                    expect(server, 5);
                }
                case 5 -> {
                    for (var player : List.of(a, b)) if (PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) != PoseState.NONE)
                        throw new AssertionError("Readiness survived final R cancellation");
                    System.out.println("[Ready Hug Input] PASS: actual R readiness, bound-Shift hold, sustained native hug, cancellation and both-client recovery");
                    expect(server, 6);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static KeyMapping grabKey() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "readyhug_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "readyhug_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private ReadyHugInputAudit() {}
}
