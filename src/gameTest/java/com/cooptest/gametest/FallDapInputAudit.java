package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.FallDapHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FallDapClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.ServerLivingEntityEvents;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Native G charge and walking/falling; no action timers, falling motion or squash state seeded. */
public final class FallDapInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean MISS = Boolean.getBoolean("coopmoves.fallDapMiss");
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, groundedTicks, squashTicks, impacts;
    private static boolean listening, sentReady, walking, walkedOff, sawStart, sawFalling, sawSquash;
    private static long hitAt;
    private static double minAcceptedY;
    private static float beforeHealth, expectedHealth, damageRequest = Float.NaN;
    private static Vec3 previousObserved;
    private record Motion(int phase, int tick, Vec3 position, Vec3 previous, Vec3 victim, boolean ground,
                          double impulseY, double acceptedY, float charge, String state, String startY, long chargeAgeMs) {}

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.fallDapInputAudit"); }
    private static Map<?, ?> map(String name) {
        try { var f = FallDapHandler.class.getDeclaredField(name); f.setAccessible(true); return (Map<?, ?>)f.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static void observe(MinecraftServer server) {
        if (!enabled()) return;
        var a = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || phase < 2 || phase > 3) return;
        minAcceptedY = Math.min(minAcceptedY, a.getKnownMovement().y);
        var victim = server.getPlayerList().getPlayerByName("AuditHost");
        Object chargeStart = map("fallChargeStartTime").get(a.getUUID());
        long chargeAge = chargeStart instanceof Number n ? System.currentTimeMillis() - n.longValue() : -1;
        if (victim != null && (server.getTickCount() % 2 == 0 || a.getY() < 90)) System.out.println("[Fall Dap] Motion: "
            + JSON.toJson(new Motion(phase, server.getTickCount(), a.position(), previousObserved == null ? a.position() : previousObserved,
                victim.position(), a.onGround(), a.getDeltaMovement().y, a.getKnownMovement().y, ChargedDapHandler.getChargePercent(a.getUUID()),
                String.valueOf(map("fallDapPlayers").get(a.getUUID())), String.valueOf(map("fallStartY").get(a.getUUID())), chargeAge)));
        previousObserved = a.position();
    }
    public static void beforeSquash(ServerPlayer attacker, ServerPlayer victim) {
        if (!enabled()) return;
        if (MISS || !attacker.getName().getString().equals("AuditGuest") || !victim.getName().getString().equals("AuditHost")) throw new AssertionError("Wrong native squash target");
        impacts++; beforeHealth = victim.getHealth();
        if (beforeHealth != 20 || victim.isInvulnerable() || victim.getAbilities().invulnerable || victim.getAbsorptionAmount() != 0)
            throw new AssertionError("Squash victim did not start as an ordinary Survival target without immunity/absorption");
    }
    public static void afterSquash(ServerPlayer attacker, ServerPlayer victim) {
        if (!enabled()) return;
        hitAt = System.currentTimeMillis();
        var drops = victim.level().getEntitiesOfClass(ItemEntity.class, victim.getBoundingBox().inflate(2));
        for (var item : List.of(Items.DIAMOND, Items.EMERALD, Items.IRON_HELMET)) {
            int expected = item == Items.DIAMOND ? 2 : item == Items.EMERALD ? 3 : 1;
            if (drops.stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum() != expected) throw new AssertionError("Native squash lost or duplicated a dropped item: " + item);
        }
        System.out.println("[Fall Dap] Outcome: " + JSON.toJson(Map.of("beforeHealth", beforeHealth, "afterHealth", victim.getHealth(),
            "armor", victim.getArmorValue(), "main", victim.getMainHandItem().toString(), "offhand", victim.getOffhandItem().toString(),
            "head", victim.getItemBySlot(EquipmentSlot.HEAD).toString(), "absorption", victim.getAbsorptionAmount())));
        if (damageRequest != 10 || Math.abs(victim.getHealth() - expectedHealth) > .0001 || !victim.getMainHandItem().isEmpty()
            || !victim.getOffhandItem().isEmpty() || !victim.getItemBySlot(EquipmentSlot.HEAD).isEmpty())
            throw new AssertionError("Squash did not apply its native damage/drop outcome");
        if (victim.getEffect(MobEffects.SLOWNESS) == null || victim.getEffect(MobEffects.SLOWNESS).getAmplifier() != 2
            || victim.getEffect(MobEffects.JUMP_BOOST) == null || victim.getEffect(MobEffects.JUMP_BOOST).getAmplifier() != 250
            || victim.getEffect(MobEffects.NAUSEA) == null || victim.getEffect(MobEffects.NAUSEA).getAmplifier() != 0)
            throw new AssertionError("Squash did not apply its native status effects");
        long expires = ((Number)map("squashedPlayers").get(victim.getUUID())).longValue();
        if (expires - hitAt < 24900 || expires - hitAt > 25000) throw new AssertionError("Squash duration changed");
        System.out.println("[Fall Dap] Impact: " + JSON.toJson(Map.of("beforeHealth", beforeHealth, "afterHealth", victim.getHealth(), "drops", 3,
            "durationMs", expires - hitAt, "attackerY", attacker.getY(), "victimY", victim.getY(), "attackerFallDistance", attacker.fallDistance,
            "damageRequest", damageRequest, "expectedHealth", expectedHealth)));
    }
    public static void init() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (p, context) -> context.client().execute(() -> {
            context.client().getFramerateLimitTracker().onInputReceived();
            if (p.phase == 6) {
                ChargedDapClientHandler.getChargedDapKey().setDown(false); context.client().options.keyUp.setDown(false);
                System.out.println("[Fall Dap] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else { pending = p.phase; pendingTicks = 0; }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (p, context) -> {
            if (!p.success) throw new AssertionError("Fall-dap client " + context.player().getName().getString() + ": " + p.detail);
            if (p.phase == 0) ready.add(context.player().getUUID());
            else if (p.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Fall Dap] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + p.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(FallDapInputAudit::client);
        if (HOST) {
            ServerTickEvents.END_SERVER_TICK.register(FallDapInputAudit::server);
            ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
                if (entity instanceof ServerPlayer p && p.getName().getString().equals("AuditHost") && source.is(DamageTypes.PLAYER_ATTACK)) {
                    damageRequest = amount;
                    expectedHealth = p.getHealth() - CombatRules.getDamageAfterAbsorb(p, amount, source, p.getArmorValue(),
                        (float)p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
                    System.out.println("[Fall Dap] Damage request: " + JSON.toJson(Map.of("amount", amount, "source", source.toString(),
                        "healthBefore", p.getHealth(), "armor", p.getArmorValue())));
                }
                return true;
            });
        }
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 3600) throw new AssertionError("Fall-dap client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true; client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Fall Dap] Listening on loopback");
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        if (pending == 0) return;
        pendingTicks++;
        var attacker = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        var victim = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        if (attacker == null || victim == null) return;
        if (!HOST && pending == 1) ChargedDapClientHandler.getChargedDapKey().setDown(true);
        if (!HOST && pending == 2) {
            if (!walking && !walkedOff) { walking = true; client.options.keyUp.setDown(true); }
            if (walking && attacker.getY() < 179) { client.options.keyUp.setDown(false); walking = false; walkedOff = true; }
        }
        int fallState = FallDapClientHandler.getFallDapState(attacker.getUUID());
        String attackClip = StrongSlapInputNetworkAudit.animation(client, attacker.getUUID());
        String victimClip = StrongSlapInputNetworkAudit.animation(client, victim.getUUID());
        var attackState = CoopAnimationHandler.getAnimState(attacker.getUUID());
        var victimState = CoopAnimationHandler.getAnimState(victim.getUUID());
        sawStart |= fallState == 1 && attackClip.equals("dap_charge_fall_start");
        sawFalling |= fallState == 2 && attackClip.equals("dap_charge_falling");
        sawSquash |= victimState == CoopAnimationHandler.AnimState.SQUASHED && victimClip.equals("squashed");
        if (victimState == CoopAnimationHandler.AnimState.SQUASHED && victimClip.equals("squashed")) squashTicks++;
        if (!HOST && (pending >= 4 || pending == 3 && sawSquash)) ChargedDapClientHandler.getChargedDapKey().setDown(false);
        boolean victimEffects = victim.hasEffect(MobEffects.SLOWNESS) && victim.hasEffect(MobEffects.JUMP_BOOST) && victim.hasEffect(MobEffects.NAUSEA);
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 180, 0)).is(Blocks.OAK_PLANKS)
                && client.level.getBlockState(new BlockPos(3, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> attacker.onGround() && victim.onGround() && Math.abs(attacker.getY() - 181) < .1 && Math.abs(victim.getY() - 81) < .1;
            case 1 -> attackState == CoopAnimationHandler.AnimState.DAP_CHARGE_IDLE && attackClip.equals("dap_charge_idle")
                && (HOST || ChargedDapClientHandler.isLocalPlayerCharging() && ChargedDapClientHandler.getLocalChargePercent() >= .9);
            case 2 -> sawStart && sawFalling;
            case 3 -> MISS ? attacker.onGround() && attacker.getY() < 82 && fallState == 0 && attackClip.equals("dap_charge_idle") && !sawSquash
                : sawSquash && squashTicks >= 4 && (!HOST || victimEffects) && victim.getHealth() > 0 && victim.getHealth() < 20;
            case 4 -> attacker.onGround() && attacker.getY() < 82 && attackState == CoopAnimationHandler.AnimState.NONE && attackClip.isEmpty()
                && fallState == 0 && !FirstPersonAnimationTest.isActive() && (HOST || !ChargedDapClientHandler.isLocalPlayerCharging());
            case 5 -> !victim.hasEffect(MobEffects.SLOWNESS) && !victim.hasEffect(MobEffects.JUMP_BOOST)
                && victimState == CoopAnimationHandler.AnimState.NONE && victimClip.isEmpty() && !FirstPersonAnimationTest.isActive() && (MISS || sawSquash);
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched && pendingTicks >= 2 || pendingTicks > (pending == 5 ? 700 : 300)) {
            boolean movementChecked = matched && (pending == 5 || pending == 4 && !HOST);
            if (movementChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick();
                boolean blocked = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (blocked) throw new AssertionError("Fall-dap movement did not recover");
            }
            String detail = "miss=" + MISS + ", fallState=" + fallState + ", state=" + attackState + ", pal=[" + attackClip + ", " + victimClip
                + "], victimState=" + victimState + ", firstPerson=" + FirstPersonAnimationTest.isActive() + ", start=" + sawStart + ", falling=" + sawFalling
                + ", squashed=" + sawSquash + ", squashTicks=" + squashTicks + ", health=" + victim.getHealth() + ", attacker=" + attacker.position()
                + ", ground=" + attacker.onGround() + ", groundedTicks=" + groundedTicks + ", walkedOff=" + walkedOff + ", movementChecked=" + movementChecked;
            detail += ", localVictim=" + HOST + ", victimEffects=" + victimEffects;
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 3600) throw new AssertionError("Fall-dap server timed out at " + phase);
        var a = server.getPlayerList().getPlayerByName("AuditGuest"); var v = server.getPlayerList().getPlayerByName("AuditHost");
        if (a == null || v == null || !ready.containsAll(List.of(a.getUUID(), v.getUUID()))) return;
        if (phase == 0) {
            for (int x = -4; x <= 12; x++) for (int z = -3; z <= 3; z++) v.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            v.level().setBlock(new BlockPos(0, 180, 0), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            for (var e : v.level().getEntitiesOfClass(ItemEntity.class, new AABB(-5, 75, -5, 14, 185, 5))) e.discard();
            for (var p : List.of(a, v)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(p == a ? GameType.CREATIVE : GameType.SURVIVAL);
                com.cooptest.platform.EntityActions.invulnerable(p, false); p.getAbilities().flying = false; p.onUpdateAbilities();
                p.removeAllEffects(); p.getInventory().clearContent(); p.setHealth(20); p.setAbsorptionAmount(0);
                p.getFoodData().setFoodLevel(6); p.getFoodData().setSaturation(0);
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) p.setItemSlot(slot, ItemStack.EMPTY);
            }
            v.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 2));
            v.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.EMERALD, 3));
            v.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            position(a, v); expect(server, -2);
        } else if (acknowledged.size() == 2) {
            switch (phase) {
                case -2 -> { position(a, v); expect(server, -1); }
                case -1 -> expect(server, 1);
                case 1 -> {
                    if (!ChargedDapHandler.isFullyCharged(a.getUUID())) return;
                    expect(server, 2);
                }
                case 2 -> expect(server, 3);
                case 3 -> {
                    if (MISS ? impacts != 0 || v.getHealth() != 20 : impacts != 1 || hitAt == 0 || Math.abs(v.getHealth() - expectedHealth) > .0001)
                        throw new AssertionError("Wrong native squash impact count/outcome");
                    expect(server, 4);
                }
                case 4 -> {
                    if (FallDapHandler.isInFallDapState(a.getUUID()) || ChargedDapHandler.isCharging(a.getUUID())) throw new AssertionError("Attacker server charge/fall state survived recovery");
                    expect(server, 5);
                }
                case 5 -> {
                    if (map("squashedPlayers").containsKey(v.getUUID()) || v.hasEffect(MobEffects.SLOWNESS) || v.hasEffect(MobEffects.JUMP_BOOST)
                        || !MISS && System.currentTimeMillis() - hitAt < 25000)
                        throw new AssertionError("Squash expired early or retained its server state");
                    System.out.println("[Fall Dap] Expiry: " + JSON.toJson(Map.of("miss", MISS, "elapsedMs", MISS ? 0 : System.currentTimeMillis() - hitAt,
                        "impacts", impacts, "squashed", map("squashedPlayers").containsKey(v.getUUID()),
                        "slowness", v.hasEffect(MobEffects.SLOWNESS), "jumpBoost", v.hasEffect(MobEffects.JUMP_BOOST),
                        "attackerCharging", ChargedDapHandler.isCharging(a.getUUID()), "victimHealth", v.getHealth())));
                    System.out.println("[Fall Dap] PASS: native G charge, W walk/fall, " + (MISS ? "out-of-range landing/reset" : "squash damage/drops, full 25-second expiry")
                        + ", both-client PAL/recovery; minAcceptedY=" + minAcceptedY);
                    expect(server, 6);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static void position(ServerPlayer a, ServerPlayer v) {
        a.setDeltaMovement(0, 0, 0); v.setDeltaMovement(0, 0, 0);
        a.connection.teleport(.5, 181, .5, -90, 0); v.connection.teleport(MISS ? 9.5 : 3.5, 81, .5, 90, -75);
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        for (var p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new Request(next));
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "falldap_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "falldap_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); },
            b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private FallDapInputAudit() {}
}
