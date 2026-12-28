package com.cooptest.gametest;

import com.cooptest.MarioJumpHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.net.InetAddress;
import java.util.ArrayList;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Natural ledge approach, vanilla W/Space mappings, and observed production bounce impulses. */
public final class MarioInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MISS = Boolean.getBoolean("coopmoves.marioMiss");
    private static final boolean START_INPUT = !Boolean.getBoolean("coopmoves.marioEndInput");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static final List<Launch> launches = new ArrayList<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, requests, sends, jumpTicks;
    private static boolean listening, sentReady, walking, pressed, released;
    private static double peakY;
    private static Vec3 acceptedBefore, impulseBefore;
    private static String lastRequest = "";

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.marioInputAudit"); }
    public static void recordSend() { if (enabled()) sends++; }
    public static void headCheck(Minecraft client, boolean matched) {
        if (!enabled() || client.player == null) return;
        System.out.println("[Mario Input] Native head check: matched=" + matched + ", position=" + client.player.position()
            + ", targets=" + client.level.players().stream().filter(p -> p != client.player).map(p -> p.getName().getString()
                + "{position=" + p.position() + ", headY=" + (p.getY() + p.getEyeHeight() + .15) + "}").toList());
    }
    public static void request(ServerPlayer player) {
        if (!enabled()) return;
        requests++;
        lastRequest = "position=" + player.position() + ", accepted=" + player.getKnownMovement() + ", impulse=" + player.getDeltaMovement();
        System.out.println("[Mario Input] Request " + requests + ": " + lastRequest);
    }
    public static void before(ServerPlayer player, ServerPlayer target) {
        if (!enabled()) return;
        acceptedBefore = player.getKnownMovement(); impulseBefore = player.getDeltaMovement();
    }
    public static void after(ServerPlayer player, ServerPlayer target) {
        if (!enabled()) return;
        var launch = new Launch(acceptedBefore, impulseBefore, player.getDeltaMovement()); launches.add(launch);
        System.out.println("[Mario Input] Launch " + launches.size() + ": accepted=" + launch.accepted + ", impulse=" + launch.impulse + ", applied=" + launch.applied);
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            context.client().getFramerateLimitTracker().onInputReceived();
            if (packet.phase == 6) {
                context.client().options.keyUp.setDown(false); context.client().options.keyJump.setDown(false);
                System.out.println("[Mario Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; groundedTicks = 0;
                if (pending == 1 || pending == 4) { walking = false; pressed = false; released = false; jumpTicks = 0; peakY = 0; }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Mario client " + context.player().getName().getString() + ": " + packet.detail + "; lastRequest=" + lastRequest);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Mario Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.START_CLIENT_TICK.register(client -> { if (START_INPUT) input(client); });
        ClientTickEvents.END_CLIENT_TICK.register(MarioInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(MarioInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 1800) throw new AssertionError("Mario client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Mario Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var target = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var jumper = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (target == null || jumper == null) return;
        peakY = Math.max(peakY, jumper.getY());
        if (!START_INPUT) input(client);
        var jumperState = CoopAnimationHandler.getAnimState(jumper.getUUID());
        var targetState = CoopAnimationHandler.getAnimState(target.getUUID());
        String jumperClip = StrongSlapInputNetworkAudit.animation(client, jumper.getUUID());
        String targetClip = StrongSlapInputNetworkAudit.animation(client, target.getUUID());
        boolean fp = FirstPersonAnimationTest.isActive();
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 83, 0)).is(Blocks.OAK_PLANKS)
                && client.level.getBlockState(new BlockPos(2, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1, 3 -> target.onGround() && jumper.onGround() && Math.abs(target.getY() - 81) < .1 && Math.abs(jumper.getY() - 84) < .1
                && Math.abs(target.getX() - targetX()) < .1 && Math.abs(jumper.getX() - .5) < .1;
            case 1, 4 -> MISS ? jumper.onGround() && jumper.getY() < 82 && (HOST || pressed && released && sends == 0)
                : jumperState == CoopAnimationHandler.AnimState.MARIO_JUMP && targetState == CoopAnimationHandler.AnimState.POP
                    && jumperClip.equals("jumpmario") && targetClip.equals("pop") && (HOST || pressed && released);
            case 2, 5 -> jumper.onGround() && target.onGround() && jumper.getY() < 82 && jumperState == CoopAnimationHandler.AnimState.NONE
                && targetState == CoopAnimationHandler.AnimState.NONE && jumperClip.isEmpty() && targetClip.isEmpty() && !fp && pendingTicks > 20 && (MISS || peakY > 84.5);
            default -> throw new AssertionError(pending);
        };
        if (pending == -1 || pending == 3) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        boolean landedWithoutBounce = !HOST && !MISS && (pending == 1 || pending == 4) && pressed && released && jumper.onGround() && jumper.getY() < 82;
        if (matched || landedWithoutBounce || pendingTicks > 220) {
            String detail = "miss=" + MISS + ", jumperState=" + jumperState + ", targetState=" + targetState + ", pal=[" + jumperClip + ", " + targetClip
                + "], firstPerson=" + fp + ", pressed=" + pressed + ", released=" + released + ", sends=" + sends
                + ", peakY=" + peakY + ", jumper=" + jumper.position() + ", target=" + target.position();
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void input(Minecraft client) {
        if (HOST || client.player == null) return;
        if (pending == 1 || pending == 4) {
            if (!walking) { client.getFramerateLimitTracker().onInputReceived(); client.options.keyUp.setDown(true); walking = true; }
            if (!pressed && client.player.getY() < 83.7 && client.player.getY() > 83.35) {
                client.getFramerateLimitTracker().onInputReceived(); client.options.keyJump.setDown(true); pressed = true;
                System.out.println("[Mario Input] Space down at " + client.player.position() + "; startTick=" + START_INPUT);
            }
            if (pressed && !released && ++jumpTicks >= 3) { client.options.keyJump.setDown(false); released = true; }
        } else if (pending == 2 || pending == 5) client.options.keyUp.setDown(false);
    }
    private static double targetX() { return MISS ? 6 : 2; }
    private static void prepare(MinecraftServer server, boolean initial) {
        var target = server.getPlayerList().getPlayerByName("AuditHost"); var jumper = server.getPlayerList().getPlayerByName("AuditGuest");
        for (var player : List.of(target, jumper)) {
            if (initial) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(player == target ? GameType.CREATIVE : GameType.SURVIVAL);
                player.removeAllEffects(); player.setHealth(20); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            player.setDeltaMovement(0, 0, 0); player.connection.teleport(player == target ? targetX() : .5, player == target ? 81 : 84, .5, -90, 0);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 1800) throw new AssertionError("Mario server timed out at " + phase);
        var target = server.getPlayerList().getPlayerByName("AuditHost"); var jumper = server.getPlayerList().getPlayerByName("AuditGuest");
        if (target == null || jumper == null || !ready.containsAll(List.of(target.getUUID(), jumper.getUUID()))) return;
        if (phase == 0) {
            for (int x = -4; x <= 18; x++) for (int z = -3; z <= 3; z++) {
                target.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int y = 81; y <= 90; y++) target.level().setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
            target.level().setBlock(new BlockPos(0, 83, 0), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            prepare(server, true); expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> { prepare(server, false); expect(server, -1); }
                case -1, 3 -> expect(server, phase == -1 ? 1 : 4);
                case 1, 4 -> {
                    int expected = MISS ? 0 : phase == 1 ? 1 : 2;
                    if (launches.size() != expected || requests != expected) throw new AssertionError("Wrong native Mario request/launch count: " + requests + "/" + launches.size());
                    expect(server, phase + 1);
                }
                case 2 -> { prepare(server, false); expect(server, 3); }
                case 5 -> {
                    if (!((Map<?, ?>)field(MarioJumpHandler.class, "marioAnimEnd")).isEmpty() || !((Map<?, ?>)field(MarioJumpHandler.class, "popAnimEnd")).isEmpty()) return;
                    if (!MISS) for (var launch : launches) {
                        if (launch.accepted.horizontalDistance() < .05 || Math.abs(launch.applied.y - .68) > .000001
                            || Math.hypot(launch.accepted.x - launch.applied.x, launch.accepted.z - launch.applied.z) > .000001)
                            throw new AssertionError("Mario horizontal movement was not preserved: " + launch);
                    }
                    System.out.println("[Mario Input] PASS: " + (MISS ? "out-of-range Space control" : "native W/Space head bounce, repeat, both PAL roles, landing/recovery and horizontal momentum") + "; requests=" + requests + ", launches=" + launches.size());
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
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private record Launch(Vec3 accepted, Vec3 impulse, Vec3 applied) {}
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "mario_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "mario_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private MarioInputAudit() {}
}
