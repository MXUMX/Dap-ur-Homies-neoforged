package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.MahitoItems;
import com.cooptest.MahitoTrollHandler;
import com.cooptest.ModEffects;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.MahitoClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.platform.ServerLivingEntityEvents;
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
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Native consumable use and bound G; no curse, charge or animation clocks are seeded. */
public final class MahitoInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MILK = Boolean.getBoolean("coopmoves.mahitoMilkAudit");
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, matchingTicks, potionUses, milkUses, nativeDaps, starts, kills, deaths;
    private static int gStarts, gReleases, originalGuestId;
    private static ServerPlayer originalGuest;
    private static volatile boolean audioReady;
    private static volatile String audioFailure = "";
    private static boolean listening, sentReady, pulsed, gDown, switched;
    private static long releaseAt, nativeDapAt, startAt, killAt, clientCurseAt, visualLostAt;
    private static int curseSamples;
    private static String lastUseView = "";
    private static UUID guestId;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.mahitoInputAudit"); }
    private static void record(String kind, Object value) { System.out.println("[Mahito Input] " + kind + ": " + new Gson().toJson(value)); }
    public static void audioLoaded(Identifier resource, boolean loaded, Throwable failure) {
        if (!enabled()) return;
        while (failure != null && failure.getCause() != null) failure = failure.getCause();
        audioFailure = failure == null ? "" : failure.toString(); audioReady = loaded;
        record("Audio", Map.of("resource", resource.toString(), "loaded", loaded, "failure", audioFailure));
    }
    public static void serverSent(ServerPlayer recipient, CustomPacketPayload packet) {
        if (!enabled() || starts == 0 || guestId == null || !(packet instanceof PoseNetworking.AnimStateSyncPayload animation)
                || !animation.playerId().equals(guestId)) return;
        record("Animation send", Map.of("recipient", recipient.getName().getString(), "ordinal", animation.animStateOrdinal(),
            "elapsed", System.currentTimeMillis() - nativeDapAt, "mapped", MahitoTrollHandler.isBeingTrolled(guestId),
            "callers", StackWalker.getInstance().walk(frames -> frames.skip(2).limit(5).map(frame -> frame.getClassName() + "." + frame.getMethodName()).toList())));
    }
    public static Boolean rawKeyOverride(int code) {
        var key = ChargedDapClientHandler.getChargedDapKey();
        return enabled() && key != null && code == KeyBindingHelper.getBoundKeyOf(key).getValue() ? gDown : null;
    }
    public static void sent(CustomPacketPayload packet) {
        if (!enabled()) return;
        if (packet instanceof ChargedDapHandler.ChargeStartPayload) { gStarts++; record("G", Map.of("edge", "press", "phase", pending)); }
        if (packet instanceof ChargedDapHandler.ChargeReleasePayload) { gReleases++; record("G", Map.of("edge", "release", "phase", pending)); }
    }
    public static void useBoundary(LivingEntity entity, boolean after) {
        if (!enabled() || !(entity instanceof ServerPlayer player) || !player.getName().getString().equals("AuditHost")) return;
        if (!after) record("Use before", Map.of("item", BuiltInRegistries.ITEM.getKey(player.getUseItem().getItem()).toString(),
            "remaining", player.getUseItemRemainingTicks(), "hasMahito", player.hasEffect(ModEffects.MAHITO)));
        else {
            if (phase == 1 || phase == 2) potionUses++; else if (phase == 21 || phase == 22) milkUses++;
            record("Use after", Map.of("phase", phase, "item", BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString(),
                "hasMahito", player.hasEffect(ModEffects.MAHITO), "duration", player.hasEffect(ModEffects.MAHITO) ? player.getEffect(ModEffects.MAHITO).getDuration() : 0));
        }
    }
    public static void dapBoundary(ServerPlayer a, ServerPlayer b, boolean after) {
        if (!enabled() || !Set.of(a.getName().getString(), b.getName().getString()).equals(Set.of("AuditHost", "AuditGuest"))) return;
        if (!after) { nativeDaps++; nativeDapAt = System.currentTimeMillis(); }
        record(after ? "Dap after" : "Dap before", Map.of("a", a.getName().getString(), "b", b.getName().getString(),
            "aEffect", a.hasEffect(ModEffects.MAHITO), "bEffect", b.hasEffect(ModEffects.MAHITO),
            "aCurse", MahitoTrollHandler.isBeingTrolled(a.getUUID()), "bCurse", MahitoTrollHandler.isBeingTrolled(b.getUUID())));
    }
    public static void curseBoundary(ServerPlayer player, boolean lethal) {
        if (!enabled() || !player.getName().getString().equals("AuditGuest")) return;
        long now = System.currentTimeMillis();
        if (lethal) { kills++; killAt = now; } else { starts++; startAt = now; }
        record(lethal ? "Kill" : "Start", Map.of("elapsed", now - nativeDapAt, "mapped", MahitoTrollHandler.isBeingTrolled(player.getUUID()),
            "health", player.getHealth(), "position", player.position().toString()));
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.phase == 7) {
                release(context.client());
                System.out.println("[Mahito Input] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = 0; matchingTicks = 0; pulsed = false; switched = false;
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Mahito client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Mahito Input] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (HOST && guestId != null && entity.getUUID().equals(guestId)) {
                deaths++; record("Death", Map.of("elapsed", System.currentTimeMillis() - nativeDapAt, "source", source.getMsgId()));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(MahitoInputAudit::client);
        if (HOST) ServerLifecycleEvents.SERVER_STARTED.register(server -> ServerTickEvents.END_SERVER_TICK.register(MahitoInputAudit::server));
    }
    private static void release(Minecraft client) {
        client.options.keyUse.setDown(false); ChargedDapClientHandler.getChargedDapKey().setDown(false); gDown = false; releaseAt = 0;
    }
    private static void select(Minecraft client, int slot) {
        client.player.getInventory().setSelectedSlot(slot); client.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
        record("Select", Map.of("slot", slot, "phase", pending));
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 3000) throw new AssertionError("Mahito client timed out at " + pending);
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Mahito Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (releaseAt != 0 && System.currentTimeMillis() >= releaseAt) release(client);
        if (pending == 0) return;
        pendingTicks++;
        if (pending == 4 && !MILK && !audioFailure.isEmpty()) throw new AssertionError("Mahito sound failed to decode: " + audioFailure);
        if (HOST && !pulsed && (pending == 1 || pending == 21)) {
            client.options.keyUse.setDown(true); client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND); pulsed = true;
            record("Native use", Map.of("phase", pending, "item", client.player.getMainHandItem().toString()));
        }
        if (HOST && !switched && pending == 20) { select(client, 2); switched = true; }
        if (HOST && !switched && (pending == 2 && client.player.hasEffect(ModEffects.MAHITO)
                || pending == 22 && !client.player.hasEffect(ModEffects.MAHITO) && !client.player.isUsingItem())) {
            client.options.keyUse.setDown(false); select(client, 1); switched = true;
        }
        if (!pulsed && pending == 3) {
            gDown = true; ChargedDapClientHandler.getChargedDapKey().setDown(true);
            pulsed = true; releaseAt = System.currentTimeMillis() + 350;
        }
        if (!HOST && !pulsed && pending == 6 && client.player.isDeadOrDying()) {
            client.player.respawn(); ClientAccess.setScreen(client, null); pulsed = true; record("Respawn", Map.of("requested", true));
        }
        var actors = client.level.players().stream().filter(p -> Set.of("AuditHost", "AuditGuest").contains(p.getName().getString())).toList();
        var a = actors.stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var b = actors.stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (a != null && pending >= 20 && pending <= 22) {
            String view = pending + ":" + a.getMainHandItem() + ":" + a.isUsingItem() + ":" + a.getUseItem();
            if (!view.equals(lastUseView)) {
                lastUseView = view; record("Use view", Map.of("phase", pending, "held", a.getMainHandItem().toString(),
                    "using", a.isUsingItem(), "active", a.getUseItem().toString()));
            }
        }
        var clips = actors.stream().map(p -> StrongSlapInputNetworkAudit.animation(client, p.getUUID())).toList();
        boolean cursed = b != null && MahitoClientHandler.isBeingMahitod(b.getUUID());
        boolean victimDead = b != null && (b.isDeadOrDying() || b.deathTime > 0 || b.getPose() == net.minecraft.world.entity.Pose.DYING);
        boolean curseVisual = b != null && cursed && StrongSlapInputNetworkAudit.animation(client, b.getUUID()).equals("mahito");
        long now = System.currentTimeMillis();
        if (!MILK && (pending == 4 || pending == 5) && curseVisual && !victimDead) {
            if (clientCurseAt == 0) clientCurseAt = now;
            curseSamples++; visualLostAt = 0;
        }
        if (!MILK && pending == 5 && !victimDead && !curseVisual) {
            if (visualLostAt == 0) {
                visualLostAt = now;
                record("Visual lost", Map.of("cursed", cursed, "pal", clips, "sinceFirstVisual", now - clientCurseAt,
                    "victimHealth", b == null ? -1 : b.getHealth(), "victimDead", victimDead));
            }
            if (now - visualLostAt > 250) throw new AssertionError("Mahito visual retired before native death; cursed=" + cursed + ", pal=" + clips);
        }
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> actors.size() == 2 && client.player.onGround() && client.player.getHealth() == 20 && !client.player.hasEffect(ModEffects.MAHITO)
                && clips.stream().allMatch(String::isEmpty);
            case 1 -> a != null && a.isUsingItem() && a.getUseItem().is(Items.POTION);
            case 2 -> a != null && !a.isUsingItem() && a.getMainHandItem().isEmpty() && (!HOST || switched && client.player.hasEffect(ModEffects.MAHITO));
            case 20 -> a != null && !a.isUsingItem() && a.getMainHandItem().is(Items.MILK_BUCKET) && (!HOST || switched);
            case 21 -> a != null && a.isUsingItem() && a.getUseItem().is(Items.MILK_BUCKET);
            case 22 -> a != null && !a.isUsingItem() && a.getMainHandItem().isEmpty() && (!HOST || switched && !client.player.hasEffect(ModEffects.MAHITO));
            case 3 -> pulsed && releaseAt == 0 && gStarts == 1 && gReleases == 1 && !client.player.hasEffect(ModEffects.MAHITO);
            case 4 -> MILK ? !cursed && clips.size() == 2 && clips.stream().allMatch(String::isEmpty)
                : b != null && cursed && audioReady && StrongSlapInputNetworkAudit.animation(client, b.getUUID()).equals("mahito") && b.getY() > 81.1
                    && (HOST || client.player.hasEffect(MobEffects.LEVITATION));
            case 5 -> HOST ? client.player.isAlive() && !cursed && victimDead
                : client.player.isDeadOrDying() && ClientAccess.screen(client) instanceof DeathScreen && !cursed;
            case 6 -> actors.size() == 2 && client.player.isAlive() && client.player.onGround() && ClientAccess.screen(client) == null
                && client.player.getHealth() == 20 && !cursed && clips.stream().allMatch(String::isEmpty) && !FirstPersonAnimationTest.isActive();
            default -> throw new AssertionError(pending);
        };
        matchingTicks = matched ? matchingTicks + 1 : 0;
        if (matchingTicks >= 4 || pendingTicks > 500) {
            boolean inputChecked = matched && pending == 6;
            if (inputChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean moves = client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick(); if (!moves) throw new AssertionError("Mahito recovery froze movement");
            }
            String detail = "milk=" + MILK + ", pal=" + clips + ", cursed=" + cursed + ", effect=" + client.player.hasEffect(ModEffects.MAHITO)
                + ", health=" + client.player.getHealth() + ", alive=" + client.player.isAlive() + ", using=" + client.player.isUsingItem()
                + ", ground=" + client.player.onGround() + ", position=" + client.player.position() + ", observedTicks=" + matchingTicks
                + ", inputChecked=" + inputChecked + ", starts=" + gStarts + ", releases=" + gReleases + ", audioReady=" + audioReady
                + ", curseSamples=" + curseSamples + ", visualMs=" + (clientCurseAt == 0 ? 0 : now - clientCurseAt);
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 3000) throw new AssertionError("Mahito server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditHost"); var b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (phase == 0) {
            for (int x = -16; x <= 32; x++) for (int z = -8; z <= 8; z++) a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(player, false);
                player.removeAllEffects(); player.setHealth(20); player.getFoodData().setFoodLevel(16); player.getFoodData().setSaturation(0);
                player.getInventory().clearContent(); player.getInventory().setSelectedSlot(0);
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) player.setItemSlot(slot, ItemStack.EMPTY);
                player.setDeltaMovement(0, 0, 0); player.connection.teleport(player == a ? .5 : 1.9, 81, .5, player == a ? -90 : 90, 0);
            }
            a.setItemInHand(InteractionHand.MAIN_HAND, MahitoItems.createMahitoPotion());
            if (MILK) a.getInventory().setItem(2, new ItemStack(Items.MILK_BUCKET));
            guestId = b.getUUID(); originalGuestId = b.getId(); originalGuest = b;
            try { server.getCommands().getDispatcher().execute("spawnpoint AuditGuest 8 81 0", server.createCommandSourceStack()); }
            catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) { throw new IllegalStateException(exception); }
            expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> {
                    for (var player : List.of(a, b)) player.connection.teleport(player == a ? .5 : 1.9, 81, .5, player == a ? -90 : 90, 0);
                    expect(server, -1);
                }
                case -1 -> expect(server, 1);
                case 1 -> expect(server, 2);
                case 2 -> {
                    if (potionUses != 1 || !a.hasEffect(ModEffects.MAHITO) || !a.getMainHandItem().isEmpty()) throw new AssertionError("Potion did not complete through vanilla use");
                    expect(server, MILK ? 20 : 3);
                }
                case 20 -> {
                    if (!a.getMainHandItem().is(Items.MILK_BUCKET)) throw new AssertionError("Milk was not equipped before native use");
                    expect(server, 21);
                }
                case 21 -> expect(server, 22);
                case 22 -> {
                    if (milkUses != 1 || a.hasEffect(ModEffects.MAHITO)) throw new AssertionError("Milk did not remove Mahito");
                    expect(server, 3);
                }
                case 3 -> {
                    if (nativeDaps != 1 || a.hasEffect(ModEffects.MAHITO) || MahitoTrollHandler.isBeingTrolled(b.getUUID()) == MILK)
                        throw new AssertionError("Native G did not trigger expected Mahito transfer");
                    expect(server, 4);
                }
                case 4 -> {
                    if (MILK) {
                        if (System.currentTimeMillis() - nativeDapAt < 6500) return;
                        if (starts != 0 || kills != 0 || deaths != 0 || a.getHealth() != 20 || b.getHealth() != 20) throw new AssertionError("Removed potion still cursed partner");
                        expect(server, 6);
                    } else {
                        if (starts != 1 || startAt - nativeDapAt < 2000 || !b.hasEffect(MobEffects.LEVITATION)) throw new AssertionError("Native curse did not enter its delayed animation");
                        expect(server, 5);
                    }
                }
                case 5 -> {
                    if (kills != 1 || deaths != 1 || killAt - nativeDapAt < 6000 || b.isAlive() || MahitoTrollHandler.isBeingTrolled(b.getUUID()))
                        throw new AssertionError("Native curse death/state retirement differs");
                    expect(server, 6);
                }
                case 6 -> {
                    if (a.getHealth() != 20 || b.getHealth() != 20 || !b.isAlive() || MahitoTrollHandler.isBeingTrolled(guestId)
                            || !MILK && (b == originalGuest || !b.getUUID().equals(guestId))) throw new AssertionError("Curse did not recover through native respawn");
                    record("PASS", Map.of("milk", MILK, "potionUses", potionUses, "milkUses", milkUses, "daps", nativeDaps,
                        "starts", starts, "kills", kills, "deaths", deaths, "guestInstanceChanged", b != originalGuest, "guestEntityIdPreserved", b.getId() == originalGuestId));
                    expect(server, 7);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "mahito_input_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "mahito_input_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private MahitoInputAudit() {}
}
