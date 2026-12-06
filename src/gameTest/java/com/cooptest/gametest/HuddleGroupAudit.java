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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Three native clients; bound-G charge, domain Shift/hold/tap/break, no seeded gameplay clocks or memberships. */
public final class HuddleGroupAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final String MODE = System.getProperty("coopmoves.huddleGroupCancel", "none");
    private static final boolean TRACE = Boolean.getBoolean("coopmoves.huddleGroupTrace");
    private static final boolean VERIFY_YAW = Boolean.getBoolean("coopmoves.huddleGroupYaw");
    private static final List<String> NAMES = List.of("AuditHost", "AuditGuest", "AuditThird");
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static final Map<UUID, Integer> xp = new HashMap<>();
    private static final ArrayDeque<Request> commands = new ArrayDeque<>();
    private static Request pending;
    private static List<UUID> members;
    private static UUID leaver;
    private static Object observedSession;
    private static int phase, ticks, clientTicks, pendingTicks;
    private static long recoveredAt;
    private static long lastClientTickAt, maxBreakPollGapMs, seenBreakUntil, sentBreakAt;
    private static float postCompleteYaw;
    private static boolean completeYawSaved;
    private static String lastBreakState = "";
    private static boolean listening, sentReady, autoTap, breakSent;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.huddleGroupAudit"); }
    public static void init() {
        if (!Set.of("none", "founder", "joiner").contains(MODE)) throw new IllegalArgumentException("Invalid huddle group cancellation mode");
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> {
            if (Set.of("arm", "cancel", "finish").contains(packet.action)) commands.addLast(packet);
            else { pending = packet; pendingTicks = 0; if (packet.action.equals("paused")) autoTap = false; }
        });
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Huddle group client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Huddle Group] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(HuddleGroupAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(HuddleGroupAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 4000) throw new AssertionError("Huddle group client timed out");
        if (client.player == null || client.level == null) return;
        long now = System.nanoTime();
        if (lastClientTickAt != 0) maxBreakPollGapMs = Math.max(maxBreakPollGapMs, (now - lastClientTickAt) / 1_000_000L);
        lastClientTickAt = now;
        seenBreakUntil = Math.max(seenBreakUntil, (long)field(HuddleClientHandler.class, null, "breakUntil"));
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer();
                    server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Huddle Group] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (!commands.isEmpty()) {
            var request = commands.removeFirst();
            switch (request.action) {
                case "arm" -> {
                    ChargedDapClientHandler.getChargedDapKey().setDown(true);
                    ClientPlayNetworking.send(new HuddleHandler.HuddleShiftPayload(true));
                }
                case "cancel" -> { autoTap = false; ClientPlayNetworking.send(new HuddleHandler.HuddleCancelPayload()); }
                case "finish" -> {
                    ChargedDapClientHandler.getChargedDapKey().setDown(false);
                    System.out.println("[Huddle Group] COMPLETE on " + client.player.getName().getString()); client.stop(); return;
                }
                default -> throw new AssertionError(request.action);
            }
        }
        if (autoTap && HuddleClientHandler.isBarActive() && clientTicks % 2 == 0)
            ClientPlayNetworking.send(new HuddleHandler.HuddleTapPayload());
        if (autoTap && !breakSent && HuddleClientHandler.breakLeft() > 0) {
            sentBreakAt = System.currentTimeMillis();
            if (TRACE) System.out.println("[Huddle Group Break] Client " + client.player.getName().getString()
                + " sends native domain break; now=" + System.currentTimeMillis() + ", fraction=" + HuddleClientHandler.breakLeft());
            breakSent = true; ClientPlayNetworking.send(new HuddleHandler.HuddleBreakPressPayload());
        }
        if (pending == null) return;
        pendingTicks++;
        boolean in = CoopAnimationHandler.isInHuddleAnim(client.player.getUUID());
        int players = (int)field(HuddleClientHandler.class, null, "barPlayers");
        boolean matched = switch (pending.action) {
            case "founders" -> NAMES.subList(0, 2).stream().allMatch(name -> client.level.players().stream()
                .anyMatch(player -> player.getName().getString().equals(name) && CoopAnimationHandler.isInHuddleAnim(player.getUUID())))
                && (client.player.getName().getString().equals("AuditThird") ? !in : in);
            case "joined" -> in && NAMES.stream().allMatch(name -> client.level.players().stream()
                .anyMatch(player -> player.getName().getString().equals(name) && CoopAnimationHandler.isInHuddleAnim(player.getUUID())));
            case "qte", "paused" -> in && HuddleClientHandler.isBarActive() && players == 3 && HuddleClientHandler.barFill() > .05F;
            case "continuing" -> in && HuddleClientHandler.isBarActive() && players == (MODE.equals("none") ? 3 : 2);
            case "left", "completed", "settled" -> !in && !HuddleClientHandler.isBarActive() && !HuddleClientHandler.isCameraPinned()
                && !ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen() && !HuddleClientHandler.blocksG()
                && (!VERIFY_YAW || !pending.action.equals("settled") || Float.isFinite(client.player.getYRot())
                    && Math.abs(net.minecraft.util.Mth.wrapDegrees(client.player.getYRot() - postCompleteYaw)) <= 1
                    && !(boolean)field(HuddleClientHandler.class, null, "serverYawPinned"));
            default -> throw new AssertionError(pending.action);
        };
        float yawError = net.minecraft.util.Mth.wrapDegrees(client.player.getYRot() - pending.yaw);
        boolean yawFailure = VERIFY_YAW && Set.of("qte", "paused").contains(pending.action) && matched && pendingTicks >= 5
            && (!Float.isFinite(client.player.getYRot()) || Math.abs(yawError) > 1);
        if (yawFailure) matched = false;
        if ((matched && pendingTicks >= 5) || yawFailure || pendingTicks > 400) {
            if (matched && pending.action.equals("completed") && !completeYawSaved) {
                postCompleteYaw = client.player.getYRot(); completeYawSaved = true;
            }
            if (matched && (pending.action.equals("joined") || pending.action.equals("founders") && in)) {
                ChargedDapClientHandler.getChargedDapKey().setDown(false);
                ClientPlayNetworking.send(new HuddleHandler.HuddleShiftPayload(false));
                ClientPlayNetworking.send(new HuddleHandler.HuddleHoldOpenPayload(true));
            }
            if (matched && pending.action.equals("joined")) {
                ClientPlayNetworking.send(new HuddleHandler.HuddleHoldOpenPayload(false));
                autoTap = true;
            }
            if (matched && pending.action.equals("continuing")) { autoTap = true; maxBreakPollGapMs = 0; }
            if (matched && pending.action.equals("qte") && Boolean.getBoolean("coopmoves.huddleGroupCapture")) {
                Screenshot.takeScreenshot(com.cooptest.platform.ClientAccess.target(client), image -> {
                    try (image) {
                        var directory = client.gameDirectory.toPath().resolve("screenshots");
                        java.nio.file.Files.createDirectories(directory);
                        image.writeToFile(directory.resolve("huddle_group_qte.png"));
                        System.out.println("[Huddle Group] Captured three-player HUD " + image.getWidth() + "x" + image.getHeight());
                    } catch (Exception exception) { throw new IllegalStateException("Could not capture huddle HUD", exception); }
                });
            }
            String detail = pending.action + "; in=" + in + ", players=" + players + ", bar=" + HuddleClientHandler.barFill()
                + ", active=" + HuddleClientHandler.isBarActive() + ", camera=" + HuddleClientHandler.isCameraPinned()
                + ", perfectFrozen=" + ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen() + ", blocksG=" + HuddleClientHandler.blocksG()
                + ", breakSent=" + breakSent + ", sentBreakAt=" + sentBreakAt + ", seenBreakUntil=" + seenBreakUntil
                + ", maxBreakPollGapMs=" + maxBreakPollGapMs + ", yaw=" + client.player.getYRot()
                + ", requiredYaw=" + pending.yaw + ", yawError=" + yawError + ", yawFailure=" + yawFailure;
            ClientPlayNetworking.send(new Reply(pending.phase, matched, detail));
            if (!matched) throw new AssertionError(detail);
            pending = null;
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 4000) throw new AssertionError("Huddle group server timed out at phase " + phase);
        if (TRACE && observedSession != null && phase >= 5 && phase <= 6) {
            String state = breakState();
            if (!state.equals(lastBreakState)) {
                System.out.println("[Huddle Group Break] Server " + state + "; now=" + System.currentTimeMillis()
                    + "; remainingMs=" + ((long)field(observedSession.getClass(), observedSession, "breakUntil") - System.currentTimeMillis()));
                lastBreakState = state;
            }
        }
        var players = NAMES.stream().map(server.getPlayerList()::getPlayerByName).toList();
        if (players.stream().anyMatch(player -> player == null || !ready.contains(player.getUUID()))) return;
        if (phase == 0) {
            members = players.stream().map(ServerPlayer::getUUID).toList();
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) players.getFirst().level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (int index = 0; index < players.size(); index++) {
                var player = players.get(index); xp.put(player.getUUID(), player.experienceLevel);
                player.removeAllEffects();
                player.setGameMode(GameType.CREATIVE); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); player.connection.teleport(index == 0 ? .5 : index == 1 ? 1.9 : 1.2, 81, index == 2 ? 2 : .5, 0, 0);
                if (index < 2) send(server, player.getUUID(), "arm");
            }
            expect(server, 1, "founders");
        } else if (phase == 1 && ack.size() == 3) {
            Object session = session();
            observedSession = session;
            if (!new HashSet<>(list(session, "players")).equals(new HashSet<>(members.subList(0, 2)))) throw new AssertionError("Wrong naturally entered founders");
            System.out.println("[Huddle Group] Two native founders entered; third client observed them; registered hold-open admits a joiner");
            send(server, members.get(2), "arm"); expect(server, 2, "joined");
        } else if (phase == 2 && ack.size() == 3) {
            if (VERIFY_YAW && !((List<?>)field(HuddleHandler.class, null, "pendingGlide")).isEmpty()) return;
            if (!new HashSet<>(list(session(), "players")).equals(new HashSet<>(members))) throw new AssertionError("Third player's native charge did not join the existing huddle");
            System.out.println("[Huddle Group] Third socket player joined the existing actual session without seeding clocks/membership");
            expect(server, 3, "qte");
        } else if (phase == 3 && ack.size() == 3) {
            if ((double)field(session().getClass(), session(), "bar") < .45) return;
            if (VERIFY_YAW) for (UUID id : members) sendNonfiniteYaw(server.getPlayerList().getPlayer(id));
            expect(server, 4, "paused");
        } else if (phase == 4 && ack.size() == 3) {
            Object session = session();
            if (!MODE.equals("none")) {
                leaver = MODE.equals("joiner") ? members.get(2) : (UUID)field(session.getClass(), session, "p1");
                System.out.println("[Huddle Group] Cancelling actual " + MODE + ": " + server.getPlayerList().getPlayer(leaver).getName().getString());
                send(server, leaver, "cancel");
            }
            phase = 5; ack.clear();
            for (UUID id : members) send(server, id, id.equals(leaver) ? "left" : "continuing");
        } else if (phase == 5 && ack.size() == 3) {
            var expected = new HashSet<>(members); expected.remove(leaver);
            if (!new HashSet<>(list(session(), "players")).equals(expected)) throw new AssertionError("Cancellation did not preserve exactly the remaining group");
            if (leaver != null && HuddleHandler.isInHuddle(leaver)) throw new AssertionError("Leaver retained server membership");
            System.out.println("[Huddle Group] Membership and native HUD now reflect " + expected.size() + " survivors; no clocks seeded");
            expect(server, 6, "completed");
        } else if (phase == 6 && ack.size() == 3) {
            if (recoveredAt == 0) recoveredAt = System.currentTimeMillis();
            if (System.currentTimeMillis() - recoveredAt < 3000L) return;
            var finalMembers = new HashSet<>(members); finalMembers.remove(leaver);
            if (!(boolean)field(observedSession.getClass(), observedSession, "breakDone")
                || !((Set<?>)field(observedSession.getClass(), observedSession, "breakHits")).equals(finalMembers))
                throw new AssertionError("The actual group break was not accepted from exactly the final participants: " + breakState() + "; expected=" + finalMembers);
            for (var player : players) {
                if (HuddleHandler.isInHuddle(player.getUUID())) throw new AssertionError("Completed group retained membership");
                int reward = player.getUUID().equals(leaver) ? 0 : 2;
                if (player.experienceLevel != xp.get(player.getUUID()) + reward) throw new AssertionError("Wrong reward for " + player.getName().getString());
                var effects = List.of(MobEffects.REGENERATION, MobEffects.SPEED, MobEffects.STRENGTH, MobEffects.RESISTANCE);
                int[] amplifiers = {2, 2, 1, 0};
                for (int index = 0; index < effects.size(); index++) {
                    var effect = player.getEffect(effects.get(index));
                    if (reward == 0 ? effect != null : effect == null || effect.getAmplifier() != amplifiers[index] || effect.getDuration() <= 0)
                        throw new AssertionError("Wrong huddle buff reward for " + player.getName().getString() + ": " + effects.get(index));
                }
            }
            if (Thread.getAllStackTraces().keySet().stream().anyMatch(thread -> thread.isAlive() && thread.getName().equals("CoopMoves Huddle Effect")))
                throw new AssertionError("Completed group retained effect timer threads");
            System.out.println("[Huddle Group] Only final participants received two XP levels; no huddle effect timers remain");
            System.out.println("[Huddle Group] Actual group break accepted; regeneration III, speed III, strength II and resistance I granted only to final participants");
            if (VERIFY_YAW) for (UUID id : members) {
                var player = server.getPlayerList().getPlayer(id);
                sendYaw(player, 123); sendNonfiniteYaw(player);
            }
            expect(server, 7, "settled");
        } else if (phase == 7 && ack.size() == 3) {
            if (VERIFY_YAW) System.out.println("[Huddle Group] All three cameras aligned after native glides; active nonfinite and post-end stale yaw packets rejected");
            System.out.println("[Huddle Group] PASS: three native clients; cancel=" + MODE + "; seven phases; clocks/memberships not seeded");
            for (UUID id : members) send(server, id, "finish"); phase = 99;
        }
    }
    private static Object session() {
        var links = (Map<?, ?>)field(HuddleHandler.class, null, "playerSession");
        var sessions = (Map<?, ?>)field(HuddleHandler.class, null, "sessions");
        Object session = members.stream().map(links::get).filter(java.util.Objects::nonNull).map(sessions::get).findFirst().orElse(null);
        if (session == null) throw new AssertionError("Expected actual huddle session at phase " + phase);
        return session;
    }
    private static List<?> list(Object owner, String name) { return (List<?>)field(owner.getClass(), owner, name); }
    private static String breakState() {
        Class<?> type = observedSession.getClass();
        return "stage=" + field(type, observedSession, "stage") + "; done=" + field(type, observedSession, "breakDone")
            + "; hits=" + field(type, observedSession, "breakHits") + "; members=" + field(type, observedSession, "players")
            + "; deadline=" + field(type, observedSession, "breakUntil");
    }
    private static Object field(Class<?> type, Object owner, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void expect(MinecraftServer server, int next, String action) {
        phase = next; ack.clear(); for (UUID id : members) send(server, id, action);
    }
    private static void send(MinecraftServer server, UUID id, String action) {
        var player = server.getPlayerList().getPlayer(id);
        float yaw = 0;
        if (VERIFY_YAW && Set.of("qte", "paused").contains(action)) {
            var center = (net.minecraft.world.phys.Vec3)field(observedSession.getClass(), observedSession, "center");
            yaw = (float)-Math.toDegrees(Math.atan2(center.x - player.getX(), center.z - player.getZ()));
        }
        ServerPlayNetworking.send(player, new Request(phase, action, yaw));
    }
    private static void sendYaw(ServerPlayer player, float yaw) {
        try {
            var type = Class.forName("com.cooptest.HuddleHandler$HuddleYawPayload");
            ServerPlayNetworking.send(player, (CustomPacketPayload)type.getDeclaredConstructor(float.class).newInstance(yaw));
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void sendNonfiniteYaw(ServerPlayer player) {
        sendYaw(player, Float.NaN); sendYaw(player, Float.POSITIVE_INFINITY); sendYaw(player, Float.NEGATIVE_INFINITY);
    }
    private record Request(int phase, String action, float yaw) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "huddle_group_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeUtf(p.action); b.writeFloat(p.yaw); }, b -> new Request(b.readVarInt(), b.readUtf(), b.readFloat()));
        @Override public Type<Request> type() { return TYPE; }
    }
    private record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "huddle_group_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private HuddleGroupAudit() {}
}
