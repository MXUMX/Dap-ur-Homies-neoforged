package com.cooptest.gametest;

import com.cooptest.ClapHandler;
import com.cooptest.GrabInputHandler;
import com.cooptest.ModEffects;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.blackflash.BlackFlashConfig;
import com.cooptest.blackflash.BlackFlashTodo;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.MinecraftTypes;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Actual bound V; native tier/effect clocks, animal motion, ray targeting, and Todo swaps. */
public final class ClapInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static final List<Effect> effects = new ArrayList<>();
    private static final Map<Object, Effect> pendingEffects = new IdentityHashMap<>();
    private static final Map<UUID, Long> lastObservedPress = new java.util.HashMap<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, inputTicks, groundedTicks, seenBits, standId = -1;
    private static boolean listening, sentReady, pulsed, animalFeared, mouseHeld;
    private static Animal animal;
    private static Vec3 animalStart;
    private static ArmorStand stand;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.clapInputAudit"); }
    public static void animalRemoved(Entity entity, Entity.RemovalReason reason) {
        if (enabled() && phase < 4 && entity == animal) new Exception("[Clap Input] Animal removal: " + reason).printStackTrace(System.out);
    }
    public static Boolean rawMouseOverride(int button) {
        if (!enabled()) return null;
        return button == InputConstants.MOUSE_BUTTON_RIGHT && HOST && mouseHeld;
    }
    public static void scheduled(Object handle, ServerPlayer player, boolean sync, int tier, int delay) {
        if (!enabled()) return;
        long pressed = (Long)((Map<?, ?>)field(ClapHandler.class, "lastPressTime")).get(player.getUUID());
        Long previous = lastObservedPress.put(player.getUUID(), pressed);
        long gap = previous == null ? -1 : pressed - previous;
        int expected = previous == null || gap > 600 ? 0 : gap > 200 ? 1 : 2;
        if (tier != expected || delay != (tier == 0 ? 5 : tier == 1 ? 3 : 2)) throw new AssertionError("Wrong native clap tier/delay");
        var effect = new Effect(phase, player.getName().getString(), tier, sync, delay, player.level().getServer().getTickCount(), gap);
        effects.add(effect); pendingEffects.put(handle, effect);
        if (tier == 2 && animal != null) {
            Vec3 velocity = animal.getDeltaMovement(), away = animal.position().subtract(player.position());
            animalFeared |= velocity.y >= .349 && velocity.x * away.x + velocity.z * away.z > .1;
            System.out.println("[Clap Input] Animal impulse: " + velocity + ", position=" + animal.position()
                + ", removed=" + animal.isRemoved() + ", alive=" + animal.isAlive()
                + ", tracked=" + (player.level().getEntity(animal.getUUID()) == animal)
                + ", inFearQuery=" + player.level().getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(15), e -> !e.isRemoved()).contains(animal));
        }
    }
    public static void effectPlayed(Object handle) {
        if (!enabled()) return;
        var effect = pendingEffects.remove(handle);
        if (effect == null || effect.fired) throw new AssertionError("Unowned or repeated clap effect");
        var player = Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayerByName(effect.actor);
        effect.elapsedTicks = player.level().getServer().getTickCount() - effect.createdTick; effect.fired = true;
        if (effect.elapsedTicks < effect.delay - 1 || effect.elapsedTicks > effect.delay) throw new AssertionError("Clap effect delay changed");
        System.out.println("[Clap Input] Effect: " + JSON.toJson(Map.of("phase", effect.phase, "actor", effect.actor,
            "tier", effect.tier, "sync", effect.sync, "delay", effect.delay, "ticks", effect.elapsedTicks, "gapMs", effect.gap)));
    }
    public static void aimed(ServerPlayer player, Entity target) {
        if (!enabled()) return;
        var expected = phase == 14 ? stand : player.level().getServer().getPlayerList().getPlayerByName("AuditGuest");
        System.out.println("[Clap Input] Aim: " + JSON.toJson(Map.of("phase", phase, "targetId", target == null ? -1 : target.getId(), "expectedId", expected == null ? -1 : expected.getId())));
        if (target != expected) throw new AssertionError("Native Todo ray did not select the prepared target");
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            context.client().getFramerateLimitTracker().onInputReceived();
            if (packet.phase == 18) {
                key().setDown(false); mouseHeld = false;
                System.out.println("[Clap Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else { pending = packet.phase; mouseHeld = pending >= 10 && pending <= 15; standId = packet.standId; pendingTicks = 0; inputTicks = 0; seenBits = 0; groundedTicks = 0; pulsed = false; }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Clap client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Clap Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.START_CLIENT_TICK.register(ClapInputAudit::input);
        ClientTickEvents.END_CLIENT_TICK.register(ClapInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(ClapInputAudit::server);
    }
    private static void input(Minecraft client) {
        if (client.player == null || pending <= 0) return;
        inputTicks++;
        if (HOST && List.of(7, 8, 10, 11, 13, 14).contains(pending)) {
            client.player.setYRot(pending == 10 || pending == 11 ? 90 : -90);
            client.player.setXRot(0);
        }
        boolean actor = HOST || pending == 5;
        boolean action = List.of(1, 3, 5, 8, 11, 14).contains(pending);
        boolean down = actor && action && (inputTicks == 1 || pending == 3 && (inputTicks == 7 || inputTicks == 9));
        key().setDown(down);
        if (down) { pulsed = true; client.getFramerateLimitTracker().onInputReceived(); }
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 2400) throw new AssertionError("Clap client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Clap Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var a = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var b = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (a == null || b == null) return;
        var state = CoopAnimationHandler.getAnimState(a.getUUID());
        String clip = StrongSlapInputNetworkAudit.animation(client, a.getUUID()), other = StrongSlapInputNetworkAudit.animation(client, b.getUUID());
        if (pending == 3) seenBits |= clip.equals("clap") ? 1 : clip.equals("clapspam") ? 2 : clip.equals("clap_strong") ? 4 : 0;
        boolean fp = FirstPersonAnimationTest.isActive(), idle = state == CoopAnimationHandler.AnimState.NONE && clip.isEmpty() && other.isEmpty() && !fp;
        var dummy = standId >= 0 ? client.level.getEntity(standId) : null;
        boolean original = Math.abs(a.getX() - .5) < .15 && Math.abs(b.getX() - 4.5) < .15;
        boolean directSwap = Math.abs(a.getX() - 4.5) < .15 && Math.abs(b.getX() - .5) < .15;
        boolean targetedSwap = Math.abs(a.getX() - 4.5) < .15 && Math.abs(b.getX() - 8.5) < .15 && dummy != null && Math.abs(dummy.getX() - .5) < .15;
        boolean active = state == CoopAnimationHandler.AnimState.CLAP && clip.equals("clap") && fp == (HOST || pending == 5);
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> original && a.onGround() && b.onGround() && idle && Math.abs(a.getY() - 81) < .1;
            case 1 -> active && (!HOST || pulsed && inputTicks >= 2);
            case 2, 4, 6, 9, 12 -> idle && pendingTicks >= 12;
            case 3 -> seenBits == 7 && state == CoopAnimationHandler.AnimState.CLAP_STRONG && clip.equals("clap_strong") && fp == HOST && (!HOST || inputTicks >= 10);
            case 5 -> active && other.equals("clap") && CoopAnimationHandler.getAnimState(b.getUUID()) == CoopAnimationHandler.AnimState.CLAP && pulsed && inputTicks >= 2;
            case 7 -> original && idle && (!HOST || a.hasEffect(ModEffects.TODO) && Math.abs(a.getYRot() + 90) < .1) && pendingTicks >= 3;
            case 8 -> directSwap && active && (!HOST || pulsed && inputTicks >= 2);
            case 10 -> directSwap && idle && dummy != null && Math.abs(dummy.getX() - 8.5) < .15 && (!HOST || Math.abs(a.getYRot() - 90) < .1) && pendingTicks >= 3;
            case 11 -> directSwap && active && (!HOST || pulsed && inputTicks >= 2);
            case 13 -> directSwap && idle && dummy != null && Math.abs(dummy.getX() - 8.5) < .15 && (!HOST || Math.abs(a.getYRot() + 90) < .1) && pendingTicks >= 3;
            case 14 -> targetedSwap && active && (!HOST || pulsed && inputTicks >= 2);
            case 15 -> targetedSwap && idle && pendingTicks >= 12;
            case 16 -> targetedSwap && idle && pendingTicks >= 3;
            case 17 -> targetedSwap && idle && (!HOST || !a.hasEffect(ModEffects.TODO)) && pendingTicks >= 3;
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched || pendingTicks > 220) {
            String detail = "state=" + state + ", pal=[" + clip + ", " + other + "], firstPerson=" + fp + ", seenBits=" + seenBits
                + ", pulsed=" + pulsed + ", rmb=" + rawMouseOverride(InputConstants.MOUSE_BUTTON_RIGHT)
                + ", host=" + a.position() + ", guest=" + b.position() + ", stand=" + (dummy == null ? "none" : dummy.position()) + ", yaw=" + a.getYRot();
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 2400) throw new AssertionError("Clap server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 0) {
            if (!BlackFlashConfig.get().slideRequiresYeetedPlayer) throw new AssertionError("Clap fixture requires the default grounded Todo behavior");
            for (int x = -5; x <= 12; x++) for (int z = -8; z <= 8; z++) {
                a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int y = 81; y <= 85; y++) a.level().setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.CREATIVE); player.removeAllEffects(); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); player.connection.teleport(player == a ? .5 : 4.5, 81, .5, -90, 0);
            }
            expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> { a.connection.teleport(.5, 81, .5, -90, 0); b.connection.teleport(4.5, 81, .5, -90, 0); expect(server, -1); }
                case -1, 1, 3, 5, 7, 8, 10, 11, 13, 14, 16 -> {
                    if (phase == 10 && !held().contains(a.getUUID())) return;
                    if (phase == 11 && targets().get(a.getUUID()) != b) throw new AssertionError("Todo did not store the ray-selected player");
                    if (phase == 14 && targets().containsKey(a.getUUID())) throw new AssertionError("Todo did not consume the stored target");
                    if (phase == 16) {
                        if (held().contains(a.getUUID())) return;
                        a.removeEffect(ModEffects.TODO);
                    }
                    expect(server, phase == -1 ? 1 : phase + 1);
                }
                case 2, 4, 6, 9, 12 -> {
                    if (!pendingEffects.isEmpty() || effects.stream().anyMatch(e -> !e.fired) || !quiet(a)) return;
                    if (phase == 2) {
                        animal = MinecraftTypes.COW.create(a.level(), EntitySpawnReason.COMMAND);
                        if (animal == null) throw new AssertionError("Could not create native clap animal");
                        animal.setPos(.5, 81, 3.5);
                        if (!a.level().addFreshEntity(animal)) throw new AssertionError("Could not add native clap animal");
                        animalStart = animal.position();
                    }
                    if (phase == 4) {
                        double displacement = animal.position().distanceTo(animalStart);
                        System.out.println("[Clap Input] Animal displacement: " + displacement + ", feared=" + animalFeared + ", alive=" + animal.isAlive());
                        if (!animalFeared || displacement < .5 || !animal.isAlive()) throw new AssertionError("Strong clap did not frighten/move the native animal");
                        animal.discard(); animal = null;
                    }
                    if (phase == 6 && effects.stream().filter(e -> e.phase == 5 && e.sync).count() < 1) throw new AssertionError("Actual two-player V did not select synchronized effects");
                    if (phase == 6) a.addEffect(new MobEffectInstance(ModEffects.TODO, 1200));
                    if (phase == 9) {
                        a.connection.teleport(a.getX(), a.getY(), a.getZ(), 90, 0);
                        stand = new ArmorStand(MinecraftTypes.ARMOR_STAND, a.level()); stand.setPos(8.5, 81, .5); stand.setNoGravity(true); a.level().addFreshEntity(stand);
                    }
                    if (phase == 12) a.connection.teleport(a.getX(), a.getY(), a.getZ(), -90, 0);
                    expect(server, phase + 1);
                }
                case 15 -> expect(server, 16);
                case 17 -> {
                    if (effects.size() != 9 || !pendingEffects.isEmpty() || effects.stream().anyMatch(e -> !e.fired)
                        || !((List<?>)field(ClapHandler.class, "scheduled")).isEmpty() || !held().isEmpty() || !targets().isEmpty()) throw new AssertionError("Clap/Todo retained work or had the wrong native request count");
                    if (!((Map<?, ?>)field(BlackFlashTodo.class, "SLIDES")).isEmpty()) throw new AssertionError("Grounded Todo unexpectedly entered the airborne slide");
                    if (Math.abs(a.getX() - 4.5) > .15 || Math.abs(b.getX() - 8.5) > .15 || Math.abs(stand.getX() - .5) > .15) throw new AssertionError("Targeted Todo did not exchange the selected entity positions");
                    System.out.println("[Clap Input] PASS: native V normal/medium/fast tiers, synchronized effects, animal fear, grounded Todo swap, RMB two-target swap and recovery; effects=" + effects.size());
                    expect(server, 18);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static boolean quiet(ServerPlayer player) {
        Long last = (Long)((Map<?, ?>)field(ClapHandler.class, "lastPressTime")).get(player.getUUID());
        return last == null || System.currentTimeMillis() - last > 650;
    }
    private static Set<?> held() { return (Set<?>)field(ClapHandler.class, "rightClickHeld"); }
    private static Map<?, ?> targets() { return (Map<?, ?>)field(ClapHandler.class, "firstTarget"); }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next, stand == null ? -1 : stand.getId()));
    }
    private static KeyMapping key() { return (KeyMapping)field(GrabInputHandler.class, "shieldKey"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static final class Effect {
        final int phase, tier, delay, createdTick;
        final String actor;
        final boolean sync;
        final long gap;
        boolean fired;
        int elapsedTicks;
        Effect(int phase, String actor, int tier, boolean sync, int delay, int createdTick, long gap) {
            this.phase = phase; this.actor = actor; this.tier = tier; this.sync = sync; this.delay = delay; this.createdTick = createdTick; this.gap = gap;
        }
    }
    public record Request(int phase, int standId) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "clap_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeVarInt(p.standId); }, b -> new Request(b.readVarInt(), b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "clap_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private ClapInputAudit() {}
}
