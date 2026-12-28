package com.cooptest.gametest;

import com.cooptest.GrabInputHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.highfive.ReadyFiveHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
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

/** Actual R/H and optional vanilla jump input, with unmodified ready-five clocks. */
public final class ReadyFiveInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean AIR = Boolean.getBoolean("coopmoves.readyFiveAir");
    private static final boolean CANCEL = Boolean.getBoolean("coopmoves.readyFiveCancel");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, trackingLosses, impacts, heldKey;
    private static boolean listening, sentReady, pulsed, started, sawActive, sawBothAir;
    private static long releaseAt;
    private static double peakY;
    private static final Map<UUID, Long> armArrivals = new java.util.HashMap<>();
    private static int attempts, missedWindows, serverImpacts, cancelBaseline = -1, expectedCancelImpacts = -1;
    private static boolean pairedThisAttempt;
    private static long pairedAt, cancelElapsed;
    private static final java.util.ArrayDeque<String> observations = new java.util.ArrayDeque<>();
    private static String lastObservation = "";

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.readyFiveInputAudit"); }
    public static void recordTrackingLoss() { if (enabled() && started) trackingLosses++; }
    public static synchronized void observe(String kind, String detail) {
        if (!enabled()) return;
        if (observations.size() == 64) observations.removeFirst();
        observations.addLast(System.currentTimeMillis() + " " + kind + " " + detail);
    }
    private static synchronized String snapshot() { return String.join("\n", observations); }
    public static void observeArm(net.minecraft.server.level.ServerPlayer player) {
        if (!enabled()) return;
        if (HOST && (phase == 2 || !CANCEL && phase == 4)) armArrivals.put(player.getUUID(), System.currentTimeMillis());
        observe("server-arm", player.getName().getString() + " phase=" + phase
            + " pose=" + PoseNetworking.poseStates.get(player.getUUID()) + " active=" + ReadyFiveHandler.isActive(player.getUUID())
            + " cooldown=" + ((Map<?, ?>)field(ReadyFiveHandler.class, "cooldowns")).get(player.getUUID())
            + " armed=" + ((Map<?, ?>)field(ReadyFiveHandler.class, "handRaised")).keySet());
    }
    public static void recordPair(String first, String second) {
        if (!enabled()) return;
        if (HOST) { pairedThisAttempt = true; pairedAt = System.currentTimeMillis(); }
        observe("server-pair", first + "/" + second);
    }
    public static void recordServerImpact() {
        if (!enabled() || !HOST) return;
        serverImpacts++;
        observe("server-impact", "count=" + serverImpacts);
    }
    public static void recordShake(float amount, long duration) {
        if (!enabled() || !started || duration != ReadyFiveHandler.SHAKE_MS) return;
        if (Math.abs(amount - (AIR ? ReadyFiveHandler.SHAKE_AIR : ReadyFiveHandler.SHAKE_GROUND)) > .0001)
            throw new AssertionError("Ready-five impact used the wrong grounded/air branch: " + amount);
        impacts++;
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == (CANCEL ? 5 : 7)) {
                grabKey().setDown(false); HighFiveClientHandler.getHighFiveKey().setDown(false);
                context.client().options.keyJump.setDown(false); started = false;
                System.out.println("[Ready Five Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; pulsed = false;
                if (pending == 1) started = true;
                if (CANCEL && pending == 4) expectedCancelImpacts = packet.expectedImpacts;
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Ready-five client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Ready Five Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(ReadyFiveInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(ReadyFiveInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Ready-five client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Ready Five Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (heldKey != 0 && System.currentTimeMillis() >= releaseAt && sampled(heldKey)) {
            client.getFramerateLimitTracker().onInputReceived();
            key(heldKey).setDown(false); heldKey = 0; releaseAt = 0; client.options.keyJump.setDown(false);
        }
        if (pending == 0) return;
        pendingTicks++;
        if (started) peakY = Math.max(peakY, client.player.getY());
        boolean contact = pending == 2 || !CANCEL && pending == 4;
        if (contact && AIR && !pulsed) client.options.keyJump.setDown(true);
        int input = pending == 1 || (CANCEL ? pending == 3 : pending == 6) ? 1 : contact ? 2 : 0;
        if (input != 0 && !pulsed && heldKey == 0 && !sampled(input)
                && (!contact || !AIR || !client.player.onGround() && client.player.getY() > 81.1)) {
            var limiter = client.getFramerateLimitTracker();
            observe("input-activity", "before=" + limiter.getThrottleReason() + " fps=" + limiter.getFramerateLimit());
            limiter.onInputReceived();
            key(input).setDown(true); heldKey = input; releaseAt = System.currentTimeMillis() + 120; pulsed = true;
            observe("input", "phase=" + pending + " key=" + input + " throttle=" + limiter.getThrottleReason());
        }
        var actors = client.level.players().stream().filter(player -> Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())).toList();
        var clips = actors.stream().map(player -> StrongSlapInputNetworkAudit.animation(client, player.getUUID())).toList();
        var state = CoopAnimationHandler.getAnimState(client.player.getUUID());
        var pose = PoseNetworking.poseStates.getOrDefault(client.player.getUUID(), PoseState.NONE);
        boolean firstPerson = FirstPersonAnimationTest.isActive();
        boolean raised = HighFiveClientHandler.hasHandRaised(client.player.getUUID());
        boolean highFiveOccupied = HighFiveClientHandler.isLocalPlayerInHighFive();
        String observation = "phase=" + pending + " state=" + state + " clips=" + clips + " pose=" + pose + " held=" + heldKey
            + " sampledH=" + sampled(2) + " impacts=" + impacts;
        if (!observation.equals(lastObservation)) { lastObservation = observation; observe("client-state", observation); }
        boolean readyPose = actors.size() == 2 && actors.stream().allMatch(player -> PoseNetworking.poseStates.get(player.getUUID()) == PoseState.GRAB_READY)
            && state == CoopAnimationHandler.AnimState.GRAB_READY_IDLE && clips.stream().allMatch("grab_ready_idle"::equals) && firstPerson && !raised && !highFiveOccupied;
        boolean idle = actors.size() == 2 && actors.stream().allMatch(player -> PoseNetworking.poseStates.getOrDefault(player.getUUID(), PoseState.NONE) == PoseState.NONE)
            && state == CoopAnimationHandler.AnimState.NONE && !firstPerson && clips.stream().allMatch(String::isEmpty) && !raised && !highFiveOccupied;
        boolean matched = switch (pending) {
            case -4 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> client.player.onGround() && actors.size() == 2 && clips.stream().allMatch(String::isEmpty)
                && actors.stream().allMatch(player -> player.distanceTo(client.player) < 3 && Math.abs(player.getY() - 81) < .1)
                && client.level.getBlockState(BlockPos.containing(client.player.getX(), client.player.getBoundingBox().minY - .05, client.player.getZ())).is(Blocks.GRASS_BLOCK);
            case 1 -> pulsed && heldKey == 0 && readyPose;
            case 2 -> pulsed && !raised && state == CoopAnimationHandler.AnimState.JUMP_HIGH && firstPerson
                && clips.size() == 2 && clips.stream().allMatch("jumphigh"::equals);
            case 3 -> CANCEL ? pulsed && heldKey == 0 && idle && impacts <= 1
                : readyPose && heldKey == 0 && client.player.onGround() && impacts == 1;
            case 4 -> CANCEL ? idle && impacts == expectedCancelImpacts && pendingTicks >= 24
                : pulsed && !raised && state == CoopAnimationHandler.AnimState.JUMP_HIGH && firstPerson && clips.size() == 2 && clips.stream().allMatch("jumphigh"::equals);
            case 5 -> readyPose && heldKey == 0 && client.player.onGround() && impacts == 2;
            case 6 -> pulsed && heldKey == 0 && idle && impacts == 2;
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        boolean resurrected = CANCEL && pending == 4 && (pose != PoseState.NONE || impacts > expectedCancelImpacts);
        boolean missingHandAck = (pending == 2 || !CANCEL && pending == 4) && state == CoopAnimationHandler.AnimState.JUMP_HIGH && raised;
        boolean staleHand = CANCEL && pending == 3 && pendingTicks > 10 && heldKey == 0
            && pose == PoseState.NONE && state == CoopAnimationHandler.AnimState.NONE && raised;
        if (matched && pendingTicks >= 2 || resurrected || staleHand || missingHandAck || pendingTicks > 240) {
            boolean forward = client.options.keyUp.isDown(); client.options.keyUp.setDown(true); client.player.input.tick();
            boolean blocked = !client.player.input.keyPresses.forward();
            client.options.keyUp.setDown(forward); client.player.input.tick();
            if (matched && pending != -4 && (blocked || trackingLosses != 0)) throw new AssertionError("Ready-five movement/tracking gate failed at " + pending);
            String detail = "state=" + state + ", pose=" + pose + ", pal=" + clips + ", firstPerson=" + firstPerson
                + ", movementBlocked=" + blocked + ", trackingLosses=" + trackingLosses + ", impacts=" + impacts
                + ", raised=" + raised + ", highFiveOccupied=" + highFiveOccupied
                + ", expectedCancelImpacts=" + expectedCancelImpacts
                + ", air=" + AIR + ", cancel=" + CANCEL + ", pulsed=" + pulsed + ", peakY=" + peakY + ", position=" + client.player.position();
            if (!matched) detail += "\n[Ready Five Records]\n" + snapshot();
            if (matched && (CANCEL && pending == 4 || !CANCEL && pending == 6)) System.out.println("[Ready Five Settled Records]\n" + snapshot());
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Ready-five server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 2 || !CANCEL && phase == 4) {
            sawActive |= ReadyFiveHandler.isActive(a.getUUID()) && ReadyFiveHandler.isActive(b.getUUID());
            sawBothAir |= !a.onGround() && !b.onGround();
            if (!pairedThisAttempt && !sawActive && armArrivals.keySet().containsAll(List.of(a.getUUID(), b.getUUID()))) {
                long first = armArrivals.get(a.getUUID()), second = armArrivals.get(b.getUUID());
                long gap = Math.abs(first - second);
                if (gap > ReadyFiveHandler.PAIR_WINDOW_MS && System.currentTimeMillis() - Math.max(first, second) > ReadyFiveHandler.PAIR_WINDOW_MS
                        && a.onGround() && b.onGround() && empty("handRaised")) {
                    if (serverImpacts != (phase == 2 ? 0 : 1)) throw new AssertionError("A rejected H window generated an impact");
                    if (attempts >= 3) throw new AssertionError("Native input dispatch exceeded the pairing window in three attempts; last gap=" + gap);
                    missedWindows++; attempts++;
                    System.out.println("[Ready Five Input] Correctly rejected input window; phase=" + phase + ", gapMs=" + gap + ", nextAttempt=" + attempts);
                    expect(server, phase); return;
                }
            }
        }
        if (CANCEL && phase == 3 && cancelBaseline < 0
                && (PoseNetworking.poseStates.get(a.getUUID()) == PoseState.NONE || PoseNetworking.poseStates.get(b.getUUID()) == PoseState.NONE)) {
            cancelBaseline = serverImpacts; cancelElapsed = System.currentTimeMillis() - pairedAt;
            System.out.println("[Ready Five Input] R cancellation baseline: impacts=" + cancelBaseline + ", elapsedMs=" + cancelElapsed);
        }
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
                case -1, 1, 5 -> expect(server, phase == -1 ? 1 : phase + 1);
                case 3 -> {
                    // Wait on actual server cooldown retirement, not independent client tick delays.
                    var cooldowns = (Map<?, ?>)field(ReadyFiveHandler.class, "cooldowns");
                    if (!CANCEL && (cooldowns.containsKey(a.getUUID()) || cooldowns.containsKey(b.getUUID()))) return;
                    expect(server, 4);
                }
                case 2 -> {
                    if (!sawActive || AIR && !sawBothAir) throw new AssertionError("Bound H did not reach the actual ready-five session/air branch");
                    expect(server, phase + 1);
                }
                case 4 -> {
                    if (CANCEL) {
                        if (!empty("handRaised") || !empty("active") || !empty("cooldowns") || !((List<?>)field(ReadyFiveHandler.class, "pendingRepos")).isEmpty())
                            throw new AssertionError("R-cancelled ready-five retained server work");
                        if (cancelBaseline < 0 || serverImpacts != cancelBaseline) throw new AssertionError("Ready-five generated an impact after R cancellation");
                        System.out.println("[Ready Five Input] PASS: actual R cancellation, no post-cancel impact or readiness resurrection, both-client control recovery; baselineImpacts="
                            + cancelBaseline + ", cancelElapsedMs=" + cancelElapsed + ", windowMisses=" + missedWindows);
                        expect(server, 5);
                    } else {
                        if (!sawActive || AIR && !sawBothAir) throw new AssertionError("Repeat H did not reach the actual ready-five session/air branch");
                        expect(server, 5);
                    }
                }
                case 6 -> {
                    if (!empty("handRaised") || !empty("active") || !empty("cooldowns") || !((List<?>)field(ReadyFiveHandler.class, "pendingRepos")).isEmpty()) return;
                    System.out.println("[Ready Five Input] PASS: native R/H " + (AIR ? "airborne jump" : "grounded")
                        + " contact, impact, repeat entry and ready/final control recovery; windowMisses=" + missedWindows);
                    expect(server, 7);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static boolean empty(String name) { return ((Map<?, ?>)field(ReadyFiveHandler.class, name)).isEmpty(); }
    private static void expect(MinecraftServer server, int next) {
        if (next == 2 || !CANCEL && next == 4) {
            if (next != phase) attempts = 1;
            sawActive = false; sawBothAir = false; pairedThisAttempt = false; armArrivals.clear();
        }
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next, cancelBaseline));
    }
    private static KeyMapping grabKey() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static KeyMapping key(int input) { return input == 1 ? grabKey() : HighFiveClientHandler.getHighFiveKey(); }
    private static boolean sampled(int input) { return (boolean)field(input == 1 ? GrabInputHandler.class : HighFiveClientHandler.class, input == 1 ? "wasGrabKeyPressed" : "wasKeyPressed"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase, int expectedImpacts) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "readyfive_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeVarInt(p.expectedImpacts);
        }, b -> new Request(b.readVarInt(), b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "readyfive_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private ReadyFiveInputAudit() {}
}
