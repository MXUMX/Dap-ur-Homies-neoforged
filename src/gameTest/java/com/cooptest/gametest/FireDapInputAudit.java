package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FireComboClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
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

/** Real fire-dap entry API and default follow-up clocks; test-only raw key pulses, not physical keyboard events. */
public final class FireDapInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MOVING_CHARGE = Boolean.getBoolean("coopmoves.fireDapMovingCharge");
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static int phase, ticks, clientTicks, pendingPhase, pendingTicks;
    private static boolean listening, sentReady, pulsed, rawDown;
    private static long releaseAt;
    private static boolean rebind;
    private static String lastObservation = "";
    private static String lastServerObservation = "";
    private static int groundedTicks, interactionTrackingLosses;
    private static boolean interactionStarted;
    private static long movingChargeStarted;
    private static boolean approachStopped;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.fireDapInputAudit"); }
    public static Boolean rawKeyOverride(int code) {
        if (!enabled() || ChargedDapClientHandler.getChargedDapKey() == null) return null;
        int bound = KeyBindingHelper.getBoundKeyOf(ChargedDapClientHandler.getChargedDapKey()).getValue();
        return bound == code ? rawDown : null;
    }
    public static void recordSend() {
        if (enabled()) FireInputObservations.record("c2s-send", "phase=" + pendingPhase + ", raw=" + rawDown
            + ", prompt=" + field(FireComboClientHandler.class, "promptFrom") + ", until=" + field(FireComboClientHandler.class, "armedUntil"));
    }
    public static void recordTrackingLoss() {
        if (enabled() && interactionStarted) interactionTrackingLosses++;
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 4) {
                rawDown = false;
                interactionStarted = false;
                System.out.println("[Fire Dap Input] COMPLETE on " + (HOST ? "host" : "guest"));
                context.client().stop();
            } else {
                pendingPhase = packet.phase; pendingTicks = 0;
                if (packet.phase == 1) interactionStarted = true;
                if (MOVING_CHARGE && packet.phase == -2) {
                    ChargedDapClientHandler.getChargedDapKey().setDown(true);
                    context.client().options.keyUp.setDown(true);
                    context.client().options.keySprint.setDown(false);
                }
                if (MOVING_CHARGE && packet.phase == 1) {
                    ChargedDapClientHandler.getChargedDapKey().setDown(false);
                    context.client().options.keyUp.setDown(false);
                    context.client().options.keySprint.setDown(false);
                }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) {
                System.out.println("[Fire Dap Failure Records] Server/native host:\n" + FireInputObservations.snapshot());
                throw new AssertionError("Fire dap client " + context.player().getName().getString() + ": " + packet.detail);
            }
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Fire Dap Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(FireDapInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(FireDapInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Fire dap client timed out");
        if (client.player == null || client.level == null) return;
        if (!rebind) {
            rebind = true;
            if (Boolean.getBoolean("coopmoves.fireDapRebind")) ChargedDapClientHandler.getChargedDapKey().setKey(
                com.cooptest.platform.ClientInputs.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_K));
        }
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Fire Dap Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) rawDown = false;
        if (MOVING_CHARGE && !approachStopped && ChargedDapClientHandler.isLocalPlayerCharging()) {
            var partner = client.level.players().stream().filter(player -> player != client.player
                && Set.of("AuditHost", "AuditGuest").contains(player.getName().getString())).findFirst().orElse(null);
            if (partner != null && client.player.distanceTo(partner) <= 2) {
                approachStopped = true;
                client.options.keyUp.setDown(false);
                FireInputObservations.record("approach-stop", "distance=" + client.player.distanceTo(partner)
                    + ", G=" + ChargedDapClientHandler.getChargedDapKey().isDown());
            }
        }
        if (pendingPhase == 0) return;
        pendingTicks++;
        var state = CoopAnimationHandler.getAnimState(client.player.getUUID());
        var animations = client.level.players().stream().filter(player -> Set.of("AuditHost", "AuditGuest").contains(player.getName().getString()))
            .map(player -> StrongSlapInputNetworkAudit.animation(client, player.getUUID())).toList();
        boolean armed = FireComboClientHandler.isArmed(), frozen = ChargedDapClientHandler.isLocalPlayerFireDapFrozen();
        {
            String observation = "phase=" + pendingPhase + ", state=" + state + ", armed=" + armed + ", frozen=" + frozen
                + ", firstPerson=" + FirstPersonAnimationTest.isActive() + ", pal=" + animations + ", raw=" + rawDown
                + ", polled=" + com.cooptest.platform.ClientInputs.keyDown(KeyBindingHelper.getBoundKeyOf(ChargedDapClientHandler.getChargedDapKey()).getValue())
                + ", sent=" + field(FireComboClientHandler.class, "sentThisWindow") + ", wasPressed=" + field(FireComboClientHandler.class, "wasPressed");
            if (!lastObservation.equals(observation)) {
                lastObservation = observation;
                FireInputObservations.record("client-state", observation + ", prompt=" + field(FireComboClientHandler.class, "promptFrom")
                    + ", until=" + field(FireComboClientHandler.class, "armedUntil"));
                if (Boolean.getBoolean("coopmoves.fireDapTrace")) System.out.println("[Fire Dap Observation] " + observation);
            }
        }
        if (pendingPhase == 2 && !pulsed && armed && System.currentTimeMillis() >= (long)field(FireComboClientHandler.class, "promptFrom") + 20) {
            pulsed = true; rawDown = true; releaseAt = System.currentTimeMillis() + 160;
            if (!com.cooptest.platform.ClientInputs.keyDown(KeyBindingHelper.getBoundKeyOf(ChargedDapClientHandler.getChargedDapKey()).getValue()))
                throw new AssertionError("Test-only raw-key shim did not affect the real input poll");
            FireInputObservations.record("key-pulse", "prompt=" + field(FireComboClientHandler.class, "promptFrom")
                + ", until=" + field(FireComboClientHandler.class, "armedUntil"));
            System.out.println("[Fire Dap Input] Pulsed current bound dap input within the actual follow-up prompt; raw input shim only");
        }
        boolean matched = switch (pendingPhase) {
            case -4 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK)
                && (!MOVING_CHARGE || client.level.getBlockState(new BlockPos(-24, 80, 0)).is(Blocks.GRASS_BLOCK)
                    && client.level.getBlockState(new BlockPos(24, 80, 0)).is(Blocks.GRASS_BLOCK));
            case -1 -> client.player.onGround()
                && client.level.getBlockState(BlockPos.containing(client.player.getX(), client.player.getBoundingBox().minY - .05, client.player.getZ())).is(Blocks.GRASS_BLOCK)
                && animations.size() == 2 && animations.stream().allMatch(String::isEmpty)
                && client.level.players().stream().filter(player -> Set.of("AuditHost", "AuditGuest").contains(player.getName().getString()))
                    .allMatch(player -> player.distanceTo(client.player) < (MOVING_CHARGE ? 55 : 3)
                        && Math.abs(player.getY() - 81) < .1 && Math.abs(player.getX()) < (MOVING_CHARGE ? 25 : 3));
            case -2 -> ChargedDapClientHandler.isLocalPlayerCharging() && ChargedDapClientHandler.getChargedDapKey().isDown()
                && client.options.keyUp.isDown();
            case 1 -> armed && frozen && state == CoopAnimationHandler.AnimState.FIRE_DAP_HIT && FirstPersonAnimationTest.isActive()
                && animations.size() == 2 && animations.stream().allMatch(name -> name.equals("fire_dap_hit"));
            case 2 -> pulsed && !armed && frozen && (state == CoopAnimationHandler.AnimState.FIRE_DAP_COMBO_P1
                || state == CoopAnimationHandler.AnimState.FIRE_DAP_COMBO_P2)
                && new HashSet<>(animations).equals(Set.of("fire_dap_hitp1", "fire_dap_hitp2"));
            case 3 -> !armed && !frozen && !rawDown && state == CoopAnimationHandler.AnimState.NONE && !FirstPersonAnimationTest.isActive()
                && animations.size() == 2 && animations.stream().allMatch(String::isEmpty) && interactionTrackingLosses == 0;
            default -> throw new AssertionError(pendingPhase);
        };
        if (pendingPhase == -1) {
            groundedTicks = matched ? groundedTicks + 1 : 0;
            matched = groundedTicks >= 10;
        }
        if (matched && pendingTicks >= 2 || pendingTicks > 240) {
            if (matched && pendingPhase != -4) {
                boolean forward = client.options.keyUp.isDown();
                client.options.keyUp.setDown(true); client.player.input.tick();
                boolean blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(forward); client.player.input.tick();
                if (blocked != (pendingPhase > 0 && pendingPhase != 3)) throw new AssertionError("Fire-dap movement lock did not recover with the interaction at "
                    + pendingPhase + "; blocked=" + blocked + ", ground=" + client.player.onGround());
            }
            String detail = "state=" + state + ", armed=" + armed + ", frozen=" + frozen + ", firstPerson=" + FirstPersonAnimationTest.isActive()
                + ", pal=" + animations + ", movementChecked=" + (matched && pendingPhase != -4)
                + ", pulsed=" + pulsed + ", key=" + KeyBindingHelper.getBoundKeyOf(ChargedDapClientHandler.getChargedDapKey()).getDisplayName().getString()
                + ", ground=" + client.player.onGround() + ", groundedTicks=" + groundedTicks + ", trackingLosses=" + interactionTrackingLosses
                + ", pos=" + client.player.position() + ", deltaY=" + client.player.getDeltaMovement().y;
            if (!matched) detail += "\n[Fire Dap Failure Records] Client:\n" + FireInputObservations.snapshot();
            if (matched && pendingPhase == 3) System.out.println("[Fire Dap Settled Records]\n" + FireInputObservations.snapshot());
            ClientPlayNetworking.send(new Reply(pendingPhase, matched, detail)); pendingPhase = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Fire dap server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost");
        var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 2) {
            Object qte = ((Map<?, ?>)field(ChargedDapHandler.class, "fireComboQTEs")).get(a.getUUID());
            String observation = qte == null ? "closed" : "pressed=" + value(qte, "pressedA") + "/" + value(qte, "pressedB")
                + ", burned=" + value(qte, "burned") + ", done=" + value(qte, "done");
            if (!lastServerObservation.equals(observation)) {
                lastServerObservation = observation;
                FireInputObservations.record("server-state", observation + ", " + FireInputObservations.serverState(a));
                if (Boolean.getBoolean("coopmoves.fireDapTrace")) System.out.println("[Fire Dap Server Observation] " + observation + "; now=" + System.currentTimeMillis()
                    + (qte == null ? "" : ", opens=" + value(qte, "opensAt") + ", closes=" + value(qte, "closesAt")));
            }
        }
        if (phase == 0) {
            if (MOVING_CHARGE && (ChargedDapHandler.chargeTimeMs() != 250 || ChargedDapHandler.fireDelayMs() != 2000
                    || ChargedDapHandler.fireBuildTimeMs() != 2000 || ChargedDapHandler.minMovementSpeed() != 1.5))
                throw new AssertionError("Moving-fire control requires unchanged default charge/fire clocks and speed threshold");
            int halfLength = MOVING_CHARGE ? 28 : 4;
            for (int x = -halfLength; x <= halfLength; x++) for (int z = -4; z <= 4; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                com.cooptest.PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.CREATIVE);
                player.removeAllEffects();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(0, 0, 0);
                player.connection.teleport(MOVING_CHARGE ? player == a ? -24 : 24 : player == a ? .5 : 1.7, 81, .5, player == a ? -90 : 90, 0);
            }
            expect(server, -4);
        } else if (ack.size() == 2) {
            if (phase == -4) {
                for (var player : List.of(a, b)) player.connection.teleport(MOVING_CHARGE ? player == a ? -24 : 24 : player == a ? .5 : 1.7,
                    81, .5, player == a ? -90 : 90, 0);
                System.out.println("[Fire Dap Input] Both native clients loaded the actual platform before final landing");
                expect(server, -1);
            } else if (phase == -1) {
                System.out.println("[Fire Dap Input] Both native clients observed both nearby players before fire entry");
                if (MOVING_CHARGE) {
                    movingChargeStarted = System.currentTimeMillis();
                    expect(server, -2);
                } else {
                    ChargedDapHandler.startFireDap(a, b, a.position().add(b.position()).scale(.5));
                    expect(server, 1);
                }
            } else if (phase == -2) {
                double distance = a.distanceTo(b);
                if (distance > 2) return;
                float fireA = ChargedDapHandler.getFireLevel(a.getUUID()), fireB = ChargedDapHandler.getFireLevel(b.getUUID());
                if (fireA < .9F || fireB < .9F) throw new AssertionError("Players met before fire readiness: fire=" + fireA + "/" + fireB
                    + ", elapsed=" + (System.currentTimeMillis() - movingChargeStarted) + ", pos=" + a.position() + "/" + b.position()
                    + ", velocity=" + a.getDeltaMovement() + "/" + b.getDeltaMovement());
                if (Math.abs(a.getX()) > 2 || Math.abs(b.getX()) > 2 || System.currentTimeMillis() - movingChargeStarted < 4000)
                    throw new AssertionError("Moving-fire entry did not traverse the actual arena on default clocks");
                System.out.println("[Fire Dap Input] Actual bound-key moving charge built fire=" + fireA + "/" + fireB
                    + "; elapsedMs=" + (System.currentTimeMillis() - movingChargeStarted) + "; distance=" + distance + "; no clocks/velocity seeded");
                expect(server, 1);
            } else if (phase == 1) expect(server, 2);
            else if (phase == 2) {
                if (!((Map<?, ?>)field(ChargedDapHandler.class, "fireComboQTEs")).isEmpty()
                    || ((Map<?, ?>)field(ChargedDapHandler.class, "pendingFireArmImpacts")).isEmpty())
                    throw new AssertionError("Input did not reach the real server combo transition");
                expect(server, 3);
            } else if (phase == 3) {
                for (String name : List.of("fireComboQTEs", "fireDapComboFreezeEnd", "pendingFireArmImpacts", "pendingFireTornadoSpawns"))
                    if (!((Map<?, ?>)field(ChargedDapHandler.class, name)).isEmpty()) throw new AssertionError("Server fire state survived: " + name);
                System.out.println("[Fire Dap Input] PASS: real fire-dap entry, default-clock bound follow-up, combo transition and both-client recovery");
                if (MOVING_CHARGE) System.out.println("[Fire Dap Input] PASS: actual moving charge and natural tier-5 release; no direct fire entry API");
                expect(server, 4);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; ack.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static Object value(Object owner, String name) {
        try { var field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "fire_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "fire_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private FireDapInputAudit() {}
}
