package com.cooptest.gametest;

import com.cooptest.HighFiveHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HighFiveClientHandler;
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

/** Native H-handler coverage; no session, animation or prompt clocks are seeded. */
public final class HighFiveInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final String VARIANT = System.getProperty("coopmoves.highFiveVariant", "normal");
    private static final boolean MOVING = !VARIANT.equals("normal");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, trackingLosses;
    private static boolean listening, sentReady, pulsed, started;
    private static long releaseAt;
    private static double maxKnownSpeed, maxRecordedSpeed;
    private static final java.util.ArrayDeque<String> observations = new java.util.ArrayDeque<>();
    private static String lastObservation = "";
    private static final ThreadLocal<Integer> dedicatedDepth = ThreadLocal.withInitial(() -> 0);
    private static int dedicatedCallbacks;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.highFiveInputAudit"); }
    public static void recordTrackingLoss() { if (enabled() && started) trackingLosses++; }
    public static void beginDedicatedAnimation() {
        if (enabled()) { dedicatedDepth.set(dedicatedDepth.get() + 1); dedicatedCallbacks++; }
    }
    public static void endDedicatedAnimation() {
        if (enabled()) dedicatedDepth.set(dedicatedDepth.get() - 1);
    }
    public static void recordAnimationSend(UUID player, int ordinal) {
        if (!enabled()) return;
        observe("c2s-animation", player + " ordinal=" + ordinal);
        if (dedicatedDepth.get() != 0) throw new AssertionError("Server high-five callback echoed animation ordinal " + ordinal);
    }
    public static synchronized void observe(String kind, String detail) {
        if (!enabled()) return;
        if (observations.size() == 48) observations.removeFirst();
        observations.addLast(System.currentTimeMillis() + " " + kind + " " + detail);
    }
    private static synchronized String snapshot() { return String.join("\n", observations); }

    public static void init() {
        if (!Set.of("normal", "sprint", "mixed", "explosive").contains(VARIANT)) throw new IllegalArgumentException("Unknown high-five variant: " + VARIANT);
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 6) {
                HighFiveClientHandler.getHighFiveKey().setDown(false);
                started = false;
                context.client().options.keyUp.setDown(false); context.client().options.keySprint.setDown(false);
                System.out.println("[High Five Input] COMPLETE on " + (HOST ? "host" : "guest"));
                context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; pulsed = false;
                if (pending == 1) started = true;
                if (pending == 1 && MOVING) {
                    context.client().options.keyUp.setDown(movesHere()); context.client().options.keySprint.setDown(movesHere());
                }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("High five client " + context.player().getName().getString() + ": " + packet.detail
                + "; variant=" + VARIANT + ", maxKnownSpeed=" + maxKnownSpeed + ", maxRecordedSpeed=" + maxRecordedSpeed);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[High Five Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(HighFiveInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(HighFiveInputAudit::server);
    }

    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("High five client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[High Five Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        boolean sampledKey = (boolean)field(HighFiveClientHandler.class, "wasKeyPressed");
        // A short wall-clock pulse must survive until the native handler samples it.
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt && sampledKey) {
            HighFiveClientHandler.getHighFiveKey().setDown(false); releaseAt = 0;
        }
        if (pending == 0) return;
        pendingTicks++;
        boolean comboWindow = (boolean)field(HighFiveClientHandler.class, "inComboWindow");
        if (!pulsed && releaseAt == 0 && !sampledKey && (pending == 1 && (!MOVING || !movesHere() || client.player.isSprinting()) || pending == 3 || pending == 4 && comboWindow)) {
            HighFiveClientHandler.getHighFiveKey().setDown(true);
            if (!MOVING) releaseAt = System.currentTimeMillis() + 120;
            pulsed = true;
            System.out.println("[High Five Input] Pulsed bound H at phase " + pending + "; actualComboWindow=" + comboWindow);
        }
        var state = CoopAnimationHandler.getAnimState(client.player.getUUID());
        var actors = client.level.players().stream().filter(player -> Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())).toList();
        var clips = actors.stream().map(player -> StrongSlapInputNetworkAudit.animation(client, player.getUUID())).toList();
        if (MOVING && pulsed && (state == CoopAnimationHandler.AnimState.HIGHFIVE_HIT || state == CoopAnimationHandler.AnimState.HIGHFIVE_HIT_FAST)) {
            HighFiveClientHandler.getHighFiveKey().setDown(false);
            client.options.keyUp.setDown(false); client.options.keySprint.setDown(false);
        } else if (MOVING && pulsed && actors.stream().anyMatch(player -> player != client.player && player.distanceTo(client.player) <= 2)) {
            client.options.keyUp.setDown(false); client.options.keySprint.setDown(false);
        }
        boolean frozen = HighFiveClientHandler.isLocalPlayerFrozen(), firstPerson = FirstPersonAnimationTest.isActive();
        int tier = (int)field(HighFiveClientHandler.class, "currentTier");
        boolean localFast = MOVING && (!VARIANT.equals("mixed") || HOST);
        var hitState = localFast ? CoopAnimationHandler.AnimState.HIGHFIVE_HIT_FAST : CoopAnimationHandler.AnimState.HIGHFIVE_HIT;
        boolean pairedHit = VARIANT.equals("mixed") ? new HashSet<>(clips).equals(Set.of("highfive_hit", "highfive_hit_fast"))
            : clips.size() == 2 && clips.stream().allMatch((MOVING ? "highfive_hit_fast" : "highfive_hit")::equals);
        String observation = "phase=" + pending + ", state=" + state + ", pal=" + clips + ", firstPerson=" + firstPerson
            + ", frozen=" + frozen + ", pulsed=" + pulsed + ", tier=" + tier + ", comboWindow=" + comboWindow
            + ", keyDown=" + HighFiveClientHandler.getHighFiveKey().isDown() + ", sampledKey=" + field(HighFiveClientHandler.class, "wasKeyPressed");
        if (!lastObservation.equals(observation)) { lastObservation = observation; observe("client-state", observation); }
        boolean matched = switch (pending) {
            case -4 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK)
                && (!MOVING || client.level.getBlockState(new BlockPos(-16, 80, 0)).is(Blocks.GRASS_BLOCK)
                    && client.level.getBlockState(new BlockPos(16, 80, 0)).is(Blocks.GRASS_BLOCK));
            case -1 -> client.player.onGround() && actors.size() == 2 && clips.stream().allMatch(String::isEmpty)
                && actors.stream().allMatch(player -> player.distanceTo(client.player) < (MOVING ? 40 : 3) && Math.abs(player.getY() - 81) < .1)
                && client.level.getBlockState(BlockPos.containing(client.player.getX(), client.player.getBoundingBox().minY - .05, client.player.getZ())).is(Blocks.GRASS_BLOCK);
            case 1, 3 -> pulsed && state == hitState && !frozen && firstPerson && pairedHit && tier == expectedTier();
            case 4 -> pulsed && state == CoopAnimationHandler.AnimState.HIGHFIVE_HIT_COMBO && frozen && firstPerson
                && clips.size() == 2 && clips.stream().allMatch("highfive_hitcombo"::equals);
            case 2, 5 -> state == CoopAnimationHandler.AnimState.NONE && !comboWindow && !frozen && !firstPerson
                && !HighFiveClientHandler.isLocalPlayerInHighFive() && releaseAt == 0
                && clips.size() == 2 && clips.stream().allMatch(String::isEmpty) && trackingLosses == 0 && dedicatedCallbacks > 0;
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        boolean wrongTier = MOVING && pending == 1 && pairedHit && pendingTicks > 4 && tier != expectedTier()
            && ((Map<?, ?>)field(HighFiveClientHandler.class, "highFiveAnimStart")).containsKey(client.player.getUUID());
        if (matched && pendingTicks >= 2 || wrongTier || pendingTicks > 240) {
            boolean forward = client.options.keyUp.isDown();
            client.options.keyUp.setDown(true); client.player.input.tick();
            boolean blocked = !client.player.input.keyPresses.forward();
            client.options.keyUp.setDown(forward); client.player.input.tick();
            if (matched && pending != -4 && blocked != (pending == 4)) throw new AssertionError("High five native movement lock incorrect at " + pending);
            String detail = "state=" + state + ", pal=" + clips + ", frozen=" + frozen + ", firstPerson=" + firstPerson
                + ", comboWindow=" + comboWindow + ", pulsed=" + pulsed + ", movementBlocked=" + blocked
                + ", trackingLosses=" + trackingLosses + ", groundedTicks=" + groundedTicks + ", position=" + client.player.position()
                + ", variant=" + VARIANT + ", tier=" + tier + ", expectedTier=" + expectedTier() + ", dedicatedCallbacks=" + dedicatedCallbacks + ", dedicatedEchoes=0";
            if (!matched) detail += "\n[High Five Records]\n" + snapshot();
            if (matched && pending == 2) System.out.println("[High Five Settled Records]\n" + snapshot());
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }

    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("High five server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost");
        var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (MOVING && phase == 1) for (var player : List.of(a, b)) {
            maxKnownSpeed = Math.max(maxKnownSpeed, player.getKnownMovement().horizontalDistance() * 20);
            var history = HighFiveHandler.speedHistory.get(player.getUUID());
            if (history != null) for (double speed : history) maxRecordedSpeed = Math.max(maxRecordedSpeed, speed);
        }
        if (phase == 0) {
            for (int x = MOVING ? -24 : -4; x <= (MOVING ? 24 : 4); x++) for (int z = -6; z <= 6; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.CREATIVE); player.removeAllEffects();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0);
                if (VARIANT.equals("explosive") && player == a) player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 1200, 8));
                player.connection.teleport(startX(player == a), 81, .5, player == a ? -90 : 90, 0);
            }
            expect(server, -4);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -4 -> {
                    for (var player : List.of(a, b)) player.connection.teleport(startX(player == a), 81, .5, player == a ? -90 : 90, 0);
                    expect(server, -1);
                }
                case -1 -> expect(server, 1);
                case 1, 3 -> {
                    if (!HighFiveHandler.highFiveAnimStart.keySet().containsAll(List.of(a.getUUID(), b.getUUID())))
                        throw new AssertionError("Natural H contact did not create the server high five");
                    expect(server, phase + 1);
                }
                case 2 -> {
                    assertRetired(a.getUUID(), b.getUUID());
                    if (MOVING) {
                        if (VARIANT.equals("explosive") && maxKnownSpeed < 12) throw new AssertionError("Explosive control never traversed the actual speed threshold");
                        System.out.println("[High Five Input] PASS: actual moving " + VARIANT + " contact and both-client PAL/first-person/movement recovery; tier=" + expectedTier()
                            + ", maxKnownSpeed=" + maxKnownSpeed + ", maxRecordedSpeed=" + maxRecordedSpeed);
                        expect(server, 6); break;
                    }
                    // A second round starts through H only, with no cleanup or cooldown reset.
                    expect(server, 3);
                }
                case 4 -> {
                    if (!HighFiveHandler.isInComboFreeze(a.getUUID()) || !HighFiveHandler.isInComboFreeze(b.getUUID()))
                        throw new AssertionError("Both bound H follow-ups did not reach the real server combo");
                    expect(server, 5);
                }
                case 5 -> {
                    assertRetired(a.getUUID(), b.getUUID());
                    System.out.println("[High Five Input] PASS: ordinary contact/recovery, repeat H entry, actual timed combo and both-client PAL/first-person/movement recovery");
                    expect(server, 6);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }

    private static void assertRetired(UUID a, UUID b) {
        for (String name : List.of("highFiveAnimStart", "handRaisedTime", "comboWindowStart", "comboPartner", "comboRequested",
                "comboFreezeEnd", "frozenPositions", "pendingComboImpacts", "pendingEffects")) {
            var values = (Map<?, ?>)field(HighFiveHandler.class, name);
            if (values.containsKey(a) || values.containsKey(b)) throw new AssertionError("High five server state survived: " + name);
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static boolean movesHere() { return !VARIANT.equals("mixed") || HOST; }
    private static double startX(boolean host) { return MOVING ? host ? -16 : VARIANT.equals("mixed") ? 1.9 : 16 : host ? .5 : 1.9; }
    private static int expectedTier() { return switch (VARIANT) { case "sprint" -> 2; case "mixed" -> 1; case "explosive" -> 3; default -> 0; }; }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "highfive_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "highfive_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private HighFiveInputAudit() {}
}
