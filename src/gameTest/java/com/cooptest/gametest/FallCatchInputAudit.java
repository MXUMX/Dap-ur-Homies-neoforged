package com.cooptest.gametest;

import com.cooptest.FallCatchHandler;
import com.cooptest.GrabInputHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.CatchClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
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

/** Bound R readiness and vanilla forward input; fall damage and catch are entirely native. */
public final class FallCatchInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MISS = Boolean.getBoolean("coopmoves.fallCatchMiss");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static final java.util.ArrayDeque<String> records = new java.util.ArrayDeque<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, catchTicks;
    private static boolean listening, sentReady, pressed, released, walking, fell, sawServerFall;
    private static float minHealth = 20;
    private static double serverFallDistance;
    private static String last = "";

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.fallCatchInputAudit"); }
    public static synchronized void observe(String event) {
        if (!enabled()) return;
        if (records.size() == 48) records.removeFirst();
        records.addLast(System.currentTimeMillis() + " " + event);
    }
    private static synchronized String snapshot() { return String.join("\n", records); }
    public static void animationEvent(net.minecraft.world.entity.player.Player player, String event) {
        if (!enabled()) return;
        var client = Minecraft.getInstance();
        System.out.println("[Fall Catch Animation] " + event + " player=" + player.getName().getString()
            + " state=" + CoopAnimationHandler.getAnimState(player.getUUID()) + " pal=" + StrongSlapInputNetworkAudit.animation(client, player.getUUID())
            + " firstPerson=" + FirstPersonAnimationTest.isActive());
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 4) {
                grab().setDown(false); context.client().options.keyUp.setDown(false);
                System.out.println("[Fall Catch Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else { pending = packet.phase; pendingTicks = 0; }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Fall-catch client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Fall Catch Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(FallCatchInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(FallCatchInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 1800) throw new AssertionError("Fall-catch client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Fall Catch Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var catcher = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var falling = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (catcher == null || falling == null) return;
        if (HOST && pending == 1 && !MISS) {
            if (!pressed) { client.getFramerateLimitTracker().onInputReceived(); grab().setDown(true); pressed = true; }
            if (!released && pendingTicks >= 4) { grab().setDown(false); released = true; }
        }
        if (!HOST && pending == 2) {
            if (!walking && !fell) { client.getFramerateLimitTracker().onInputReceived(); client.options.keyUp.setDown(true); walking = true; }
            if (walking && client.player.getY() < 92) { client.options.keyUp.setDown(false); walking = false; fell = true; }
        }
        var pose = PoseNetworking.poseStates.getOrDefault(catcher.getUUID(), PoseState.NONE);
        var state = CoopAnimationHandler.getAnimState(catcher.getUUID());
        String clip = StrongSlapInputNetworkAudit.animation(client, catcher.getUUID());
        boolean fp = FirstPersonAnimationTest.isActive();
        float progress = CatchClientHandler.getCatcherAnimProgress(catcher.getUUID());
        if (pending == 2 && state == CoopAnimationHandler.AnimState.CATCHING && clip.equals("catch")) catchTicks++;
        String detail = "miss=" + MISS + ", pose=" + pose + ", state=" + state + ", pal=" + clip + ", firstPerson=" + fp
            + ", catchProgress=" + progress + ", health=" + falling.getHealth() + ", catcher=" + catcher.position()
            + ", falling=" + falling.position() + ", onGround=" + falling.onGround() + ", walkedOff=" + fell + ", catchTicks=" + catchTicks;
        if (!detail.equals(last)) { last = detail; observe(detail); }
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 92, 0)).is(Blocks.OAK_PLANKS)
                && client.level.getBlockState(new BlockPos(3, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> catcher.onGround() && falling.onGround() && Math.abs(catcher.getY() - 81) < .1 && Math.abs(falling.getY() - 93) < .1
                && Math.abs(catcher.getX() - 3) < .1 && Math.abs(falling.getX() - .5) < .1;
            case 1 -> MISS ? pose == PoseState.NONE && state == CoopAnimationHandler.AnimState.NONE
                : pose == PoseState.GRAB_READY && state == CoopAnimationHandler.AnimState.GRAB_READY_IDLE && clip.equals("grab_ready_idle") && (!HOST || pressed && released && fp);
            case 2 -> MISS ? falling.onGround() && falling.getY() < 82 && falling.getHealth() < 20 && progress < 0
                : progress >= 0 && state == CoopAnimationHandler.AnimState.CATCHING && clip.equals("catch") && catchTicks >= 4 && (!HOST || fp);
            case 3 -> falling.onGround() && falling.getY() < 82 && pose == PoseState.NONE && state == CoopAnimationHandler.AnimState.NONE && clip.isEmpty()
                && !fp && progress < 0 && pendingTicks > 30 && (MISS || falling.getHealth() == 20);
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched || pendingTicks > 220) {
            ClientPlayNetworking.send(new Reply(pending, matched, detail + (matched ? "" : "\n[Fall Catch Records]\n" + snapshot()))); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 1800) throw new AssertionError("Fall-catch server timed out at " + phase);
        var catcher = server.getPlayerList().getPlayerByName("AuditHost"); var falling = server.getPlayerList().getPlayerByName("AuditGuest");
        if (catcher == null || falling == null || !ready.containsAll(List.of(catcher.getUUID(), falling.getUUID()))) return;
        if (phase >= 2) {
            minHealth = Math.min(minHealth, falling.getHealth());
            serverFallDistance = Math.max(serverFallDistance, falling.fallDistance);
            sawServerFall |= !falling.onGround() && falling.getY() < 92 && falling.getY() > 82;
        }
        if (phase == 0) {
            for (int x = -4; x <= 10; x++) for (int z = -3; z <= 3; z++) {
                catcher.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int y = 81; y <= 94; y++) catcher.level().setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
            catcher.level().setBlock(new BlockPos(0, 92, 0), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            for (var player : List.of(catcher, falling)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(player == catcher ? GameType.CREATIVE : GameType.SURVIVAL);
                player.removeAllEffects(); player.setHealth(20); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); player.connection.teleport(player == catcher ? 3 : .5, player == catcher ? 81 : 93, .5, -90, 0);
            }
            expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> { catcher.connection.teleport(3, 81, .5, -90, 0); falling.connection.teleport(.5, 93, .5, -90, 0); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> {
                    if (!MISS && !((Map<?, ?>)field(FallCatchHandler.class, "catchReadyTime")).containsKey(catcher.getUUID())) return;
                    expect(server, 2);
                }
                case 2 -> {
                    if (!sawServerFall || serverFallDistance < 3) throw new AssertionError("No native damaging fall occurred: " + serverFallDistance);
                    expect(server, 3);
                }
                case 3 -> {
                    if (MISS ? minHealth >= 20 : minHealth != 20) throw new AssertionError("Wrong native fall-damage outcome: " + minHealth);
                    if (!MISS && (FallCatchHandler.isOnCatchCooldown(catcher.getUUID())
                        || ((Map<?, ?>)field(FallCatchHandler.class, "catchReadyTime")).containsKey(catcher.getUUID()))) throw new AssertionError("Successful catch retained readiness or a miss cooldown");
                    System.out.println("[Fall Catch Input] PASS: " + (MISS ? "unready natural-damage control" : "actual R readiness, natural fall, damage prevention, both-client catch PAL and recovery")
                        + "; minHealth=" + minHealth + ", fallDistance=" + serverFallDistance);
                    expect(server, 4);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static KeyMapping grab() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "fallcatch_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "fallcatch_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); },
            b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private FallCatchInputAudit() {}
}
