package com.cooptest.gametest;

import com.cooptest.HighFiveHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.SikeFollowUpHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.client.SikeFollowUpClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerLivingEntityEvents;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Real H/RMB fake-out and bound G follow-up; all gameplay clocks remain native. */
public final class SikeInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final String MODE = System.getProperty("coopmoves.sikeInputMode", "followup");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static final List<String> damage = new ArrayList<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, matchingTicks;
    private static boolean listening, sentReady, pulsed, gDown, flickerSeen;
    private static long releaseAt, phaseAt, freezeSince;
    private static double victimPeak = 81;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.sikeInputAudit"); }
    public static Boolean rawKeyOverride(int code) {
        var key = ChargedDapClientHandler.getChargedDapKey();
        return enabled() && key != null && code == KeyBindingHelper.getBoundKeyOf(key).getValue() ? gDown : null;
    }
    public static void sent(CustomPacketPayload packet) {
        if (enabled() && (packet instanceof HighFiveHandler.SikeRequestPayload
                || packet instanceof HighFiveHandler.HighFiveRequestPayload || packet instanceof SikeFollowUpHandler.SikePressPayload
                || packet instanceof com.cooptest.highfive.HighFiveShakeHandler.ShakeArmTogglePayload)) {
            System.out.println("[Sike Input] Sent: " + packet.type().id());
        }
    }
    public static void init() {
        if (!Set.of("followup", "timeout", "mutual", "handshake-control").contains(MODE)) throw new IllegalArgumentException(MODE);
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 5) {
                release(context.client());
                System.out.println("[Sike Input] COMPLETE on " + (HOST ? "host" : "guest"));
                context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; matchingTicks = 0; pulsed = false;
                phaseAt = System.currentTimeMillis(); freezeSince = 0;
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Sike client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Sike Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (HOST && phase >= 2 && entity instanceof ServerPlayer player && Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())) {
                String detail = player.getName().getString() + " amount=" + amount + " healthBefore=" + player.getHealth() + " source=" + source.getMsgId();
                damage.add(detail); System.out.println("[Sike Input] Damage: " + detail);
            }
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(SikeInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(SikeInputAudit::server);
    }
    private static void release(Minecraft client) {
        HighFiveClientHandler.getHighFiveKey().setDown(false); client.options.keyUse.setDown(false);
        ChargedDapClientHandler.getChargedDapKey().setDown(false); gDown = false; releaseAt = 0;
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Sike client timed out at " + pending);
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Sike Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) release(client);
        if (pending == 0) return;
        pendingTicks++;
        boolean handshakeControl = MODE.equals("handshake-control");
        if (!pulsed && (handshakeControl ? HOST && pending >= 1 && pending <= 4
                : pending == 1 && HOST || pending == 2 && !HOST || pending == 3 && HOST && MODE.equals("followup"))) {
            if (handshakeControl && (pending == 2 || pending == 3)) {
                client.options.keyUse.setDown(true);
            } else if (pending == 3) {
                if (!SikeFollowUpClientHandler.isArmed()) return;
                gDown = true; ChargedDapClientHandler.getChargedDapKey().setDown(true);
            } else {
                client.options.keyUse.setDown(!handshakeControl && (HOST || MODE.equals("mutual")));
                HighFiveClientHandler.getHighFiveKey().setDown(true);
            }
            pulsed = true; releaseAt = System.currentTimeMillis() + 180;
            System.out.println("[Sike Input] Pulse phase=" + pending + ", use=" + client.options.keyUse.isDown() + ", g=" + gDown);
        }
        var actors = client.level.players().stream().filter(p -> Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())).toList();
        var clips = actors.stream().map(p -> StrongSlapInputNetworkAudit.animation(client, p.getUUID())).toList();
        var attacker = actors.stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var victim = actors.stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        boolean frozen = HighFiveClientHandler.isLocalPlayerFrozen(), armed = SikeFollowUpClientHandler.isArmed();
        boolean flicker = SikeFollowUpClientHandler.isFlickering(); flickerSeen |= flicker;
        boolean noya = attacker != null && StrongSlapInputNetworkAudit.animation(client, attacker.getUUID()).equals("noya");
        long now = System.currentTimeMillis();
        if (pending == 3 && MODE.equals("followup") && frozen && noya && freezeSince == 0) freezeSince = now;
        boolean prematureThaw = pending == 3 && MODE.equals("followup") && freezeSince != 0
            && now - freezeSince < 1700 && !frozen;
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> actors.size() == 2 && client.player.onGround() && client.player.getHealth() == 20
                && clips.stream().allMatch(String::isEmpty) && !frozen && !armed;
            case 1 -> attacker != null && HighFiveClientHandler.hasHandRaised(attacker.getUUID()) && releaseAt == 0;
            case 2 -> handshakeControl ? releaseAt == 0 && (HOST ? com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerArmed()
                    : attacker != null && HighFiveClientHandler.hasHandRaised(attacker.getUUID()))
                : actors.size() == 2 && (MODE.equals("mutual") ? clips.stream().allMatch(String::isEmpty) && !frozen && !armed && client.player.getHealth() == 14
                : victim != null && StrongSlapInputNetworkAudit.animation(client, victim.getUUID()).equals("highfive_sike")
                    && (HOST ? armed && !frozen : frozen && !armed));
            case 3 -> handshakeControl ? releaseAt == 0 && !com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerArmed()
                    && now - phaseAt >= 400 && attacker != null && HighFiveClientHandler.hasHandRaised(attacker.getUUID())
                : MODE.equals("followup") ? noya && frozen && freezeSince != 0 && now - freezeSince >= 1700 && (HOST || flickerSeen)
                : now - phaseAt >= 3000 && !armed && !frozen && clips.size() == 2 && clips.stream().allMatch(String::isEmpty);
            case 4 -> client.player.onGround() && !frozen && !armed && !flicker && !FirstPersonAnimationTest.isActive()
                && client.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > 0
                && clips.size() == 2 && clips.stream().allMatch(String::isEmpty);
            default -> throw new AssertionError(pending);
        };
        matchingTicks = matched ? matchingTicks + 1 : 0;
        if (matchingTicks >= 4 || prematureThaw || pendingTicks > 400) {
            boolean inputChecked = matched && (pending == 4 || pending == 3 && MODE.equals("followup"));
            if (inputChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean moves = client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (moves != (pending == 4)) throw new AssertionError("Sike movement freeze disagrees with phase " + pending);
            }
            String detail = "mode=" + MODE + ", clips=" + clips + ", frozen=" + frozen + ", armed=" + armed + ", flicker=" + flicker
                + ", flickerSeen=" + flickerSeen + ", freezeMs=" + (freezeSince == 0 ? 0 : now - freezeSince)
                + ", prematureThaw=" + prematureThaw + ", health=" + client.player.getHealth() + ", observedTicks=" + matchingTicks
                + ", ground=" + client.player.onGround() + ", position=" + client.player.position() + ", firstPerson=" + FirstPersonAnimationTest.isActive()
                + ", handshakeArmed=" + com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerArmed() + ", inputChecked=" + inputChecked;
            boolean success = matched && !prematureThaw;
            ClientPlayNetworking.send(new Reply(pending, success, detail)); pending = 0;
            if (!success) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Sike server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase >= 2) victimPeak = Math.max(victimPeak, b.getY());
        if (phase == 0) {
            for (int x = -32; x <= 32; x++) for (int z = -8; z <= 8; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.SURVIVAL);
                com.cooptest.platform.EntityActions.invulnerable(player, false); player.removeAllEffects(); player.setHealth(20);
                player.getFoodData().setFoodLevel(16); player.getFoodData().setSaturation(0);
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) player.setItemSlot(slot, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(0, 0, 0);
                player.connection.teleport(player == a ? .5 : 1.9, 81, .5, player == a ? -90 : 90, 0);
            }
            expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> {
                    for (var player : List.of(a, b)) player.connection.teleport(player == a ? .5 : 1.9, 81, .5, player == a ? -90 : 90, 0);
                    expect(server, -1);
                }
                case -1 -> expect(server, 1);
                case 1 -> {
                    if (!HighFiveHandler.hasHandRaised(a.getUUID())) throw new AssertionError("Native fake-out did not arm");
                    expect(server, 2);
                }
                case 2 -> {
                    if (MODE.equals("handshake-control") && !com.cooptest.highfive.HighFiveShakeHandler.isArmed(a.getUUID())) throw new AssertionError("Fresh RMB did not arm handshake");
                    expect(server, 3);
                }
                case 3 -> expect(server, 4);
                case 4 -> {
                    for (String name : List.of("sessions", "pendingQTE", "qteOpenedAt", "animSessions")) if (!((Map<?, ?>)field(SikeFollowUpHandler.class, name)).isEmpty())
                        throw new AssertionError("Sike state survived: " + name);
                    if (MODE.equals("followup") && (!(b.getHealth() < 20 && b.isAlive()) || a.getHealth() != 20 || damage.isEmpty() || victimPeak <= 81.25))
                        throw new AssertionError("Missing native follow-up damage/launch: health=" + a.getHealth() + "/" + b.getHealth() + ", peak=" + victimPeak + ", damage=" + damage);
                    if (MODE.equals("timeout") && (a.getHealth() != 20 || b.getHealth() != 20 || !damage.isEmpty())) throw new AssertionError("Unanswered fake-out dealt damage");
                    if (MODE.equals("mutual") && (a.getHealth() != 14 || b.getHealth() != 14)) throw new AssertionError("Mutual Sike damage differs");
                    if (MODE.equals("handshake-control") && (!damage.isEmpty() || a.getHealth() != 20 || b.getHealth() != 20
                            || com.cooptest.highfive.HighFiveShakeHandler.isArmed(a.getUUID()) || HighFiveHandler.hasHandRaised(a.getUUID())))
                        throw new AssertionError("Handshake input control did not retire cleanly");
                    System.out.println("[Sike Input] PASS: mode=" + MODE + ", native H/RMB/G, sustained freeze, damage/launch and paired recovery; health="
                        + a.getHealth() + "/" + b.getHealth() + ", victimPeak=" + victimPeak + ", damageRequests=" + damage.size());
                    expect(server, 5);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "sike_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "sike_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private SikeInputAudit() {}
}
