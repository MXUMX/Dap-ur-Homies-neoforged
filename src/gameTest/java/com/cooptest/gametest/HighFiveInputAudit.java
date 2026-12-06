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
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, trackingLosses;
    private static boolean listening, sentReady, pulsed, started;
    private static long releaseAt;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.highFiveInputAudit"); }
    public static void recordTrackingLoss() { if (enabled() && started) trackingLosses++; }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 6) {
                HighFiveClientHandler.getHighFiveKey().setDown(false);
                started = false;
                System.out.println("[High Five Input] COMPLETE on " + (HOST ? "host" : "guest"));
                context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; pulsed = false;
                if (pending == 1) started = true;
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("High five client " + context.player().getName().getString() + ": " + packet.detail);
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
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) {
            HighFiveClientHandler.getHighFiveKey().setDown(false); releaseAt = 0;
        }
        if (pending == 0) return;
        pendingTicks++;
        boolean comboWindow = (boolean)field(HighFiveClientHandler.class, "inComboWindow");
        if (!pulsed && (pending == 1 || pending == 3 || pending == 4 && comboWindow)) {
            HighFiveClientHandler.getHighFiveKey().setDown(true);
            releaseAt = System.currentTimeMillis() + 120; pulsed = true;
            System.out.println("[High Five Input] Pulsed bound H at phase " + pending + "; actualComboWindow=" + comboWindow);
        }
        var state = CoopAnimationHandler.getAnimState(client.player.getUUID());
        var actors = client.level.players().stream().filter(player -> Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())).toList();
        var clips = actors.stream().map(player -> StrongSlapInputNetworkAudit.animation(client, player.getUUID())).toList();
        boolean frozen = HighFiveClientHandler.isLocalPlayerFrozen(), firstPerson = FirstPersonAnimationTest.isActive();
        boolean matched = switch (pending) {
            case -4 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> client.player.onGround() && actors.size() == 2 && clips.stream().allMatch(String::isEmpty)
                && actors.stream().allMatch(player -> player.distanceTo(client.player) < 3 && Math.abs(player.getY() - 81) < .1)
                && client.level.getBlockState(BlockPos.containing(client.player.getX(), client.player.getBoundingBox().minY - .05, client.player.getZ())).is(Blocks.GRASS_BLOCK);
            case 1, 3 -> pulsed && state == CoopAnimationHandler.AnimState.HIGHFIVE_HIT && !frozen && firstPerson
                && clips.size() == 2 && clips.stream().allMatch("highfive_hit"::equals) && (int)field(HighFiveClientHandler.class, "currentTier") == 0;
            case 4 -> pulsed && state == CoopAnimationHandler.AnimState.HIGHFIVE_HIT_COMBO && frozen && firstPerson
                && clips.size() == 2 && clips.stream().allMatch("highfive_hitcombo"::equals);
            case 2, 5 -> state == CoopAnimationHandler.AnimState.NONE && !comboWindow && !frozen && !firstPerson
                && !HighFiveClientHandler.isLocalPlayerInHighFive() && releaseAt == 0
                && clips.size() == 2 && clips.stream().allMatch(String::isEmpty) && trackingLosses == 0;
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched && pendingTicks >= 2 || pendingTicks > 240) {
            boolean forward = client.options.keyUp.isDown();
            client.options.keyUp.setDown(true); client.player.input.tick();
            boolean blocked = !client.player.input.keyPresses.forward();
            client.options.keyUp.setDown(forward); client.player.input.tick();
            if (matched && blocked != (pending == 4)) throw new AssertionError("High five native movement lock incorrect at " + pending);
            String detail = "state=" + state + ", pal=" + clips + ", frozen=" + frozen + ", firstPerson=" + firstPerson
                + ", comboWindow=" + comboWindow + ", pulsed=" + pulsed + ", movementBlocked=" + blocked
                + ", trackingLosses=" + trackingLosses + ", groundedTicks=" + groundedTicks + ", position=" + client.player.position();
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }

    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("High five server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost");
        var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 0) {
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.CREATIVE); player.removeAllEffects();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0);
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
                case 1, 3 -> {
                    if (!HighFiveHandler.highFiveAnimStart.keySet().containsAll(List.of(a.getUUID(), b.getUUID())))
                        throw new AssertionError("Natural H contact did not create the server high five");
                    expect(server, phase + 1);
                }
                case 2 -> {
                    assertRetired(a.getUUID(), b.getUUID());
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
