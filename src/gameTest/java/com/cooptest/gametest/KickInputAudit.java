package com.cooptest.gametest;

import com.cooptest.GrabInputHandler;
import com.cooptest.KickHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.KickClientHandler;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientInputs;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.mojang.blaze3d.platform.InputConstants;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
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

/** Full vanilla keyboard dispatch; no seeded attack, sprint, charge clocks, or motion. */
public final class KickInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final String VARIANT = System.getProperty("coopmoves.kickVariant", "normal");
    private static final boolean PROBE = Boolean.getBoolean("coopmoves.kickChatProbe");
    private static final boolean CHARGED = !VARIANT.equals("normal");
    private static final boolean DROP = VARIANT.equals("drop");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, pressCount;
    private static boolean listening, sentReady, installed, pressed, released, sawCharge, sawResult, hit, resultDrop;
    private static boolean sawServerCharge;
    private static long pressedAt, releasedAt;
    private static double initialX, peakTargetX;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.kickInputAudit"); }
    public static void init() {
        if (!Set.of("normal", "short", "drop").contains(VARIANT)) throw new IllegalArgumentException(VARIANT);
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 4) {
                System.out.println("[Kick Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else { pending = packet.phase; pendingTicks = 0; }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Kick client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Kick Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(KickInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(KickInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2000) throw new AssertionError("Kick client timed out");
        if (client.player == null || client.level == null) return;
        if (!installed) {
            installed = true;
            if (!PROBE) {
                binding().setKey(ClientInputs.KEYBOARD.getOrCreate(InputConstants.KEY_K)); KeyMapping.resetMapping();
            }
        }
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Kick Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var actor = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var target = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (actor == null || target == null) return;
        if (HOST && pending == 1) {
            if (CHARGED && pendingTicks == 1) { key(client, InputConstants.KEY_W, true); key(client, InputConstants.KEY_LCONTROL, true); }
            if (!pressed && (!CHARGED || client.player.isSprinting())) {
                key(client, PROBE ? InputConstants.KEY_T : InputConstants.KEY_K, true); pressed = true; pressedAt = System.currentTimeMillis(); pressCount++;
            }
            if (pressed && !released && (PROBE || !CHARGED ? pendingTicks > 4 : actor.distanceTo(target) < (DROP ? 2.6 : 1.8))) {
                key(client, PROBE ? InputConstants.KEY_T : InputConstants.KEY_K, false); released = true; releasedAt = System.currentTimeMillis();
                if (CHARGED && ((releasedAt - pressedAt >= 3000) != DROP)) throw new AssertionError("Unexpected actual charge duration: " + (releasedAt - pressedAt));
            }
            if (released && (!CHARGED || sawResult)) { key(client, InputConstants.KEY_W, false); key(client, InputConstants.KEY_LCONTROL, false); }
        }
        String clip = StrongSlapInputNetworkAudit.animation(client, actor.getUUID());
        var state = CoopAnimationHandler.getAnimState(actor.getUUID());
        boolean fp = FirstPersonAnimationTest.isActive();
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> actor.onGround() && target.onGround() && Math.abs(actor.getX() - .5) < .1
                && Math.abs(target.getX() - targetX()) < .1 && Math.abs(actor.getY() - 81) < .1;
            case 1 -> PROBE ? pendingTicks > 6 && (!HOST || pressed && released && ClientAccess.screen(client) instanceof net.minecraft.client.gui.screens.ChatScreen)
                : state == (DROP ? CoopAnimationHandler.AnimState.DROP_KICK : CoopAnimationHandler.AnimState.KICK)
                    && clip.equals(DROP ? "drop_kick" : "kick") && (!HOST || sawResult && released && fp);
            case 2 -> clip.isEmpty() && state == CoopAnimationHandler.AnimState.NONE && !fp && actor.onGround() && target.onGround()
                && (!HOST || !KickClientHandler.isLocalPlayerKickCharging() && !KickClientHandler.isOnCooldown()) && pendingTicks > 45;
            case 3 -> !HOST || sawResult && hit && resultDrop == DROP && (!CHARGED || sawCharge) && pressCount == 1;
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched || pendingTicks > 260) {
            String detail = "variant=" + VARIANT + ", probe=" + PROBE + ", state=" + state + ", pal=" + clip + ", firstPerson=" + fp
                + ", charging=" + KickClientHandler.isLocalPlayerKickCharging() + ", cooldown=" + KickClientHandler.isOnCooldown()
                + ", screen=" + (ClientAccess.screen(client) == null ? "none" : ClientAccess.screen(client).getClass().getSimpleName())
                + ", pressed=" + pressed + ", released=" + released + ", chargeMs=" + (releasedAt - pressedAt)
                + ", sawResult=" + sawResult + ", hit=" + hit + ", drop=" + resultDrop + ", sawCharge=" + sawCharge
                + ", actor=" + actor.position() + ", target=" + target.position();
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static double targetX() { return DROP ? 36.5 : CHARGED ? 8.5 : 1.9; }
    private static void server(MinecraftServer server) {
        if (++ticks > 2000) throw new AssertionError("Kick server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase > 0) {
            sawServerCharge |= ((Map<?, ?>)field(KickHandler.class, "chargeStart")).containsKey(a.getUUID());
            peakTargetX = Math.max(peakTargetX, b.getX());
        }
        if (phase == 0) {
            for (int x = -4; x <= 80; x++) for (int z = -3; z <= 3; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(player == a ? GameType.CREATIVE : GameType.SURVIVAL);
                player.removeAllEffects(); player.setHealth(20); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); player.connection.teleport(player == a ? .5 : targetX(), 81, .5, player == a ? -90 : 90, 0);
            }
            initialX = targetX(); peakTargetX = initialX; expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> {
                    a.connection.teleport(.5, 81, .5, -90, 0); b.connection.teleport(targetX(), 81, .5, 90, 0); expect(server, -1);
                }
                case -1 -> expect(server, 1);
                case 1 -> {
                    if (PROBE) {
                        System.out.println("[Kick Input] PASS: full vanilla T dispatch opens chat with the inherited binding; health=" + b.getHealth()); expect(server, 4);
                    } else {
                        float expectedHealth = DROP ? 10 : 18;
                        if (b.getHealth() != expectedHealth || sawServerCharge != CHARGED)
                            throw new AssertionError("Kick damage/charge mismatch: health=" + b.getHealth() + ", sawServerCharge=" + sawServerCharge);
                        expect(server, 2);
                    }
                }
                case 2 -> {
                    if (peakTargetX - initialX < (DROP ? 3 : .5)) throw new AssertionError("Missing native target knockback: " + (peakTargetX - initialX));
                    if (a.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getModifier(Identifier.fromNamespaceAndPath("testcoop", "kick_slow")) != null)
                        throw new AssertionError("Kick slowdown survived recovery");
                    expect(server, 3);
                }
                case 3 -> { System.out.println("[Kick Input] PASS: full keyboard " + VARIANT + ", damage, knockback=" + (peakTargetX - initialX) + ", both-client PAL and recovery, result acknowledgement"); expect(server, 4); }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static void key(Minecraft client, int key, boolean down) {
        try {
            var method = KeyboardHandler.class.getDeclaredMethod("keyPress", long.class, int.class, KeyEvent.class); method.setAccessible(true);
            int keycode = 0;
            if (ClientInputs.KEYBOARD.name().equals("KEYBOARD")) {
                if (key == InputConstants.KEY_LCONTROL) keycode = (1 << 30) | key;
                else if (key == InputConstants.KEY_W) keycode = 'w';
                else if (key == InputConstants.KEY_K) keycode = 'k';
                else if (key == InputConstants.KEY_T) keycode = 't';
            }
            method.invoke(client.keyboardHandler, client.getWindow().handle(), down ? InputConstants.PRESS : InputConstants.RELEASE,
                new KeyEvent(key, keycode, key == InputConstants.KEY_LCONTROL && down ? InputConstants.MOD_CONTROL : 0));
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public static <T extends CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> observeReceiver(
            CustomPacketPayload.Type<T> type, ClientPlayNetworking.PlayPayloadHandler<T> delegate) {
        if (!enabled() || !type.equals(KickHandler.KickResultPayload.ID) && !type.equals(KickHandler.KickChargeSyncPayload.ID)) return delegate;
        return (packet, context) -> {
            delegate.receive(packet, context);
            context.client().execute(() -> {
                if (packet instanceof KickHandler.KickResultPayload result) { sawResult = true; hit = result.hit(); resultDrop = result.isDropKick(); }
                if (packet instanceof KickHandler.KickChargeSyncPayload charge && charge.isCharging()) sawCharge = true;
            });
        };
    }
    private static KeyMapping binding() { return (KeyMapping)field(GrabInputHandler.class, "throwKey"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "kick_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "kick_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private KickInputAudit() {}
}
