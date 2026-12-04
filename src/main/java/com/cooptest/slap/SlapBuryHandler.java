package com.cooptest.slap;

import com.cooptest.CoopMovesConfig;
import com.cooptest.platform.EntityActions;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.PlayerBlockBreakEvents;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.platform.ServerLivingEntityEvents;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;

/** Slap-bury behavior from the official Fabric 1.21.11 release, using shared native hooks. */
public final class SlapBuryHandler {
    private static final long STUCK_MS = 2000;
    private static final long MAX_BURIED_MS = 15000;
    private static final Map<UUID, Buried> BURIED = new HashMap<>();
    private static final Set<UUID> HINTED = new HashSet<>();

    public static void registerPayloads() {
        PayloadTypeRegistry.playS2C().register(BuryStatePayload.ID, BuryStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BuryJumpPayload.ID, BuryJumpPayload.CODEC);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(BuryJumpPayload.ID, (payload, context) ->
            context.server().execute(() -> jump(context.player())));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
            !(entity instanceof ServerPlayer player && isBuried(player.getUUID()) && source.is(DamageTypes.IN_WALL)));
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
            Buried buried = BURIED.get(player.getUUID());
            return buried == null || buried.world() != world || !buried.ground().equals(pos)
                || System.currentTimeMillis() - buried.since() >= STUCK_MS;
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
            for (var entry : new ArrayList<>(BURIED.entrySet())) {
                if (entry.getValue().world() == world && entry.getValue().ground().equals(pos)) {
                    ServerPlayer victim = world.getServer().getPlayerList().getPlayer(entry.getKey());
                    if (victim != null) cleanup(victim);
                    else forget(entry.getKey());
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(SlapBuryHandler::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            BURIED.clear();
            HINTED.clear();
        });
    }

    public static void bury(ServerPlayer player) {
        if (!CoopMovesConfig.get().enableSlap || player.isRemoved() || !player.isAlive()
                || player.isSpectator() || player.isPassenger() || isBuried(player.getUUID())) return;
        ServerLevel world = player.level();
        BlockPos ground = BlockPos.containing(player.getX(), player.getY() - 0.1, player.getZ());
        var state = world.getBlockState(ground);
        if (state.isAir() || !state.isRedstoneConductor(world, ground)
                || !world.getBlockState(ground.below()).isRedstoneConductor(world, ground.below())) return;
        Vec3 pin = new Vec3(player.getX(), ground.getY(), player.getZ());
        player.setDeltaMovement(Vec3.ZERO);
        EntityActions.motionSync(player, true);
        player.teleportTo(pin.x, pin.y, pin.z);
        BURIED.put(player.getUUID(), new Buried(ground, pin, System.currentTimeMillis(), world));
        HINTED.remove(player.getUUID());
        ServerPlayNetworking.send(player, new BuryStatePayload(true, STUCK_MS));
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), player.getX(), ground.getY() + 1.0,
            player.getZ(), 40, 0.45, 0.1, 0.45, 0.2);
        world.playSound(null, player.getX(), ground.getY() + 1.0, player.getZ(), state.getSoundType().getBreakSound(),
            SoundSource.PLAYERS, 1.6F, 0.6F);
    }

    public static boolean isBuried(UUID id) { return BURIED.containsKey(id); }

    private static void jump(ServerPlayer player) {
        Buried buried = BURIED.get(player.getUUID());
        if (buried == null) return;
        if (player.isRemoved() || !player.isAlive() || player.level() != buried.world()) {
            cleanup(player);
        } else if (System.currentTimeMillis() - buried.since() >= STUCK_MS) {
            popOut(player, buried);
        }
    }

    private static void popOut(ServerPlayer player, Buried buried) {
        var state = buried.world().getBlockState(buried.ground());
        cleanup(player);
        double top = buried.ground().getY() + 1.0;
        player.teleportTo(player.getX(), top, player.getZ());
        player.setDeltaMovement(0, 0.45, 0);
        EntityActions.motionSync(player, true);
        if (!state.isAir()) {
            buried.world().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), player.getX(), top,
                player.getZ(), 25, 0.35, 0.1, 0.35, 0.15);
            buried.world().playSound(null, player.getX(), top, player.getZ(), state.getSoundType().getBreakSound(),
                SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }

    public static void cleanup(ServerPlayer player) {
        boolean wasBuried = BURIED.containsKey(player.getUUID());
        forget(player.getUUID());
        if (wasBuried && !player.isRemoved()) ServerPlayNetworking.send(player, new BuryStatePayload(false, 0));
    }

    private static void forget(UUID id) {
        BURIED.remove(id);
        HINTED.remove(id);
    }

    private static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        for (var entry : new ArrayList<>(BURIED.entrySet())) {
            Buried buried = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) forget(entry.getKey());
            else if (player.isRemoved() || !player.isAlive() || player.level() != buried.world()
                    || buried.world().getBlockState(buried.ground()).isAir()) cleanup(player);
            else if (!CoopMovesConfig.get().enableSlap || now - buried.since() >= MAX_BURIED_MS) popOut(player, buried);
            else {
                if (player.position().distanceTo(buried.pinPos()) > 0.25) {
                    player.teleportTo(buried.pinPos().x, buried.pinPos().y, buried.pinPos().z);
                    player.setDeltaMovement(Vec3.ZERO);
                    EntityActions.motionSync(player, true);
                }
                if (now - buried.since() >= STUCK_MS && HINTED.add(entry.getKey())) {
                    player.sendSystemMessage(Component.literal("\u00a77Press \u00a7fJUMP\u00a77 or mine your way out!"), true);
                }
            }
        }
    }

    private record Buried(BlockPos ground, Vec3 pinPos, long since, ServerLevel world) {}

    public record BuryJumpPayload() implements CustomPacketPayload {
        public static final Type<BuryJumpPayload> ID = new Type<>(Identifier.fromNamespaceAndPath("testcoop", "slap_bury_jump"));
        public static final StreamCodec<FriendlyByteBuf, BuryJumpPayload> CODEC = StreamCodec.ofMember(
            (payload, buffer) -> {}, buffer -> new BuryJumpPayload());
        public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    public record BuryStatePayload(boolean buried, long stuckMs) implements CustomPacketPayload {
        public static final Type<BuryStatePayload> ID = new Type<>(Identifier.fromNamespaceAndPath("testcoop", "slap_bury_state"));
        public static final StreamCodec<FriendlyByteBuf, BuryStatePayload> CODEC = StreamCodec.ofMember((payload, buffer) -> {
            buffer.writeBoolean(payload.buried());
            buffer.writeLong(payload.stuckMs());
        }, buffer -> new BuryStatePayload(buffer.readBoolean(), buffer.readLong()));
        public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    private SlapBuryHandler() {}
}
