package com.cooptest.gametest;

import com.cooptest.GrabInputHandler;
import com.cooptest.GrabMechanic;
import com.cooptest.GroundPoundHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.SpinHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.GrabClientState;
import com.cooptest.client.GroundPoundClientHandler;
import com.cooptest.client.SpinClientHandler;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.MinecraftTypes;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Natural grab/throw, bound Shift spin/dive and native helicopter pickup; observers never drive motion. */
public final class SpinPoundInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final String MODE = System.getProperty("coopmoves.spinPoundMode", "glide");
    private static final boolean DELAY_READY = Boolean.getBoolean("coopmoves.spinPoundDelayReady");
    private static final boolean SURVIVAL = Boolean.getBoolean("coopmoves.spinPoundSurvival");
    private static final Gson JSON = new Gson();
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static int phase, ticks, clientTicks, pending, pendingTicks, inputTicks, groundedTicks, descendingTicks;
    private static int samples, clamps, impacts, landTicks, keptDiveTicks;
    private static boolean listening, sentReady, rightDown, shiftDown, pulsed, sawDive, sawLand, sawHelicopter;
    private static double minAcceptedY, maxY = 81, beforeHealth, impactHeight;
    private static Vec3 beforeMotion;
    private static Animal target;
    private static PoseNetworking.AnimStateSyncPayload delayedReady;
    private static boolean forwardingReady;
    private static volatile int deferredReadyCount, forwardedReadyCount;

    private static void health(MinecraftServer server, String event) {
        if (!SURVIVAL) return;
        for (String name : List.of("AuditHost", "AuditGuest")) {
            var player = server.getPlayerList().getPlayerByName(name);
            if (player != null) System.out.println("[Spin Survival] Health: " + JSON.toJson(Map.of("event", event, "actor", name, "phase", phase,
                "health", player.getHealth(), "alive", player.isAlive(), "food", player.getFoodData().getFoodLevel(),
                "fallDistance", player.fallDistance, "position", player.position().toString(),
                "invulnerable", player.isInvulnerable() || player.getAbilities().invulnerable, "absorption", player.getAbsorptionAmount())));
        }
    }

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.spinPoundInputAudit"); }
    public static boolean defer(CustomPacketPayload packet) {
        if (!enabled() || !HOST || !DELAY_READY || forwardingReady || !(packet instanceof PoseNetworking.AnimStateSyncPayload animation)
            || animation.animStateOrdinal() != CoopAnimationHandler.AnimState.GRAB_READY_IDLE.ordinal()) return false;
        if (delayedReady != null) throw new AssertionError("Duplicate naturally generated ready-idle relay");
        delayedReady = animation; deferredReadyCount++;
        System.out.println("[Spin Pound] Deferred actual ready-idle relay until native mount");
        return true;
    }
    public static void sent(CustomPacketPayload packet) {
        if (!enabled() || !(packet instanceof PoseNetworking.AnimStateSyncPayload animation)) return;
        var client = Minecraft.getInstance();
        if (client.player == null) return;
        System.out.println("[Spin Pound] Client send: " + JSON.toJson(Map.of("actor", client.player.getName().getString(), "ordinal", animation.animStateOrdinal(),
            "tick", client.level.getGameTime(), "pose", String.valueOf(PoseNetworking.poseStates.get(animation.playerId())), "state", CoopAnimationHandler.getAnimState(animation.playerId()).name())));
    }
    public static void serverPacket(ServerPlayer recipient, CustomPacketPayload packet) {
        if (!enabled()) return;
        UUID actor; String kind; int ordinal;
        if (packet instanceof PoseNetworking.AnimStateSyncPayload animation) { actor = animation.playerId(); kind = "animation"; ordinal = animation.animStateOrdinal(); }
        else if (packet instanceof PoseNetworking.PoseSyncPayload pose) { actor = pose.playerId(); kind = "pose"; ordinal = pose.poseOrdinal(); }
        else return;
        var player = recipient.level().getServer().getPlayerList().getPlayer(actor);
        if (player == null || !player.getName().getString().equals("AuditHost")) return;
        System.out.println("[Spin Pound] Server send: " + JSON.toJson(Map.of("actor", "AuditHost", "recipient", recipient.getName().getString(), "kind", kind,
            "ordinal", ordinal, "tick", recipient.level().getServer().getTickCount(), "pose", String.valueOf(PoseNetworking.poseStates.get(actor)))));
    }
    public static void broadcast(ServerPlayer player, String kind, int ordinal) {
        if (!enabled() || phase < 7 || !player.getName().getString().equals("AuditGuest")) return;
        System.out.println("[Spin Pound] Broadcast: " + JSON.toJson(Map.of("tick", player.level().getServer().getTickCount(), "kind", kind, "ordinal", ordinal,
            "callers", StackWalker.getInstance().walk(frames -> frames.limit(7).map(frame -> frame.getClassName() + "." + frame.getMethodName()).toList()))));
    }
    public static void animation(net.minecraft.world.entity.player.Player player, String event) {
        if (!enabled()) return;
        var client = Minecraft.getInstance();
        if (client.level != null) System.out.println("[Spin Pound] Animation: " + JSON.toJson(Map.of("actor", player.getName().getString(), "tick", client.level.getGameTime(), "event", event,
            "state", CoopAnimationHandler.getAnimState(player.getUUID()).name(), "clip", StrongSlapInputNetworkAudit.animation(client, player.getUUID()),
            "pose", String.valueOf(PoseNetworking.poseStates.get(player.getUUID())), "visualPose", String.valueOf(((Map<?, ?>)field(CoopAnimationHandler.class, "currentPoses")).get(player.getUUID())))));
        if (DELAY_READY && player.getName().getString().equals("AuditHost") && event.equals("animation-2")
            && PoseNetworking.poseStates.get(player.getUUID()) == PoseState.GRAB_HOLDING)
            throw new AssertionError("Delayed real ready-idle relay overwrote the mounted carrier animation");
    }
    public static Boolean mouseOverride(int button) {
        if (!enabled()) return null;
        return button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT && rightDown;
    }
    public static void beforeSpin(MinecraftServer server) {
        if (!enabled() || phase != 6 || MODE.equals("helicopter")) return;
        var player = server.getPlayerList().getPlayerByName("AuditGuest");
        if (player == null || !SpinHandler.isSpinning(player.getUUID())) return;
        beforeMotion = player.getDeltaMovement();
        Vec3 accepted = player.getKnownMovement();
        if (accepted.y < -.05) {
            samples++; minAcceptedY = Math.min(minAcceptedY, accepted.y);
            System.out.println("[Spin Pound] Motion: " + JSON.toJson(Map.of("sample", samples, "acceptedY", accepted.y,
                "impulseY", beforeMotion.y, "x", player.getX(), "y", player.getY())));
        }
    }
    public static void afterSpin(MinecraftServer server) {
        if (!enabled() || phase != 6 || MODE.equals("helicopter") || beforeMotion == null) return;
        var player = server.getPlayerList().getPlayerByName("AuditGuest");
        if (player != null && Math.abs(player.getDeltaMovement().y + .15) < .000001) clamps++;
    }
    public static void diveStarted(UUID playerId, boolean diving) {
        if (!enabled() || !diving) return;
        var server = Minecraft.getInstance().getSingleplayerServer();
        ServerPlayer spinner = server.getPlayerList().getPlayer(playerId), rider = server.getPlayerList().getPlayerByName("AuditHost");
        boolean kept = rider.getVehicle() == spinner && rider.getUUID().equals(((Map<?, ?>)field(SpinHandler.class, "pendingGroundPoundRider")).get(playerId));
        System.out.println("[Spin Pound] Dive started: mode=" + MODE + ", riderKept=" + kept + ", position=" + spinner.position());
        if (MODE.equals("helicopter") && !kept) throw new AssertionError("Helicopter rider detached before the shared dive");
    }
    public static void beforePound(MinecraftServer server) {
        if (!enabled() || !MODE.equals("helicopter")) return;
        var spinner = server.getPlayerList().getPlayerByName("AuditGuest");
        var rider = server.getPlayerList().getPlayerByName("AuditHost");
        if (spinner == null || rider == null || !GroundPoundHandler.isDiving(spinner.getUUID())) return;
        if (rider.getVehicle() != spinner || !rider.getUUID().equals(((Map<?, ?>)field(SpinHandler.class, "pendingGroundPoundRider")).get(spinner.getUUID())))
            throw new AssertionError("Helicopter rider was lost during the shared dive");
        keptDiveTicks++;
    }
    public static void beforeImpact(ServerPlayer player, double height) {
        if (!enabled()) return;
        impacts++; impactHeight = height;
        boolean mega = ((Set<?>)field(GroundPoundHandler.class, "megaPound")).contains(player.getUUID());
        boolean kept = ((Map<?, ?>)field(SpinHandler.class, "pendingGroundPoundRider")).containsKey(player.getUUID());
        beforeHealth = target == null ? 0 : target.getHealth();
        System.out.println("[Spin Pound] Impact: " + JSON.toJson(Map.of("height", height, "mega", mega, "riderPending", kept, "positionY", player.getY())));
        if (MODE.equals("glide") || mega != MODE.equals("helicopter")) throw new AssertionError("Wrong native ground-pound branch");
    }
    public static void afterImpact(ServerPlayer player) {
        if (!enabled()) return;
        if (target == null || target.getHealth() >= beforeHealth) throw new AssertionError("Native ground pound did not damage the prepared nearby animal");
        System.out.println("[Spin Pound] Damage: before=" + beforeHealth + ", after=" + target.getHealth() + ", motion=" + target.getDeltaMovement());
        if (!player.level().getBlockState(BlockPos.containing(player.getX(), 80, player.getZ())).is(Blocks.GRASS_BLOCK)) throw new AssertionError("No-grief ground pound removed the arena floor");
        health(player.level().getServer(), "after-impact");
        if (SURVIVAL && MODE.equals("helicopter")) {
            var rider = player.level().getServer().getPlayerList().getPlayerByName("AuditHost");
            if (rider == null || rider.getHealth() != 20) throw new AssertionError("Helicopter rider still took damage from the shared impact");
        }
    }
    public static void init() {
        if (!List.of("glide", "pound", "helicopter").contains(MODE)) throw new IllegalArgumentException(MODE);
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> context.client().execute(() -> {
            context.client().getFramerateLimitTracker().onInputReceived();
            if (packet.phase == 9) {
                grabKey().setDown(false); context.client().options.keyShift.setDown(false); rightDown = shiftDown = false;
                System.out.println("[Spin Pound] COMPLETE on " + (HOST ? "host" : "guest")); context.client().stop();
            } else {
                pending = packet.phase; pendingTicks = inputTicks = descendingTicks = 0; pulsed = false;
                rightDown = HOST && pending == 3;
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            if (!packet.success) throw new AssertionError("Spin/pound client " + context.player().getName().getString() + ": " + packet.detail);
            if (packet.phase == 0) ready.add(context.player().getUUID());
            else if (packet.phase == phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Spin Pound] Verified phase " + phase + " on " + context.player().getName().getString() + ": " + packet.detail);
            }
        });
        ClientTickEvents.START_CLIENT_TICK.register(SpinPoundInputAudit::input);
        ClientTickEvents.END_CLIENT_TICK.register(SpinPoundInputAudit::client);
        if (HOST) {
            ServerTickEvents.END_SERVER_TICK.register(SpinPoundInputAudit::server);
            if (SURVIVAL) {
                com.cooptest.platform.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
                    if (entity instanceof ServerPlayer player && List.of("AuditHost", "AuditGuest").contains(player.getName().getString()))
                        System.out.println("[Spin Survival] Damage request: " + JSON.toJson(Map.of("actor", player.getName().getString(), "phase", phase,
                            "source", source.toString(), "amount", amount, "healthBefore", player.getHealth(), "fallDistance", player.fallDistance,
                            "diving", GroundPoundHandler.isDiving(player.getUUID()),
                            "vehicle", player.getVehicle() instanceof ServerPlayer vehicle ? vehicle.getName().getString() : "none",
                            "vehicleDiving", player.getVehicle() instanceof ServerPlayer vehicle && GroundPoundHandler.isDiving(vehicle.getUUID()),
                            "callers", StackWalker.getInstance().walk(frames -> frames.limit(14).map(frame -> frame.getClassName() + "." + frame.getMethodName()).toList()))));
                    return true;
                });
                com.cooptest.platform.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
                    if (entity instanceof ServerPlayer player && List.of("AuditHost", "AuditGuest").contains(player.getName().getString()))
                        System.out.println("[Spin Survival] Death: " + JSON.toJson(Map.of("actor", player.getName().getString(), "phase", phase, "source", source.toString())));
                });
            }
        }
    }
    private static void input(Minecraft client) {
        if (client.player == null || pending == 0) return;
        inputTicks++;
        if (HOST && (pending == 3 || pending == 4)) { client.player.setYRot(-90); client.player.setXRot(MODE.equals("helicopter") ? -90 : -55); }
        grabKey().setDown(HOST && pending == 1 && inputTicks == 1);
        if (!HOST) {
            shiftDown = pending == 5 || pending == 6 || pending == 7 && MODE.equals("pound") && inputTicks >= 3;
            client.options.keyShift.setDown(shiftDown);
        }
        if (HOST && pending == 1 && inputTicks == 1 || !HOST && pending == 5 && inputTicks == 1) pulsed = true;
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 3600) throw new AssertionError("Spin/pound client timed out");
        if (client.player == null || client.level == null) return;
        if (HOST && delayedReady != null && client.player.getFirstPassenger() != null
            && PoseNetworking.poseStates.get(client.player.getUUID()) == PoseState.GRAB_HOLDING) {
            forwardingReady = true;
            try { ClientPlayNetworking.send(delayedReady); forwardedReadyCount++; }
            finally { delayedReady = null; forwardingReady = false; }
            System.out.println("[Spin Pound] Forwarded actual ready-idle relay after native mount");
        }
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), Integer.getInteger("coopmoves.networkAuditPort", 25579));
                    System.out.println("[Spin Pound] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady = true; ClientPlayNetworking.send(new Reply(0, true, "ready")); }
        var a = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var b = client.level.players().stream().filter(p -> p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if (a == null || b == null) return;
        String clip = StrongSlapInputNetworkAudit.animation(client, b.getUUID()), other = StrongSlapInputNetworkAudit.animation(client, a.getUUID());
        var state = CoopAnimationHandler.getAnimState(b.getUUID());
        boolean spinning = SpinClientHandler.isPlayerSpinning(b.getUUID()), diving = GroundPoundClientHandler.isPlayerDiving(b.getUUID());
        sawDive |= diving && state == CoopAnimationHandler.AnimState.GROUND_POUND_DIVE && clip.equals("ground_pound_dive");
        if (clip.equals("ground_pound_land")) { sawLand = true; landTicks++; }
        boolean helicopter = a.getVehicle() == b && b.hasPassenger(a); sawHelicopter |= helicopter;
        if (pending == 0) return;
        pendingTicks++;
        if (!HOST && pending == 6 && b.getDeltaMovement().y < -.05) descendingTicks++;
        if (!HOST && pending == 2 && !pulsed && inputTicks >= Integer.getInteger("coopmoves.spinPoundGrabDelay", 1)) {
            NormalFacingNetworkAudit.interact(client, a); pulsed = true;
        }
        boolean fp = FirstPersonAnimationTest.isActive();
        boolean idle = !spinning && !diving && !b.isPassenger() && !a.isPassenger() && !GrabClientState.isHolding(a.getUUID())
            && !GrabClientState.isBeingHeld(b.getUUID()) && state == CoopAnimationHandler.AnimState.NONE && clip.isEmpty() && other.isEmpty() && !fp;
        boolean matched = switch (pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0, 80, 0)).is(Blocks.GRASS_BLOCK)
                && client.level.getBlockState(new BlockPos(48, 80, 0)).is(Blocks.GRASS_BLOCK);
            case -1 -> a.onGround() && b.onGround() && Math.abs(a.getY() - 81) < .1 && Math.abs(b.getY() - 81) < .1 && idle;
            case 1 -> PoseNetworking.poseStates.get(a.getUUID()) == PoseState.GRAB_READY && (other.equals("grab_ready") || other.equals("grab_ready_idle")) && fp == HOST && (!HOST || inputTicks >= 2 && pulsed);
            case 2 -> b.getVehicle() == a && GrabClientState.isHolding(a.getUUID()) && other.equals("grab_holding") && fp == HOST;
            case 3 -> GrabInputHandler.getChargeProgressFor(a.getUUID()) >= (HOST ? 1 : .9F) && (!HOST || Math.abs(a.getXRot() - (MODE.equals("helicopter") ? -90 : -55)) < .1);
            case 4 -> !b.isPassenger() && b.getY() > 84 && (MODE.equals("helicopter") || b.getX() > 4) && PoseNetworking.poseStates.get(b.getUUID()) == PoseState.GRABBED;
            case 5 -> spinning && state == CoopAnimationHandler.AnimState.SPIN && clip.equals("spin") && (HOST || fp && pulsed && inputTicks >= 2);
            case 6 -> MODE.equals("helicopter") ? helicopter && spinning && b.getY() > 100 : spinning && pendingTicks >= 12 && (HOST || descendingTicks >= 10);
            case 7 -> MODE.equals("glide") ? !spinning && state == CoopAnimationHandler.AnimState.NONE && clip.isEmpty() && (HOST || !fp)
                : diving && state == CoopAnimationHandler.AnimState.GROUND_POUND_DIVE && clip.equals("ground_pound_dive") && sawDive
                    && (!MODE.equals("helicopter") || helicopter) && !spinning && !fp;
            case 8 -> b.onGround() && a.onGround() && Math.abs(a.getY() - 81) < .1 && Math.abs(b.getY() - 81) < .1 && idle && PoseNetworking.poseStates.getOrDefault(a.getUUID(), PoseState.NONE) == PoseState.NONE
                && PoseNetworking.poseStates.getOrDefault(b.getUUID(), PoseState.NONE) == PoseState.NONE && (MODE.equals("glide") || sawDive && sawLand && landTicks >= 4);
            default -> throw new AssertionError(pending);
        };
        if (pending == -1) { groundedTicks = matched ? groundedTicks + 1 : 0; matched = groundedTicks >= 10; }
        if (matched && pendingTicks >= 2 || pendingTicks > 350) {
            if (matched && pending == 8) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean moving = client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick(); if (!moving) throw new AssertionError("Spin/pound retained movement freeze");
            }
            String detail = "mode=" + MODE + ", state=" + state + ", pal=[" + other + ", " + clip + "], fp=" + fp + ", spin=" + spinning + ", dive=" + diving
                + ", helicopter=" + helicopter + ", sawHelicopter=" + sawHelicopter + ", sawDive=" + sawDive + ", sawLand=" + sawLand + ", landTicks=" + landTicks
                + ", descending=" + descendingTicks + ", pulsed=" + pulsed + ", guest=" + b.position() + ", motion=" + b.getDeltaMovement()
                + ", poses=" + PoseNetworking.poseStates.get(a.getUUID()) + "/" + PoseNetworking.poseStates.get(b.getUUID());
            ClientPlayNetworking.send(new Reply(pending, matched, detail)); pending = 0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks > 3600) throw new AssertionError("Spin/pound server timed out at " + phase);
        ServerPlayer a = server.getPlayerList().getPlayerByName("AuditHost"), b = server.getPlayerList().getPlayerByName("AuditGuest");
        if (a == null || b == null || !ready.containsAll(List.of(a.getUUID(), b.getUUID()))) return;
        if (SURVIVAL && phase >= 1 && (!a.isAlive() || !b.isAlive())) {
            health(server, "participant-death");
            throw new AssertionError("Survival participant died during " + MODE + " at phase " + phase);
        }
        if (phase >= 4) maxY = Math.max(maxY, b.getY());
        if (phase == 0) {
            if (!com.cooptest.CoopMovesConfig.get().noGriefMode) throw new AssertionError("Spin/pound fixture requires no-grief mode");
            for (int x = -8; x <= 128; x++) for (int z = -8; z <= 8; z++) {
                a.level().setBlock(new BlockPos(x, 79, z), Blocks.BEDROCK.defaultBlockState(), 3);
                a.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            }
            for (var player : List.of(a, b)) {
                PlayerCleanupHandler.cleanup(player); player.setGameMode(SURVIVAL ? GameType.SURVIVAL : GameType.CREATIVE); player.removeAllEffects();
                if (SURVIVAL) {
                    com.cooptest.platform.EntityActions.invulnerable(player, false);
                    for (var slot : List.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET)) player.setItemSlot(slot, ItemStack.EMPTY);
                    player.setHealth(20); player.setAbsorptionAmount(0); player.getFoodData().setFoodLevel(20); player.getFoodData().setSaturation(5);
                    if (player.getAbilities().invulnerable || player.isInvulnerable()) throw new AssertionError("Survival fixture retained invulnerability");
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setDeltaMovement(0, 0, 0);
                player.connection.teleport(player == a ? .5 : 1.9, 81, .5, -90, 0);
            }
            expect(server, -2);
        } else if (acknowledged.size() == 2) {
            if (phase == -2) {
                a.connection.teleport(.5, 81, .5, -90, 0); b.connection.teleport(1.9, 81, .5, -90, 0); expect(server, -1);
            } else if (phase == -1) expect(server, 1);
            else {
                if (phase == 2 && b.getVehicle() != a) throw new AssertionError("Actual partner input did not create server grab");
                if (phase == 4 && !GrabMechanic.isPlayerThrown(b.getUUID())) throw new AssertionError("Throw was not tracked");
                if (phase == 6) {
                    if (!MODE.equals("helicopter")) {
                        System.out.println("[Spin Pound] Glide: samples=" + samples + ", clamps=" + clamps + ", minAcceptedY=" + minAcceptedY);
                        if (samples < 6 || clamps < 6 || minAcceptedY < -.31) throw new AssertionError("Spin did not cap native accepted falling movement");
                    } else if (!SpinHandler.hasHelicopterRider(b.getUUID()) || a.getVehicle() != b || maxY <= 100) throw new AssertionError("Native helicopter pickup did not launch both players");
                    if (!MODE.equals("glide")) {
                        target = MinecraftTypes.COW.create(b.level(), EntitySpawnReason.COMMAND);
                        if (target == null) throw new AssertionError("Could not create native impact animal");
                        target.setPos(b.getX() + 2, 81, b.getZ());
                        if (!b.level().addFreshEntity(target)) throw new AssertionError("Could not add native impact animal");
                    }
                }
                if (phase == 8) {
                    if (SpinHandler.isSpinning(b.getUUID()) || GroundPoundHandler.isDiving(b.getUUID()) || GrabMechanic.isPlayerThrown(b.getUUID())
                        || !((Map<?, ?>)field(SpinHandler.class, "pendingGroundPoundRider")).isEmpty()
                        || !((Set<?>)field(GroundPoundHandler.class, "megaPound")).isEmpty()
                        || !((Map<?, ?>)field(GroundPoundHandler.class, "landStunEnd")).isEmpty()) return;
                    if (impacts != (MODE.equals("glide") ? 0 : 1)) throw new AssertionError("Wrong native impact count");
                    if (DELAY_READY && (deferredReadyCount != 1 || forwardedReadyCount != 1)) throw new AssertionError("Controlled late-ready probe did not capture/forward a real client update");
                    if (MODE.equals("helicopter") && keptDiveTicks < 2) throw new AssertionError("Native shared helicopter dive was not observed across ticks");
                    System.out.println("[Spin Pound] PASS: mode=" + MODE + ", peakY=" + maxY + ", impacts=" + impacts + ", impactHeight=" + impactHeight + ", minAcceptedY=" + minAcceptedY + ", keptDiveTicks=" + keptDiveTicks);
                    health(server, "complete");
                }
                expect(server, phase + 1);
            }
        }
    }
    private static void expect(MinecraftServer server, int next) {
        phase = next; acknowledged.clear();
        health(server, "phase-start");
        for (var player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, new Request(next));
    }
    private static KeyMapping grabKey() { return (KeyMapping)field(GrabInputHandler.class, "grabKey"); }
    private static Object field(Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    public record Request(int phase) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "spin_pound_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> b.writeVarInt(p.phase), b -> new Request(b.readVarInt()));
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Reply(int phase, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "spin_pound_reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> { b.writeVarInt(p.phase); b.writeBoolean(p.success); b.writeUtf(p.detail); }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private SpinPoundInputAudit() {}
}
