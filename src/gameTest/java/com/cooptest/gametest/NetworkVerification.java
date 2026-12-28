package com.cooptest.gametest;

import com.cooptest.GrabMechanic;
import com.cooptest.GrabNetworking;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.GrabClientState;
import com.cooptest.platform.ClientPlayNetworking;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;

/** Test-mod-only, loopback-only transport regression with two independent Minecraft clients. */
public final class NetworkVerification {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final int PORT = Integer.getInteger("coopmoves.networkAuditPort", 25579);
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static UUID holderId, riderId;
    private static Request pending;
    private static final java.util.ArrayDeque<Request> commands = new java.util.ArrayDeque<>();
    private static boolean listening, sentReady;
    private static int ticks, clientTicks, pendingTicks, commandTicks, step, delay;

    public static void init() {
        register();
        StrongSlapWorldSwitchAudit.init();
        ClientTickEvents.END_CLIENT_TICK.register(NetworkVerification::clientTick);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(NetworkVerification::serverTick);
    }

    private static void register() {
        PayloadTypeRegistry.playS2C().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE, Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE, (packet, context) -> {
            if (StrongSlapWorldSwitchAudit.isState(packet.action())) {
                pending = packet;
                pendingTicks = 0;
                return;
            }
            if (OrdinarySlapNetworkAudit.isState(packet.action()) || StrongSlapRejoinNetworkAudit.isState(packet.action()) || StrongSlapWorkflowNetworkAudit.isState(packet.action()) || StrongSlapInputNetworkAudit.isState(packet.action()) || NormalFacingNetworkAudit.isState(packet.action()) || PerfectDapNetworkAudit.isState(packet.action()) || ReadyChargeNetworkAudit.isState(packet.action()) || FacingDapNetworkAudit.isState(packet.action()) || CleanDapNetworkAudit.isState(packet.action()) || FlairNetworkAudit.isState(packet.action()) || OrdinaryDapNetworkAudit.isState(packet.action()) || QteNetworkAudit.isState(packet.action()) || PosePacketNetworkAudit.isState(packet.action()) || ChargedDapNetworkAudit.isState(packet.action()) || Set.of("mounted", "released", "shielded", "spinning", "spun_down", "bros", "bros_ended",
                    "handspin", "handspin_ended", "handshake_armed", "handshake", "handshake_move", "handshake_ended",
                    "buried", "bury_ended", "bury_rescued").contains(packet.action())) {
                pending = packet;
                pendingTicks = 0;
            } else commands.addLast(packet);
        });
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE, (packet, context) -> {
            ServerPlayer player = context.player();
            if (!packet.success()) {
                if (packet.detail().startsWith("handspin")) System.out.println("[Hand Spin Audit] Failure server gates: " + HandSpinAudit.serverDetail(context.server()));
                throw new AssertionError("Client " + player.getName().getString() + ": " + packet.detail());
            }
            if (packet.step() == 0) {
                ready.add(player.getUUID());
                System.out.println("[Network Audit] Ready: " + player.getName().getString());
            } else if (packet.step() == step) {
                acknowledged.add(player.getUUID());
                System.out.println("[Network Audit] Verified step " + step + " on " + player.getName().getString() + ": " + packet.detail());
            }
        });
    }

    private static void clientTick(Minecraft client) {
        StrongQteTimingAudit.install();
        client.options.pauseOnLostFocus = false;
        if (++clientTicks > 6000) throw new AssertionError("Network audit timed out; step=" + step + ", pending=" + pending);
        StrongSlapRejoinNetworkAudit.clientTick(client);
        StrongSlapWorldSwitchAudit.clientTick(client);
        if (client.player == null || client.level == null) return;
        QteNetworkAudit.clientTick();
        StrongSlapInputNetworkAudit.clientTick();
        StrongSlapWorkflowNetworkAudit.clientTick(client);
        OrdinarySlapNetworkAudit.clientTick(client);
        if (HOST && !listening && client.getSingleplayerServer() != null) {
            listening = true;
            client.getSingleplayerServer().execute(() -> {
                try {
                    var server = client.getSingleplayerServer();
                    server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), PORT);
                    System.out.println("[Network Audit] Listening on loopback port " + PORT);
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) {
            sentReady = true;
            ClientPlayNetworking.send(new Reply(0, true, "ready"));
        }
        boolean command = !commands.isEmpty();
        if (!command && pending == null) return;
        if (command) commandTicks++; else { pendingTicks++; commandTicks = 0; }
        var request = command ? commands.getFirst() : pending;
        HandSpinAudit.client(client, request.action());
        if (!command) FlairNetworkAudit.clientTick(request.action());
        var holder = client.level.getPlayerByUUID(request.holder());
        var rider = client.level.getPlayerByUUID(request.rider());
        if (request.action().equals("finish")) {
            System.out.println("[Network Audit] COMPLETE on " + (HOST ? "host" : "guest"));
            client.stop();
            commands.removeFirst();
            return;
        }
        if (StrongSlapWorldSwitchAudit.command(client, request.action())) {
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (OrdinarySlapNetworkAudit.command(client, request.action()) || StrongSlapRejoinNetworkAudit.command(client, request.action()) || StrongSlapWorkflowNetworkAudit.command(client, request.action()) || StrongSlapInputNetworkAudit.command(request.action()) || NormalFacingNetworkAudit.command(client, request.action(), request.holder(), request.rider()) || PerfectDapNetworkAudit.command(client, request.action()) || ReadyChargeNetworkAudit.command(client, request.action()) || FacingDapNetworkAudit.command(request.action()) || FlairNetworkAudit.command(request.action()) || QteNetworkAudit.command(client, request.action()) || PosePacketNetworkAudit.command(client, request.action(), request.holder(), request.rider())
                || ChargedDapNetworkAudit.command(request.action())) {
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (request.action().equals("dismount")) {
            if (commandTicks <= 10) client.getConnection().send(new ServerboundPlayerInputPacket(
                    new Input(false, false, false, false, false, true, false)));
            else {
                client.getConnection().send(new ServerboundPlayerInputPacket(Input.EMPTY));
                commands.removeFirst(); commandTicks = 0;
            }
            return;
        }
        if (request.action().equals("shield")) {
            ClientPlayNetworking.send(new GrabNetworking.ShieldTogglePayload());
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (request.action().equals("drop")) {
            ClientPlayNetworking.send(new GrabNetworking.DropRequestPayload());
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (request.action().equals("escape")) {
            ClientPlayNetworking.send(new GrabNetworking.EscapeRequestPayload());
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (request.action().equals("handshake_arm")) {
            ClientPlayNetworking.send(new com.cooptest.HighFiveHandler.HighFiveRequestPayload());
            ClientPlayNetworking.send(new com.cooptest.highfive.HighFiveShakeHandler.ShakeArmTogglePayload());
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (request.action().equals("handshake_w") || request.action().equals("handshake_s")) {
            client.options.keyUp.setDown(request.action().equals("handshake_w"));
            client.options.keyDown.setDown(request.action().equals("handshake_s"));
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        if (request.action().equals("bury_jump")) {
            client.options.keyJump.setDown(commandTicks <= 5);
            if (commandTicks > 5) { commands.removeFirst(); commandTicks = 0; }
            return;
        }
        if (request.action().equals("bury_mine")) {
            client.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
                net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                new BlockPos(1, 80, 0), net.minecraft.core.Direction.UP, 0));
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        CustomPacketPayload move = switch (request.action()) {
            case "spin_yeet" -> new com.cooptest.meme.SpinYeetGrabPayload(request.rider());
            case "yeet" -> new com.cooptest.meme.SpinYeetReleasePayload();
            case "bros_arm" -> new com.cooptest.bros.BrosPayloads.Arm(true);
            case "bros_end" -> com.cooptest.bros.BrosPayloads.End.INSTANCE;
            case "handspin_hold" -> new com.cooptest.spin.HandSpinHandler.HandSpinFHoldPayload(true);
            case "handspin_release" -> new com.cooptest.spin.HandSpinHandler.HandSpinFHoldPayload(false);
            case "handshake_end" -> new com.cooptest.highfive.HighFiveShakeHandler.ShakeEndKeyPayload();
            default -> null;
        };
        if (move != null) {
            ClientPlayNetworking.send(move);
            commands.removeFirst(); commandTicks = 0;
            return;
        }
        boolean matched = false;
        int minimumTicks = StrongSlapInputNetworkAudit.isState(request.action()) ? 2
                : NormalFacingNetworkAudit.isState(request.action()) ? NormalFacingNetworkAudit.minimumTicks(request.action())
                : PerfectDapNetworkAudit.isState(request.action()) ? PerfectDapNetworkAudit.minimumTicks(request.action())
                : ReadyChargeNetworkAudit.isState(request.action()) ? ReadyChargeNetworkAudit.minimumTicks(request.action())
                : FacingDapNetworkAudit.isState(request.action()) ? FacingDapNetworkAudit.minimumTicks(request.action())
                : CleanDapNetworkAudit.isState(request.action()) ? CleanDapNetworkAudit.minimumTicks(request.action())
                : FlairNetworkAudit.isState(request.action()) ? FlairNetworkAudit.minimumTicks(request.action())
                : OrdinaryDapNetworkAudit.isState(request.action()) ? OrdinaryDapNetworkAudit.minimumTicks(request.action())
                : QteNetworkAudit.isState(request.action()) ? QteNetworkAudit.minimumTicks(request.action())
                : PosePacketNetworkAudit.isState(request.action()) ? PosePacketNetworkAudit.minimumTicks(request.action())
                : ChargedDapNetworkAudit.isState(request.action()) ? ChargedDapNetworkAudit.minimumTicks(request.action())
                : request.action().equals("handspin") ? 80 : request.action().equals("handshake") ? 14 : 5;
        if (holder != null && rider != null && pendingTicks >= minimumTicks) {
            boolean maps = GrabClientState.isHolding(request.holder()) && GrabClientState.isBeingHeld(request.rider());
            matched = StrongSlapWorldSwitchAudit.isState(request.action()) ? StrongSlapWorldSwitchAudit.matches(client, request.action())
                : OrdinarySlapNetworkAudit.isState(request.action()) ? OrdinarySlapNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : StrongSlapRejoinNetworkAudit.isState(request.action()) ? StrongSlapRejoinNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : StrongSlapWorkflowNetworkAudit.isState(request.action()) ? StrongSlapWorkflowNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : StrongSlapInputNetworkAudit.isState(request.action()) ? StrongSlapInputNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : NormalFacingNetworkAudit.isState(request.action()) ? NormalFacingNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : PerfectDapNetworkAudit.isState(request.action()) ? PerfectDapNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : ReadyChargeNetworkAudit.isState(request.action()) ? ReadyChargeNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : FacingDapNetworkAudit.isState(request.action()) ? FacingDapNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : CleanDapNetworkAudit.isState(request.action()) ? CleanDapNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : FlairNetworkAudit.isState(request.action()) ? FlairNetworkAudit.matches(client, request.action())
                : OrdinaryDapNetworkAudit.isState(request.action()) ? OrdinaryDapNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : QteNetworkAudit.isState(request.action()) ? QteNetworkAudit.matches(request.action())
                : PosePacketNetworkAudit.isState(request.action())
                ? PosePacketNetworkAudit.matches(client, request.action(), request.holder(), request.rider())
                : ChargedDapNetworkAudit.isState(request.action())
                ? ChargedDapNetworkAudit.matches(client, request.action(), request.holder(), request.rider()) : switch (request.action()) {
                case "mounted" -> rider.getVehicle() == holder && holder.hasPassenger(rider) && maps
                        && PoseNetworking.poseStates.get(request.holder()) == PoseState.GRAB_HOLDING
                        && PoseNetworking.poseStates.get(request.rider()) == PoseState.GRABBED;
                case "released" -> !rider.isPassenger() && !holder.hasPassenger(rider)
                        && !GrabClientState.isHolding(request.holder()) && !GrabClientState.isBeingHeld(request.rider())
                        && PoseNetworking.poseStates.getOrDefault(request.holder(), PoseState.NONE) == PoseState.NONE
                        && PoseNetworking.poseStates.getOrDefault(request.rider(), PoseState.NONE) == PoseState.NONE;
                case "shielded" -> rider.isPassenger() && rider.getVehicle() != holder && maps;
                case "spinning" -> com.cooptest.client.CoopAnimationHandler.getAnimState(request.holder())
                        == com.cooptest.client.CoopAnimationHandler.AnimState.SPIN_YEET_GRABBER
                        && com.cooptest.client.CoopAnimationHandler.getAnimState(request.rider())
                        == com.cooptest.client.CoopAnimationHandler.AnimState.SPIN_YEET_GRABBED
                        && (HOST ? com.cooptest.meme.SpinYeetClientHandler.getCameraRoll() == 0
                                : com.cooptest.meme.SpinYeetClientHandler.getCameraRoll() > 0);
                case "spun_down" -> com.cooptest.meme.SpinYeetClientHandler.getCameraRoll() == 0
                        && com.cooptest.client.CoopAnimationHandler.getAnimState(request.holder())
                        == com.cooptest.client.CoopAnimationHandler.AnimState.NONE;
                case "bros" -> com.cooptest.bros.client.BrosClientHandler.isEngaged();
                case "bros_ended" -> !com.cooptest.bros.client.BrosClientHandler.isEngaged();
                case "handspin" -> com.cooptest.spin.client.HandSpinClientHandler.isLocalPlayerSpinning()
                        && com.cooptest.spin.client.HandSpinRenderSync.isActive();
                case "handspin_ended" -> !com.cooptest.spin.client.HandSpinClientHandler.isLocalPlayerSpinning()
                        && !com.cooptest.spin.client.HandSpinRenderSync.isActive();
                case "handshake_armed" -> com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerArmed();
                case "handshake" -> com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerInHandshake();
                case "handshake_move" -> com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerInHandshake()
                        && handshakeStreak() >= 1
                        && Set.of(com.cooptest.client.CoopAnimationHandler.AnimState.SHAKE_UP_DOWN,
                                com.cooptest.client.CoopAnimationHandler.AnimState.SHAKE_DOWN_UP)
                        .contains(com.cooptest.client.CoopAnimationHandler.getAnimState(client.player.getUUID()));
                case "handshake_ended" -> !com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerInHandshake()
                        && !com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerArmed()
                        && com.cooptest.client.CoopAnimationHandler.getAnimState(client.player.getUUID())
                        == com.cooptest.client.CoopAnimationHandler.AnimState.NONE;
                case "buried" -> com.cooptest.slap.client.SlapBuryClient.isBuried() == !HOST && rider.getY() < 80.25;
                case "bury_ended" -> !com.cooptest.slap.client.SlapBuryClient.isBuried() && rider.getY() >= 80.9;
                case "bury_rescued" -> !com.cooptest.slap.client.SlapBuryClient.isBuried()
                        && client.level.getBlockState(new BlockPos(1, 80, 0)).isAir();
                default -> throw new IllegalArgumentException(request.action());
            };
        }
        if (matched || pendingTicks > StrongSlapRejoinNetworkAudit.timeoutTicks(request.action())) {
            if (matched && StrongSlapWorkflowNetworkAudit.isState(request.action()))
                StrongSlapWorkflowNetworkAudit.verifyMovement(client, request.action(), request.holder());
            if (matched && StrongSlapInputNetworkAudit.isState(request.action()))
                StrongSlapInputNetworkAudit.verifyMovement(client, request.action(), request.holder());
            if (matched && Set.of("handshake", "handshake_ended", "bros", "bros_ended", "handspin", "handspin_ended", "charge_recovered", "clean_hit", "clean_recovered", "clean_cancelled", "clean_retained", "facing_started", "facing_impact", "facing_recovered", "facing_cancelled", "facing_retained", "ready_charge", "ready_guarded", "ready_recovered", "ready_rejected", "ready_grab_released", "perfect_hit", "perfect_recovered", "perfect_cancelled", "perfect_retained", "normal_hit", "normal_loop", "normal_ending", "normal_recovered", "normal_cancelled", "normal_retained").contains(request.action())) {
                client.options.keyUp.setDown(true);
                client.player.input.tick();
                boolean frozen = !client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false);
                client.player.input.tick();
                boolean expectedFreeze = Set.of("handshake", "bros", "handspin", "clean_hit", "facing_started", "facing_impact", "perfect_hit", "normal_hit", "normal_loop").contains(request.action());
                if (frozen != expectedFreeze) throw new AssertionError("Cooperative movement freeze did not follow session state: " + request.action());
                System.out.println("[Network Audit] Cooperative movement freeze verified: " + request.action());
            }
            if (matched && request.action().equals("handshake_move")) {
                client.options.keyUp.setDown(false);
                client.options.keyDown.setDown(false);
            }
            String detail = request.action() + "; holder=" + holder + "; rider=" + rider
                    + "; vehicle=" + (rider == null ? null : rider.getVehicle())
                    + "; maps=" + GrabClientState.isHolding(request.holder()) + "/" + GrabClientState.isBeingHeld(request.rider());
            if (ChargedDapNetworkAudit.isState(request.action())) detail += "; " + ChargedDapNetworkAudit.detail(client, request.holder(), request.rider());
            if (PosePacketNetworkAudit.isState(request.action())) detail += "; " + PosePacketNetworkAudit.detail(request.holder(), request.rider());
            if (QteNetworkAudit.isState(request.action())) detail += "; " + QteNetworkAudit.detail();
            if (OrdinaryDapNetworkAudit.isState(request.action())) detail += "; " + OrdinaryDapNetworkAudit.detail(request.holder(), request.rider());
            if (FlairNetworkAudit.isState(request.action())) detail += "; " + FlairNetworkAudit.detail();
            if (CleanDapNetworkAudit.isState(request.action())) detail += "; " + CleanDapNetworkAudit.detail(client, request.holder(), request.rider());
            if (FacingDapNetworkAudit.isState(request.action())) detail += "; " + FacingDapNetworkAudit.detail(client, request.holder(), request.rider());
            if (ReadyChargeNetworkAudit.isState(request.action())) detail += "; " + ReadyChargeNetworkAudit.detail(client, request.holder(), request.rider());
            if (PerfectDapNetworkAudit.isState(request.action())) detail += "; " + PerfectDapNetworkAudit.detail(client, request.holder(), request.rider());
            if (NormalFacingNetworkAudit.isState(request.action())) detail += "; " + NormalFacingNetworkAudit.detail(client, request.holder(), request.rider());
            if (StrongSlapInputNetworkAudit.isState(request.action())) detail += "; " + StrongSlapInputNetworkAudit.detail(client, request.holder(), request.rider());
            if (OrdinarySlapNetworkAudit.isState(request.action())) detail += "; " + OrdinarySlapNetworkAudit.detail(client, request.holder(), request.rider());
            if (StrongSlapWorkflowNetworkAudit.isState(request.action())) detail += "; " + StrongSlapWorkflowNetworkAudit.detail(client, request.holder(), request.rider());
            if (StrongSlapRejoinNetworkAudit.isState(request.action())) detail += "; " + StrongSlapRejoinNetworkAudit.detail(client);
            if (StrongSlapWorldSwitchAudit.isState(request.action())) detail += "; " + StrongSlapWorldSwitchAudit.detail(client);
            if (request.action().equals("handspin") || request.action().equals("handspin_ended")) detail += "; " + HandSpinAudit.clientDetail(client);
            ClientPlayNetworking.send(new Reply(request.step(), matched, detail));
            if (!matched) throw new AssertionError(detail);
            pending = null;
        }
    }

    private static void serverTick(MinecraftServer server) {
        StrongQteTimingAudit.serverTick();
        HandSpinAudit.server(server, step);
        if (StrongSlapWorldSwitchAudit.serverTick(server)) return;
        StrongSlapRejoinNetworkAudit.serverTick(server);
        if (!listening || server.getPlayerList().getPlayerCount() < 2) return;
        CleanDapNetworkAudit.tick(step, holderId, riderId);
        FacingDapNetworkAudit.tick(step, holderId, riderId);
        PerfectDapNetworkAudit.tick(step, holderId, riderId);
        if (++ticks > (StrongSlapRejoinNetworkAudit.enabled() ? 6000 : 4000)) throw new AssertionError("Server network audit timed out at step " + step);
        if (step == 0) {
            var holder = server.getPlayerList().getPlayerByName("AuditHost");
            var rider = server.getPlayerList().getPlayerByName("AuditGuest");
            if (holder == null || rider == null || !ready.contains(holder.getUUID()) || !ready.contains(rider.getUUID())) return;
            holderId = holder.getUUID(); riderId = rider.getUUID();
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                holder.level().setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            }
            prepare(server);
            delay = 40;
            step = -1;
            return;
        }
        if (delay-- > 0) return;
        if (step == -1) {
            if (StrongSlapWorldSwitchAudit.enabled()) {
                StrongSlapWorkflowNetworkAudit.begin(server, holderId, riderId);
                return;
            }
            if (OrdinarySlapNetworkAudit.enabled()) OrdinarySlapNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.flairOnlyAudit")) FlairNetworkAudit.begin(server, holderId, riderId);
            else if (StrongSlapRejoinNetworkAudit.enabled() || Boolean.getBoolean("coopmoves.strongWorkflowOnlyAudit")) StrongSlapWorkflowNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.strongInputOnlyAudit")) StrongSlapInputNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.normalOnlyAudit")) NormalFacingNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.perfectOnlyAudit")) PerfectDapNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.readyOnlyAudit")) ReadyChargeNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.facingOnlyAudit")) FacingDapNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.cleanOnlyAudit")) CleanDapNetworkAudit.begin(server, holderId, riderId);
            else if (Boolean.getBoolean("coopmoves.chargedOnlyAudit")) ChargedDapNetworkAudit.begin(server, holderId, riderId);
            else { mount(server); expect(server, 1, "mounted"); }
            return;
        }
        if (acknowledged.size() != 2) return;
        switch (step) {
            case 1 -> {
                command(server, riderId, "dismount");
                delay = 30;
                expect(server, 2, "released");
            }
            case 2 -> {
                assertReleased(server);
                System.out.println("[Network Audit] Vanilla rider dismount reached both independent clients");
                prepare(server); mount(server);
                command(server, holderId, "shield");
                expect(server, 3, "shielded");
                delay = 30;
            }
            case 3 -> { command(server, holderId, "shield"); expect(server, 4, "mounted"); }
            case 4 -> { command(server, holderId, "drop"); expect(server, 5, "released"); }
            case 5 -> {
                assertReleased(server); prepare(server); mount(server);
                command(server, riderId, "escape"); expect(server, 6, "released");
            }
            case 6 -> {
                assertReleased(server);
                prepare(server);
                com.cooptest.CoopMovesConfig.get().noGriefMode = true;
                command(server, holderId, "spin_yeet");
                expect(server, 7, "spinning");
            }
            case 7 -> {
                if (!com.cooptest.meme.SpinYeetHandler.isCurrentlyGrabbed(riderId)) throw new AssertionError("Spin Yeet server pairing missing");
                command(server, holderId, "yeet"); expect(server, 8, "spun_down");
            }
            case 8 -> {
                if (com.cooptest.meme.SpinYeetHandler.isCurrentlyGrabbed(riderId)) throw new AssertionError("Spin Yeet pairing survived release");
                com.cooptest.PlayerCleanupHandler.cleanup(server.getPlayerList().getPlayer(riderId));
                prepare(server);
                command(server, holderId, "bros_arm"); command(server, riderId, "bros_arm");
                expect(server, 9, "bros");
            }
            case 9 -> {
                if (!com.cooptest.bros.BrosHandler.isEngaged(holderId) || !com.cooptest.bros.BrosHandler.isEngaged(riderId)) {
                    throw new AssertionError("Bros server pairing missing");
                }
                command(server, holderId, "bros_end"); expect(server, 10, "bros_ended");
            }
            case 10 -> {
                prepare(server);
                for (var id : new UUID[]{holderId, riderId}) {
                    var player = server.getPlayerList().getPlayer(id);
                    player.connection.teleport(player.getX(), player.getY(), player.getZ(), id.equals(holderId) ? -90 : 90, 0);
                    PoseNetworking.broadcastPoseChange(server, id, PoseState.GRAB_READY);
                    command(server, id, "handspin_hold");
                }
                expect(server, 11, "handspin");
            }
            case 11 -> {
                if (!com.cooptest.spin.HandSpinHandler.isInSession(holderId) || !com.cooptest.spin.HandSpinHandler.isInSession(riderId)) {
                    throw new AssertionError("Hand spin server pairing missing");
                }
                command(server, holderId, "handspin_release"); command(server, riderId, "handspin_release");
                expect(server, 12, "handspin_ended");
            }
            case 12 -> {
                if (com.cooptest.spin.HandSpinHandler.isInSession(holderId) || com.cooptest.spin.HandSpinHandler.isInSession(riderId)) {
                    // The server keeps the pair through the end animation after releasing camera control.
                    return;
                }
                if (Boolean.getBoolean("coopmoves.handSpinOnlyAudit")) { finish(server); return; }
                prepare(server);
                for (var id : new UUID[]{holderId, riderId}) {
                    var player = server.getPlayerList().getPlayer(id);
                    com.cooptest.PlayerCleanupHandler.cleanup(player);
                    player.connection.teleport(id.equals(holderId) ? .5 : 4.5, 81, .5, id.equals(holderId) ? -90 : 90, 0);
                    command(server, id, "handshake_arm");
                }
                expect(server, 13, "handshake_armed");
            }
            case 13 -> {
                for (var id : new UUID[]{holderId, riderId}) if (!com.cooptest.highfive.HighFiveShakeHandler.isArmed(id)) throw new AssertionError("Handshake arm state missing on server");
                var rider = server.getPlayerList().getPlayer(riderId);
                rider.connection.teleport(1.8, 81, .5, 90, 0);
                expect(server, 14, "handshake");
            }
            case 14 -> {
                command(server, holderId, "handshake_w");
                command(server, riderId, "handshake_s");
                expect(server, 15, "handshake_move");
            }
            case 15 -> {
                command(server, holderId, "handshake_end");
                expect(server, 16, "handshake_ended");
            }
            case 16 -> {
                for (var id : new UUID[]{holderId, riderId}) if (com.cooptest.highfive.HighFiveShakeHandler.isInHandshake(id)) throw new AssertionError("Handshake cancellation retained partner on server");
                System.out.println("[Network Audit] Directional handshake input, streak, movement freeze and cancellation reached both clients");
                prepare(server);
                var holder = server.getPlayerList().getPlayer(holderId);
                var rider = server.getPlayerList().getPlayer(riderId);
                rider.level().setBlock(new BlockPos(1, 79, 0), Blocks.STONE.defaultBlockState(), 3);
                rider.connection.teleport(1.4, 81, .5, -90, 0);
                holder.connection.teleport(.5, 81.35, .5, -90, 22.4f);
                holder.setOnGround(false);
                if (!com.cooptest.SlapHandler.checkSlapOnRelease(holder, 1000)) throw new AssertionError("Aerial slap entry point rejected the real guest");
                expect(server, 17, "buried");
                delay = 60;
            }
            case 17 -> {
                if (!com.cooptest.slap.SlapBuryHandler.isBuried(riderId)) throw new AssertionError("Aerial slap did not bury its victim on the server");
                command(server, riderId, "bury_jump");
                expect(server, 18, "bury_ended");
            }
            case 18 -> {
                if (com.cooptest.slap.SlapBuryHandler.isBuried(riderId)) throw new AssertionError("Bound jump did not escape buried server state");
                prepare(server);
                com.cooptest.slap.SlapBuryHandler.bury(server.getPlayerList().getPlayer(riderId));
                expect(server, 19, "buried");
            }
            case 19 -> {
                command(server, holderId, "bury_mine");
                expect(server, 20, "bury_rescued");
            }
            case 20 -> {
                if (com.cooptest.slap.SlapBuryHandler.isBuried(riderId)) throw new AssertionError("Mining rescue retained buried server state");
                System.out.println("[Network Audit] Aerial slap burial, bound jump escape and creative mining rescue reached both clients");
                ChargedDapNetworkAudit.begin(server, holderId, riderId);
            }
            default -> {
                if (step >= 21 && step <= 32) ChargedDapNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 33 && step <= 36) PosePacketNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 37 && step <= 43) QteNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 44 && step <= 47) OrdinaryDapNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 48 && step <= 53) FlairNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 54 && step <= 62) CleanDapNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 63 && step <= 72) FacingDapNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 73 && step <= 82) ReadyChargeNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 83 && step <= 92) PerfectDapNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 93 && step <= 103) NormalFacingNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 104 && step <= 107) StrongSlapInputNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 108 && step <= 120) StrongSlapWorkflowNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 121 && step <= 132 && !StrongSlapRejoinNetworkAudit.enabled()) OrdinarySlapNetworkAudit.serverStep(server, step, holderId, riderId);
                else if (step >= 121 && step <= 124) StrongSlapRejoinNetworkAudit.serverStep(server, step, holderId, riderId);
            }
        }
    }

    static void finish(MinecraftServer server) {
        System.out.println("[Network Audit] PASS: " + (StrongSlapRejoinNetworkAudit.enabled() ? "focused earned strong-slap reconnect and full expiry"
            : OrdinarySlapNetworkAudit.heldFishEnabled() ? "focused initially held-fish slap input"
            : Boolean.getBoolean("coopmoves.strongWorkflowOnlyAudit") ? "focused natural six-stage strong-slap workflow"
            : OrdinarySlapNetworkAudit.enabled() ? "focused bound-G weak/front/fish slap workflow"
            : Boolean.getBoolean("coopmoves.chargedOnlyAudit") ? "focused charged dap"
            : "mount, vanilla dismount, shield, drop, escape, Spin Yeet, Bros, hand spin, handshake, slap burial, charged dap, pose protocol, independent QTE and ordinary-dap interruption") + " on two clients");
        command(server, riderId, "finish");
        command(server, holderId, "finish");
        step = 99;
        acknowledged.clear();
    }

    private static int handshakeStreak() {
        try {
            var field = com.cooptest.highfive.client.HighFiveShakeClientHandler.class.getDeclaredField("currentStreak");
            field.setAccessible(true);
            return field.getInt(null);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }

    private static void prepare(MinecraftServer server) {
        for (var id : new UUID[]{holderId, riderId}) {
            var player = server.getPlayerList().getPlayer(id);
            player.setGameMode(GameType.CREATIVE);
            player.setDeltaMovement(0, 0, 0);
            player.connection.teleport(id.equals(holderId) ? .5 : 1.5, 81, .5, 0, 0);
        }
    }

    private static void mount(MinecraftServer server) {
        var holder = server.getPlayerList().getPlayer(holderId);
        var rider = server.getPlayerList().getPlayer(riderId);
        PoseNetworking.broadcastPoseChange(server, holderId, PoseState.GRAB_READY);
        if (!GrabMechanic.tryGrab(holder, rider)) throw new AssertionError("Network audit could not grab the real guest player");
    }

    static void expect(MinecraftServer server, int phase, String action) {
        step = phase;
        acknowledged.clear();
        for (var id : new UUID[]{holderId, riderId}) command(server, id, action);
    }

    static void waitForRejoin(int phase) {
        step = phase;
        acknowledged.clear();
    }

    static boolean acknowledgedByBoth() { return acknowledged.size() == 2; }

    static void command(MinecraftServer server, UUID player, String action) {
        ServerPlayNetworking.send(server.getPlayerList().getPlayer(player), new Request(step, action, holderId, riderId));
    }

    private static void assertReleased(MinecraftServer server) {
        var holder = server.getPlayerList().getPlayer(holderId);
        var rider = server.getPlayerList().getPlayer(riderId);
        if (GrabMechanic.isHolding(holder) || GrabMechanic.isBeingHeld(rider) || rider.isPassenger()) {
            throw new AssertionError("Server retained released grab");
        }
    }

    private record Request(int step, String action, UUID holder, UUID rider) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.step); b.writeUtf(p.action); b.writeUUID(p.holder); b.writeUUID(p.rider);
        }, b -> new Request(b.readVarInt(), b.readUtf(), b.readUUID(), b.readUUID()));
        @Override public Type<Request> type() { return TYPE; }
    }

    private record Reply(int step, boolean success, String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests", "reply"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.ofMember((p, b) -> {
            b.writeVarInt(p.step); b.writeBoolean(p.success); b.writeUtf(p.detail);
        }, b -> new Reply(b.readVarInt(), b.readBoolean(), b.readUtf()));
        @Override public Type<Reply> type() { return TYPE; }
    }
    private NetworkVerification() {}
}
