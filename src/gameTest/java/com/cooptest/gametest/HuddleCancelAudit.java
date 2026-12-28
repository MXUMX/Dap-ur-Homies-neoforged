package com.cooptest.gametest;

import com.cooptest.HuddleHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.HuddleClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.net.InetAddress;
import java.util.ArrayDeque;
import java.util.HashSet;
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

/** Native bound-G charge and real socket players; Shift/tap/break use registered domain payloads, not physical keys. */
public final class HuddleCancelAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean CANCEL = Boolean.parseBoolean(System.getProperty("coopmoves.huddleProbeCancel", "true"));
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static final ArrayDeque<Request> commands = new ArrayDeque<>();
    private static Request pending;
    private static UUID a, b;
    private static int phase, ticks, clientTicks, pendingTicks, xpA, xpB;
    private static long recoveredAt;
    private static boolean listening, sentReady, autoTap, breakSent;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.huddleProbe"); }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> {
            if (Set.of("entered", "qte", "cancelled", "completed").contains(packet.action)) { pending = packet; pendingTicks = 0; }
            else commands.addLast(packet);
        });
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Huddle client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Huddle Probe] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(HuddleCancelAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(HuddleCancelAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2000) throw new AssertionError("Huddle client probe timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer();
                    server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Huddle Probe] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (!commands.isEmpty()) {
            var packet = commands.removeFirst();
            switch (packet.action) {
                case "arm" -> {
                    ChargedDapClientHandler.getChargedDapKey().setDown(true);
                    ClientPlayNetworking.send(new HuddleHandler.HuddleShiftPayload(true));
                    autoTap = true;
                }
                case "cancel" -> { autoTap = false; ClientPlayNetworking.send(new HuddleHandler.HuddleCancelPayload()); }
                case "finish" -> {
                    ChargedDapClientHandler.getChargedDapKey().setDown(false);
                    System.out.println("[Huddle Probe] COMPLETE on " + (HOST ? "host" : "guest")); client.stop(); return;
                }
                default -> throw new AssertionError(packet.action);
            }
        }
        if (autoTap && HuddleClientHandler.isBarActive() && clientTicks % 2 == 0)
            ClientPlayNetworking.send(new HuddleHandler.HuddleTapPayload());
        if (!CANCEL && autoTap && !breakSent && HuddleClientHandler.breakLeft() > 0) {
            breakSent = true; ClientPlayNetworking.send(new HuddleHandler.HuddleBreakPressPayload());
        }
        if (pending == null) return;
        pendingTicks++;
        boolean in = CoopAnimationHandler.isInHuddleAnim(client.player.getUUID());
        boolean matched = switch (pending.action) {
            case "entered" -> in;
            case "qte" -> in && HuddleClientHandler.isBarActive() && HuddleClientHandler.barFill() > .05F;
            case "cancelled", "completed" -> !in && !HuddleClientHandler.isBarActive() && !HuddleClientHandler.isCameraPinned()
                && !ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
            default -> throw new AssertionError(pending.action);
        };
        if ((matched && pendingTicks >= 5) || pendingTicks > 300) {
            if (matched && pending.action.equals("entered")) {
                ChargedDapClientHandler.getChargedDapKey().setDown(false);
                ClientPlayNetworking.send(new HuddleHandler.HuddleShiftPayload(false));
            }
            String detail = pending.action + "; in=" + in + ", bar=" + HuddleClientHandler.barFill()
                + ", active=" + HuddleClientHandler.isBarActive() + ", camera=" + HuddleClientHandler.isCameraPinned()
                + ", perfectFrozen=" + ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
            ClientPlayNetworking.send(new Reply(pending.phase, matched, detail));
            if (!matched) throw new AssertionError(detail);
            pending = null;
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 1600) throw new AssertionError("Huddle server probe timed out at phase " + phase);
        var host = server.getPlayerList().getPlayerByName("AuditHost");
        var guest = server.getPlayerList().getPlayerByName("AuditGuest");
        if (host == null || guest == null || !ready.contains(host.getUUID()) || !ready.contains(guest.getUUID())) return;
        if (phase == 0) {
            a = host.getUUID(); b = guest.getUUID(); xpA = host.experienceLevel; xpB = guest.experienceLevel;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) host.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : new net.minecraft.server.level.ServerPlayer[]{host, guest}) {
                player.setGameMode(GameType.CREATIVE); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); player.connection.teleport(player == host ? .5 : 1.9, 81, .5, 0, 0);
                send(server, player.getUUID(), "arm");
            }
            expect(server, 1, "entered");
        } else if (phase == 1 && ack.size() == 2) {
            if (!HuddleHandler.isInHuddle(a) || !HuddleHandler.isInHuddle(b)) throw new AssertionError("Native charge/Shift entry did not create both server memberships");
            System.out.println("[Huddle Probe] Native bound-G/default-age charge and registered Shift entry created the actual huddle");
            expect(server, 2, "qte");
        } else if (phase == 2 && ack.size() == 2) {
            String key = (String)map("playerSession").get(a); Object session = map("sessions").get(key);
            if (session == null) throw new AssertionError("Huddle disappeared before cancellation/control");
            double bar;
            try { var field = session.getClass().getDeclaredField("bar"); field.setAccessible(true); bar = field.getDouble(session); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            if (bar < .45) return;
            System.out.println("[Huddle Probe] Actual two-player bar filled to " + bar + "; cancel=" + CANCEL);
            if (CANCEL) send(server, a, "cancel");
            expect(server, 3, CANCEL ? "cancelled" : "completed");
        } else if (phase == 3 && ack.size() == 2) {
            if (recoveredAt == 0) recoveredAt = System.currentTimeMillis();
            if (System.currentTimeMillis() - recoveredAt < 3000L) return;
            if (HuddleHandler.isInHuddle(a) || HuddleHandler.isInHuddle(b)) throw new AssertionError("Completed/cancelled huddle retained server membership");
            int reward = CANCEL ? 0 : 2;
            if (host.experienceLevel != xpA + reward || guest.experienceLevel != xpB + reward) throw new AssertionError("Wrong huddle XP reward after cancel/control");
            long timers = Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.isAlive() && thread.getName().equals("CoopMoves Huddle Effect")).count();
            if (timers != 0) throw new AssertionError("Completed huddle retained " + timers + " effect timer threads");
            System.out.println("[Huddle Probe] Delayed effects settled; live huddle effect timer threads=0");
            System.out.println("[Huddle Probe] PASS: native huddle " + (CANCEL ? "cancellation" : "fill/break/reward control") + "; clocks not seeded");
            send(server, a, "finish"); send(server, b, "finish"); phase = 99;
        }
    }
    private static Map<?, ?> map(String name) {
        try { var field = HuddleHandler.class.getDeclaredField(name); field.setAccessible(true); return (Map<?, ?>)field.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void expect(MinecraftServer server, int next, String action) {
        phase = next; ack.clear(); send(server, a, action); send(server, b, action);
    }
    private static void send(MinecraftServer server, UUID id, String action) { ServerPlayNetworking.send(server.getPlayerList().getPlayer(id), new Request(phase, action)); }
    private record Request(int phase, String action) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "huddle_probe_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeUtf(p.action); }, b -> new Request(b.readVarInt(), b.readUtf()));
        @Override public Type<Request> type() { return TYPE; }
    }
    private record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "huddle_probe_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private HuddleCancelAudit() {}
}
