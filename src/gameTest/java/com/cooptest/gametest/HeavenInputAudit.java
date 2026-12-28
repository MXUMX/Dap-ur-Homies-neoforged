package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HeavenWhiteOverlay;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Native moving charge/readiness/entry and full cutscene clocks; terrain and Speed effect are fixtures. */
public final class HeavenInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final double INITIAL_MASTER = Boolean.getBoolean("coopmoves.heavenMuted") ? 0 : .375;
    private static final Set<UUID> ready = new HashSet<>(), ack = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, steadyTicks, heavenTicks, starts;
    private static long previousTick, startedAt, clientHeavenAt;
    private static boolean listening, sentReady, stopped, sawReady, returned, speedEnded;
    private static double maxSpeedA, maxSpeedB;
    private static String last = "";
    private static final Gson JSON = new Gson();
    private record Entry(long fireAgeA, long fireAgeB, double maxSpeedA, double maxSpeedB, Vec3 midpoint, float healthA, float healthB) {}
    private record Return(long elapsedMs, Vec3 firstPosition, Vec3 secondPosition, boolean firstFeetAir, boolean secondFeetAir,
                          boolean firstSupported, boolean secondSupported, boolean firstMayfly, boolean secondMayfly,
                          boolean firstFlying, boolean secondFlying, float firstHealth, float secondHealth) {}

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.heavenInputAudit"); }
    private static Object field(Class<?> type, String name) {
        try { var f = type.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static void beforeHeaven(ServerPlayer a, ServerPlayer b, Vec3 midpoint) {
        if (!enabled()) return;
        startedAt = System.currentTimeMillis(); starts++;
        var readyPlayers = (Set<?>)field(ChargedDapHandler.class, "heavenReady");
        var fireMaxed = (Map<?, ?>)field(ChargedDapHandler.class, "fireMaxedStartTime");
        long ageA = startedAt - ((Number)fireMaxed.getOrDefault(a.getUUID(), null)).longValue();
        long ageB = startedAt - ((Number)fireMaxed.getOrDefault(b.getUUID(), null)).longValue();
        if (starts != 1 || !readyPlayers.containsAll(List.of(a.getUUID(), b.getUUID())) || ageA < 5000 || ageB < 5000
            || ChargedDapHandler.getFireLevel(a.getUUID()) < .9 || ChargedDapHandler.getFireLevel(b.getUUID()) < .9
            || Math.min(maxSpeedA, maxSpeedB) < 10) throw new AssertionError("Heaven entry skipped native charge/fire/readiness/speed gates");
        System.out.println("[Heaven Input] Native entry: maxFireAgeMs=" + ageA + "/" + ageB + ", maxSpeed=" + maxSpeedA + "/" + maxSpeedB
            + ", midpoint=" + midpoint + ", health=" + a.getHealth() + "/" + b.getHealth());
        System.out.println("[Heaven Input] Entry data: " + JSON.toJson(new Entry(ageA, ageB, maxSpeedA, maxSpeedB, midpoint, a.getHealth(), b.getHealth())));
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            var client = context.client(); client.getFramerateLimitTracker().onInputReceived();
            if (p.phase == 5) {
                ChargedDapClientHandler.getChargedDapKey().setDown(false); client.options.keyUp.setDown(false);
                System.out.println("[Heaven Input] COMPLETE on " + (HOST ? "host" : "guest")); client.stop();
            } else {
                pending = p.phase; pendingTicks = 0;
                if (pending == 1) ChargedDapClientHandler.getChargedDapKey().setDown(true);
                if (pending == 2) client.options.keyUp.setDown(true);
                if (pending == 3) {
                    client.options.keyUp.setDown(false); ChargedDapClientHandler.getChargedDapKey().setDown(false);
                }
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Heaven client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) {
                ack.add(context.player().getUUID());
                System.out.println("[Heaven Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(HeavenInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(HeavenInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        long now = System.currentTimeMillis(), gap = previousTick == 0 ? 0 : now - previousTick; previousTick = now;
        if (++clientTicks > 3600) throw new AssertionError("Heaven client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true; client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Heaven Input] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) {
            sentReady = true; client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(INITIAL_MASTER);
            client.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(.25);
            ClientPlayNetworking.send(new Reply(0, true, "ready"));
        }
        if (pending == 0) return;
        pendingTicks++;
        var partner = client.level.players().stream().filter(p -> p != client.player && Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())).findFirst().orElse(null);
        var actors = client.level.players().stream().filter(p -> Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())).toList();
        var clips = actors.stream().map(p -> StrongSlapInputNetworkAudit.animation(client, p.getUUID())).toList();
        var states = actors.stream().map(p -> CoopAnimationHandler.getAnimState(p.getUUID())).toList();
        boolean heavenReady = (boolean)field(ChargedDapClientHandler.class, "isHeavenReady"); sawReady |= heavenReady;
        if (pending == 2 && !stopped && partner != null && client.player.distanceTo(partner) <= 2.7) {
            client.options.keyUp.setDown(false); stopped = true;
        }
        boolean heaven = actors.size() == 2 && actors.stream().allMatch(p -> p.getY() > 490)
            && clips.stream().allMatch("heaven_dap"::equals) && states.stream().allMatch(s -> s == CoopAnimationHandler.AnimState.HEAVEN_DAP);
        if (heaven) { heavenTicks++; if (clientHeavenAt == 0) clientHeavenAt = now; }
        double master = client.options.getSoundSourceOptionInstance(SoundSource.MASTER).get(), music = client.options.getSoundSourceOptionInstance(SoundSource.MUSIC).get();
        boolean overlay = HeavenWhiteOverlay.isActive();
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(HOST ? -160 : 160, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> client.player.onGround() && Math.abs(client.player.getY() - 81) < .1
                && StrongSlapInputNetworkAudit.animation(client, client.player.getUUID()).isEmpty()
                && !client.player.getAbilities().mayfly && !client.player.getAbilities().flying;
            case 1 -> ChargedDapClientHandler.isLocalPlayerCharging() && ChargedDapClientHandler.getLocalChargePercent() >= 1
                && StrongSlapInputNetworkAudit.animation(client, client.player.getUUID()).equals("dap_charge_idle");
            case 2 -> stopped && heavenReady && ChargedDapClientHandler.getFireLevel() >= .99 && partner != null && client.player.distanceTo(partner) <= 2.4
                && client.player.getDeltaMovement().horizontalDistance() <= .03;
            case 3 -> heaven && heavenTicks >= 4 && overlay && master == 0 && client.player.getAbilities().mayfly
                && client.player.getAbilities().flying && FirstPersonAnimationTest.isActive();
            case 4 -> clientHeavenAt != 0 && now - clientHeavenAt >= 20000 && actors.size() == 2 && actors.stream().allMatch(p -> p.getY() < 90)
                && clips.stream().allMatch(String::isEmpty) && states.stream().allMatch(s -> s == CoopAnimationHandler.AnimState.NONE)
                && !client.player.getAbilities().mayfly && !client.player.getAbilities().flying && !FirstPersonAnimationTest.isActive()
                && !ChargedDapClientHandler.isLocalPlayerCharging() && !overlay && Math.abs(master - INITIAL_MASTER) < .000001 && Math.abs(music - .25) < .000001
                && actors.stream().allMatch(p -> p.getHealth() == 20);
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (pending == 1) { steadyTicks = matched && gap >= 20 && gap <= 100 ? steadyTicks + 1 : 0; matched = steadyTicks >= 20; }
        String detail = "pal=" + clips + ", states=" + states + ", ready=" + heavenReady + ", sawReady=" + sawReady + ", stopped=" + stopped
            + ", heavenTicks=" + heavenTicks + ", overlay=" + overlay + ", overlayPhase=" + HeavenWhiteOverlay.getCurrentPhase()
            + ", master=" + master + ", music=" + music + ", mayfly=" + client.player.getAbilities().mayfly + ", flying=" + client.player.getAbilities().flying
            + ", firstPerson=" + FirstPersonAnimationTest.isActive() + ", position=" + client.player.position() + ", health=" + client.player.getHealth()
            + ", horizontalMotion=" + client.player.getDeltaMovement().horizontalDistance()
            + ", groundedTicks=" + groundedTicks + ", steadyTicks=" + steadyTicks + ", elapsedHeavenMs=" + (clientHeavenAt == 0 ? -1 : now - clientHeavenAt);
        String observation = "phase=" + pending + ", ready=" + heavenReady + ", overlay=" + overlay + ", overlayPhase=" + HeavenWhiteOverlay.getCurrentPhase()
            + ", master=" + master + ", pal=" + clips + ", mayfly=" + client.player.getAbilities().mayfly;
        if (!last.equals(observation)) { last = observation; System.out.println("[Heaven Input] Client: " + observation); }
        if (matched && pendingTicks >= 2 || pendingTicks > (pending == 4 ? 700 : 500)) {
            boolean movementChecked = matched && pending == 4;
            if (movementChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick(); if (blocked) throw new AssertionError("Heaven retained movement lock");
            }
            ClientPlayNetworking.send(new Reply(pending, matched, detail + ", movementChecked=" + movementChecked)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 3600) throw new AssertionError("Heaven server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 2) {
            maxSpeedA = Math.max(maxSpeedA, a.getKnownMovement().horizontalDistance() * 20);
            maxSpeedB = Math.max(maxSpeedB, b.getKnownMovement().horizontalDistance() * 20);
            if (!speedEnded && a.distanceTo(b) <= 10) {
                speedEnded = true; a.removeEffect(MobEffects.SPEED); b.removeEffect(MobEffects.SPEED);
                System.out.println("[Heaven Input] Speed fixture ended: distance=" + a.distanceTo(b) + ", position=" + a.position() + "/" + b.position());
            }
        }
        var sessions = (Map<?, ?>)field(ChargedDapHandler.class, "heavenPlayers");
        if (startedAt != 0 && !returned && sessions.isEmpty()) {
            returned = true;
            System.out.println("[Heaven Input] Return: elapsedMs=" + (System.currentTimeMillis() - startedAt) + ", position=" + a.position() + "/" + b.position()
                + ", feetBlock=" + a.level().getBlockState(a.blockPosition()) + "/" + b.level().getBlockState(b.blockPosition())
                + ", flying=" + a.getAbilities().flying + "/" + b.getAbilities().flying + ", mayfly=" + a.getAbilities().mayfly + "/" + b.getAbilities().mayfly
                + ", health=" + a.getHealth() + "/" + b.getHealth());
            System.out.println("[Heaven Input] Return data: " + JSON.toJson(new Return(System.currentTimeMillis() - startedAt, a.position(), b.position(),
                a.level().getBlockState(a.blockPosition()).isAir(), b.level().getBlockState(b.blockPosition()).isAir(),
                a.level().getBlockState(a.blockPosition().below()).is(Blocks.GRASS_BLOCK), b.level().getBlockState(b.blockPosition().below()).is(Blocks.GRASS_BLOCK),
                a.getAbilities().mayfly, b.getAbilities().mayfly, a.getAbilities().flying, b.getAbilities().flying, a.getHealth(), b.getHealth())));
        }
        if (phase == 0) {
            if (ChargedDapHandler.heavenRecMode || ChargedDapHandler.heavenReadyTimeMs() != 5000 || ChargedDapHandler.heavenMinSpeed() != 10
                || ChargedDapHandler.fireDelayMs() != 2000 || ChargedDapHandler.fireBuildTimeMs() != 2000 || !CoopMovesConfig.get().noGriefMode)
                throw new AssertionError("Heaven requires normal charge/readiness gates and the no-grief fixture");
            for (int x = -165; x <= 165; x++) for (int z = -4; z <= 4; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var p : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(p, false);
                p.getAbilities().flying = false; p.onUpdateAbilities(); p.removeAllEffects(); p.getInventory().clearContent();
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) p.setItemSlot(slot, ItemStack.EMPTY);
                p.setHealth(20); p.setAbsorptionAmount(0); p.getFoodData().setFoodLevel(6); p.getFoodData().setSaturation(0);
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 2400, 8)); p.setDeltaMovement(0, 0, 0);
            }
            position(a, b); expect(server, -2);
        } else if (ack.size() == 2) {
            switch (phase) {
                case -2 -> { position(a, b); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> expect(server, 2);
                case 2 -> {
                    if (!((Set<?>)field(ChargedDapHandler.class, "heavenReady")).containsAll(List.of(a.getUUID(), b.getUUID())))
                        throw new AssertionError("Heaven readiness did not reach the server");
                    System.out.println("[Heaven Input] Approach: distance=" + a.distanceTo(b) + ", maxSpeed=" + maxSpeedA + "/" + maxSpeedB);
                    expect(server, 3);
                }
                case 3 -> {
                    if (starts != 1 || sessions.size() != 2 || Math.min(a.getY(), b.getY()) < 490) throw new AssertionError("Native Heaven did not retain both participants at altitude");
                    expect(server, 4);
                }
                case 4 -> {
                    if (!sessions.isEmpty() || !returned || a.getAbilities().mayfly || b.getAbilities().mayfly
                        || a.getAbilities().flying || b.getAbilities().flying || a.getHealth() != 20 || b.getHealth() != 20)
                        throw new AssertionError("Heaven left its server session/flight behind or damaged a returned player");
                    System.out.println("[Heaven Input] PASS: natural charge/readiness/speed, paired Heaven PAL/flight, full return/overlay/volume/control recovery");
                    expect(server, 5);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void position(ServerPlayer a, ServerPlayer b) {
        a.connection.teleport(-160, 81, .5, -90, 0); b.connection.teleport(160, 81, .5, 90, 0);
    }
    public static void observeRelease(ServerPlayer player) {
        if (!enabled()) return;
        var partner = player.level().players().stream().filter(p -> p != player).findFirst().orElse(null);
        System.out.println("[Heaven Input] Native release: player=" + player.getName().getString() + ", now=" + System.currentTimeMillis()
            + ", position=" + player.position() + ", yaw=" + player.getYRot() + ", charge=" + ChargedDapHandler.getChargePercent(player.getUUID())
            + ", fire=" + ChargedDapHandler.getFireLevel(player.getUUID()) + ", partner=" + (partner == null ? "missing" : partner.position())
            + ", waiting=" + ChargedDapHandler.waitingForPartner);
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; ack.clear(); for (var p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "heaven_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "heaven_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); },
            b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private HeavenInputAudit() {}
}
