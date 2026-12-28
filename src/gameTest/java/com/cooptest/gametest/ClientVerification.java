package com.cooptest.gametest;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.client.PlayerPoseSnapshot;
import com.cooptest.blackflash.BlackFlashHandler;
import com.cooptest.client.CoopImpactHandler;
import com.cooptest.client.render.ImpactComposite;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import com.cooptest.platform.MinecraftTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Development-only engine integration scene; excluded from release jars. */
public final class ClientVerification {
    private static final Set<String> captured = new HashSet<>();
    private static int ticks;
    private static boolean prepared;
    private static boolean startupCaptured;
    private static boolean cameraVerified;
    private static int startupTicks;
    private static long buryWaitStarted;
    private static long spinWaitStarted;
    private static final java.util.UUID[] buryFences = {java.util.UUID.randomUUID(), java.util.UUID.randomUUID()};
    private static final java.util.UUID[] spinFences = {java.util.UUID.randomUUID(), java.util.UUID.randomUUID()};
    public static volatile boolean completed;
    public static boolean deferDisconnectToWorldOwner;
    private static final java.util.UUID[] observerPairIds = java.util.stream.IntStream.range(0, 4)
            .mapToObj(index -> java.util.UUID.randomUUID()).toArray(java.util.UUID[]::new);

    public static void tick() {
        if (completed) return;
        var client = Minecraft.getInstance();
        if (StrongSlapDisconnectClientAudit.running()) {
            if (StrongSlapDisconnectClientAudit.tick(client)) {
                completed = true;
                System.out.println("[Client Audit] Completed; captured " + captured);
                if (!Boolean.getBoolean("coopmoves.fixtureKeepsClient")) client.stop();
            }
            return;
        }
        if (client.player == null || client.level == null || client.getSingleplayerServer() == null) {
            if (++startupTicks == 300) {
                System.out.println("[Client Audit] Waiting for world; screen: " + com.cooptest.platform.ClientAccess.screen(client));
                capture(client, "world_load_wait");
            }
            if (startupTicks > 2400) throw new AssertionError("Verification world failed to load within two minutes");
            return;
        }
        if (Boolean.getBoolean("coopmoves.strongDisconnectOnlyAudit")) {
            StrongSlapDisconnectClientAudit.begin(client);
            return;
        }
        if (!prepared) {
            prepared = true;
            client.options.pauseOnLostFocus = false;
            client.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var server = client.getSingleplayerServer();
                var player = server.getPlayerList().getPlayer(id);
                var level = player.level();
                for (var entity : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                        new net.minecraft.world.phys.AABB(-20, 70, -20, 20, 100, 20))) {
                    if (!(entity instanceof net.minecraft.world.entity.player.Player)) entity.discard();
                }
                for (int x = -12; x <= 12; x++) {
                    for (int z = -12; z <= 90; z++) {
                        level.setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    }
                }
                player.setGameMode(GameType.CREATIVE);
                com.cooptest.platform.EntityActions.invulnerable(player, true);
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.cooptest.ModEffects.TODO, 2000));
                player.teleportTo(0.5, 81, 0.5);
                player.setYRot(0);
                player.setXRot(0);
                for (int x : new int[]{-2, 2}) {
                    var mob = MinecraftTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
                    mob.setNoAi(true);
                    com.cooptest.platform.EntityActions.invulnerable(mob, true);
                    mob.snapTo(x + 0.5, 81, 5.5, 180, 0);
                    level.addFreshEntity(mob);
                }
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set day");
                System.out.println("[Client Audit] Scene prepared");
            });
        }
        if ((ticks == 749 || ticks == 769) && !buryDeliveryReady()) return;
        if ((ticks == 653 || ticks == 664) && !spinDeliveryReady()) return;
        ticks++;
        PosePacketClientAudit.tick(client, ticks);
        if (ticks == 60 || ticks == 80) {
            PoseState pose = ticks == 60 ? PoseState.GRAB_READY : PoseState.NONE;
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> PoseNetworking.broadcastPoseChange(client.getSingleplayerServer(), id, pose));
        }
        if (ticks == 70) {
            verifyClientReceivers();
            var state = client.getEntityRenderDispatcher().extractEntity(client.player, 1);
            var snapshot = com.cooptest.platform.RenderData.get(state, PlayerPoseSnapshot.KEY);
            if (snapshot == null || snapshot.pose() != PoseState.GRAB_READY) {
                throw new AssertionError("Player pose snapshot was not retained after native render-state reset: " + snapshot);
            }
            if (!com.zigythebird.playeranim.animation.PlayerAnimResources.hasAnimation(
                    com.cooptest.client.CoopAnimationHandler.BLACK_FLASH_DAP_ANIM)) {
                throw new AssertionError("Black Flash animation is missing from the runtime PAL registry");
            }
            System.out.println("[Client Audit] Native player snapshot and runtime Black Flash animation verified");
            capture(client, "grab_ready");
        }
        if (ticks == 75) verifyInheritedClothing(client);
        if (ticks == 90) capture(client, "baseline");
        if (ticks == 100) {
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                PoseNetworking.broadcastAnimState(player, 135);
            });
        }
        if (ticks == 110) capture(client, "blackflash_animation");
        if (ticks == 115) {
            com.cooptest.platform.ClientAccess.setScreen(client,
                    new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(
                            client.player, client.player.connection.enabledFeatures(), false));
        }
        if (ticks == 120) {
            if (!(com.cooptest.platform.ClientAccess.screen(client)
                    instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen)) {
                throw new AssertionError("Creative inventory failed to open");
            }
            capture(client, "creative_inventory");
            System.out.println("[Client Audit] Creative inventory opened and rendered");
        }
        if (ticks == 125) {
            client.player.closeContainer();
            com.cooptest.platform.ClientAccess.setScreen(client, null);
        }
        if (ticks >= 140 && ticks <= 440 && (ticks - 140) % 60 == 0) {
            int kind = (ticks - 140) / 60;
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                BlackFlashHandler.fire(player.level(), new Vec3(.5, 82.2, 3.5), 81, new Vec3(0, 0, 1), kind);
            });
        }
        if (ticks == 500 || ticks == 540) {
            if (ticks == 500) com.cooptest.client.CoopChromaHandler.start();
            else com.cooptest.client.CoopRadialBlurHandler.start();
            CoopImpactHandler.start(new CoopImpactHandler.FrameType[]{CoopImpactHandler.FrameType.WHITE,
                    CoopImpactHandler.FrameType.BLACK}, 100, true);
        }
        if (ticks == 580) {
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                var cfg = com.cooptest.blackflash.BlackFlashConfig.get();
                boolean requiresPlayer = cfg.slideRequiresYeetedPlayer;
                try {
                    cfg.slideRequiresYeetedPlayer = false;
                    com.cooptest.blackflash.BlackFlashTodo.onSwap(player, player, true, Vec3.ZERO);
                } finally { cfg.slideRequiresYeetedPlayer = requiresPlayer; }
            });
        }
        if (ticks == 590 || ticks == 600 || ticks == 610) capture(client, "todo_slide_" + ticks);
        if (ticks == 620) {
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> com.cooptest.blackflash.BlackFlashTodo.cleanup(
                    client.getSingleplayerServer().getPlayerList().getPlayer(id)));
        }
        if (ticks == 640 && com.cooptest.blackflash.BlackFlashSlideClient.isSliding()) {
            throw new AssertionError("Todo slide cancellation did not reach the client");
        }
        if (ticks == 650 || ticks == 655) {
            boolean begin = ticks == 650;
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                if (begin) {
                    com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.meme.SpinYeetStartPayload(java.util.UUID.randomUUID(), id));
                    com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.meme.SpinYeetCameraPayload(25));
                } else {
                    com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.meme.SpinYeetEndPayload(id, false));
                }
                com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.DapFusionHandler.FusionFusedPayload(begin));
                if (!begin) com.cooptest.platform.ServerPlayNetworking.send(player, new PoseNetworking.ChargeSyncPayload(spinFences[1], -1f));
            });
        }
        if (ticks == 651) {
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                var other = java.util.UUID.randomUUID();
                com.cooptest.platform.ServerPlayNetworking.send(player,
                        new com.cooptest.meme.SpinYeetStartPayload(java.util.UUID.randomUUID(), other));
                com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.meme.SpinYeetEndPayload(other, false));
                com.cooptest.platform.ServerPlayNetworking.send(player, new PoseNetworking.ChargeSyncPayload(spinFences[0], -1f));
            });
        }
        if (ticks == 654 && (com.cooptest.meme.SpinYeetClientHandler.getCameraRoll() != 25
                || !com.cooptest.client.FusionClientHandler.isFused)) {
            throw new AssertionError("Spin Yeet / fusion control messages did not reach their client handlers");
        }
        if (ticks == 665) {
            if (com.cooptest.meme.SpinYeetClientHandler.getCameraRoll() != 0 || com.cooptest.client.FusionClientHandler.isFused) {
                throw new AssertionError("Spin Yeet / fusion cancellation did not reset the client");
            }
            System.out.println("[Client Audit] Spin Yeet / fusion control and cancellation delivery verified");
        }
        if (ticks == 670 || ticks == 671) {
            var id = client.player.getUUID();
            boolean both = ticks == 670;
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                for (int pair = 0; pair < (both ? 2 : 1); pair++) {
                    com.cooptest.platform.ServerPlayNetworking.send(player,
                            new com.cooptest.spin.HandSpinHandler.HandSpinObserverPayload(observerPairIds[pair * 2],
                                    observerPairIds[pair * 2 + 1], 0, 81, 0, pair, .1, 0, 0));
                }
            });
        }
        if (ticks == 674) {
            try {
                var field = com.cooptest.spin.client.HandSpinRenderSync.class.getDeclaredField("tracks");
                field.setAccessible(true);
                if (((java.util.Map<?, ?>)field.get(null)).size() != 2) throw new AssertionError("Concurrent hand-spin observer tracks overwrote each other");
            } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
        }
        if (ticks == 685) {
            if (com.cooptest.spin.client.HandSpinRenderSync.isActive()) throw new AssertionError("Stale hand-spin observer track survived expiry");
            System.out.println("[Client Audit] Concurrent hand-spin observer tracks and expiry verified");
        }
        if (ticks == 690 || ticks == 720) {
            boolean active = ticks == 690;
            if (active) client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            var id = client.player.getUUID();
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.highfive.HighFiveShakeHandler.ShakeSessionPayload(active));
                if (active) {
                    com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.highfive.HighFiveShakeHandler.ShakeResultPayload(true, true, 7));
                    com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.highfive.HighFiveShakeHandler.ShakeKeyPressPayload(id, player.getName().getString(), 1));
                    com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.highfive.HighFiveShakeHandler.ShakeAnimStartPayload(2000, System.currentTimeMillis()));
                }
                com.cooptest.PoseNetworking.broadcastAnimState(player, active
                        ? com.cooptest.client.CoopAnimationHandler.AnimState.SHAKE_UP_DOWN.ordinal() : 0);
            });
        }
        if (ticks == 700) capture(client, "handshake_hud");
        if (ticks == 710 && (!com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerInHandshake()
                || com.cooptest.client.CoopAnimationHandler.getAnimState(client.player.getUUID())
                != com.cooptest.client.CoopAnimationHandler.AnimState.SHAKE_UP_DOWN)) {
            throw new AssertionError("Handshake HUD/control packets did not reach the client");
        }
        if (ticks == 710) {
            var controller = (com.zigythebird.playeranim.animation.PlayerAnimationController)
                    com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer(client.player,
                            com.cooptest.client.CoopAnimationHandler.ANIMATION_LAYER_ID);
            var animation = controller.getCurrentAnimationInstance();
            if (!controller.isActive() || animation == null || !animation.getNameOrId().contains("shake_up_down")) {
                throw new AssertionError("PAL did not actually play the handshake animation: " + animation);
            }
            System.out.println("[Client Audit] PAL handshake animation instance verified: " + animation.getNameOrId());
        }
        if (ticks == 735) {
            if (com.cooptest.highfive.client.HighFiveShakeClientHandler.isLocalPlayerInHandshake()) throw new AssertionError("Handshake HUD survived cancellation");
            System.out.println("[Client Audit] Handshake HUD, animation and cancellation packets verified");
        }
        if (ticks == 740 || ticks == 760) {
            boolean buried = ticks == 740;
            var id = client.player.getUUID();
            var fence = buryFences[buried ? 0 : 1];
            client.getSingleplayerServer().execute(() -> {
                var player = client.getSingleplayerServer().getPlayerList().getPlayer(id);
                com.cooptest.platform.ServerPlayNetworking.send(player, new com.cooptest.slap.SlapBuryHandler.BuryStatePayload(buried, 2000));
                com.cooptest.platform.ServerPlayNetworking.send(player, new PoseNetworking.ChargeSyncPayload(fence, -1f));
                System.out.println("[Client Audit] Sent slap-bury state and native fence: " + buried);
            });
        }
        if (ticks == 750 || ticks == 770) verifyBuriedControls(client, ticks == 750);
        if (ticks == 800) {
            StrongSlapDisconnectClientAudit.begin(client);
        }
    }

    public static boolean readyForOwnedDisconnect() { return StrongSlapDisconnectClientAudit.readyForOwnedClose(); }

    public static void completeOwnedDisconnect() {
        if (!readyForOwnedDisconnect()) throw new AssertionError("Strong disconnect fence was not ready before closing its owner");
        StrongSlapDisconnectClientAudit.verifyDisconnected(Minecraft.getInstance());
        completed = true;
        System.out.println("[Client Audit] Completed; captured " + captured);
    }

    private static boolean buryDeliveryReady() {
        var fence = buryFences[ticks == 749 ? 0 : 1];
        if (PoseNetworking.chargeProgress.getOrDefault(fence, 0f) == -1f) {
            PoseNetworking.chargeProgress.remove(fence);
            buryWaitStarted = 0;
            System.out.println("[Client Audit] Slap-bury native delivery fence observed: " + (ticks == 749));
            return true;
        }
        if (buryWaitStarted == 0) buryWaitStarted = System.nanoTime();
        if (System.nanoTime() - buryWaitStarted > java.util.concurrent.TimeUnit.SECONDS.toNanos(10))
            throw new AssertionError("Slap-bury native delivery fence did not arrive within ten seconds; actual="
                + com.cooptest.slap.client.SlapBuryClient.isBuried());
        return false;
    }

    private static boolean spinDeliveryReady() {
        boolean started = ticks == 653;
        var fence = spinFences[started ? 0 : 1];
        if (PoseNetworking.chargeProgress.getOrDefault(fence, 0f) == -1f) {
            PoseNetworking.chargeProgress.remove(fence);
            spinWaitStarted = 0;
            System.out.println("[Client Audit] Spin Yeet / fusion native delivery fence observed: " + started);
            return true;
        }
        if (spinWaitStarted == 0) spinWaitStarted = System.nanoTime();
        if (System.nanoTime() - spinWaitStarted > java.util.concurrent.TimeUnit.SECONDS.toNanos(10))
            throw new AssertionError("Spin Yeet / fusion delivery fence did not arrive; roll="
                + com.cooptest.meme.SpinYeetClientHandler.getCameraRoll() + "; fused=" + com.cooptest.client.FusionClientHandler.isFused);
        return false;
    }

    private static void verifyInheritedClothing(Minecraft client) {
        var state = (net.minecraft.client.renderer.entity.state.AvatarRenderState)client.getEntityRenderDispatcher().extractEntity(client.player, 1);
        var original = com.cooptest.platform.RenderData.get(state, PlayerPoseSnapshot.KEY);
        var id = java.util.UUID.randomUUID();
        try {
            for (boolean slim : new boolean[]{false, true}) for (int scenario = 0; scenario < 3; scenario++) {
                var mesh = net.minecraft.client.model.player.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, slim);
                var model = new net.minecraft.client.model.player.PlayerModel(
                    net.minecraft.client.model.geom.builders.LayerDefinition.create(mesh, 64, 64).bakeRoot(), slim);
                if (model.rightArm.getChild("right_sleeve") != model.rightSleeve
                        || model.body.getChild("jacket") != model.jacket) throw new AssertionError("Clothing no longer inherits its body-part transforms");
                var poses = new java.util.IdentityHashMap<net.minecraft.client.model.geom.ModelPart, net.minecraft.client.model.geom.PartPose>();
                for (var part : java.util.List.of(model.rightSleeve, model.leftSleeve, model.rightPants,
                        model.leftPants, model.jacket, model.hat)) poses.put(part, part.storePose());
                com.cooptest.platform.RenderData.set(state, PlayerPoseSnapshot.KEY, new PlayerPoseSnapshot(id, false, false,
                    false, false, false, 0, false, scenario == 0 ? PoseState.GRABBED : PoseState.NONE,
                    scenario == 1, true, scenario == 2, 0, -1, -1, -1, 0, 0,
                    com.cooptest.client.CoopAnimationHandler.AnimState.NONE));
                model.setupAnim(state);
                poses.forEach((part, before) -> {
                    if (!part.storePose().equals(before)) throw new AssertionError("Player pose applied a second transform to inherited clothing");
                });
            }
            System.out.println("[Client Audit] Wide/slim inherited clothing transforms verified for grabbed, thrown and raised-hand poses");
        } finally {
            com.cooptest.platform.RenderData.set(state, PlayerPoseSnapshot.KEY, original);
            com.cooptest.ArmPoseTracker.lastPose.remove(id);
        }
    }

    private static void verifyBuriedControls(Minecraft client, boolean buried) {
        if (com.cooptest.slap.client.SlapBuryClient.isBuried() != buried) throw new AssertionError("Slap-bury state packet did not arrive");
        var player = client.player;
        client.options.keyUp.setDown(true);
        player.input.tick();
        if (player.input.keyPresses.forward() == buried) throw new AssertionError("Slap-bury movement freeze did not follow state");
        client.options.keyUp.setDown(false);
        player.input.tick();
        var position = player.position();
        var motion = player.getDeltaMovement();
        var probe = net.minecraft.core.BlockPos.containing(position.x, position.y + 4, position.z);
        var originals = new java.util.HashMap<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var pos : java.util.List.of(probe, probe.north(), probe.south(), probe.east(), probe.west())) {
            originals.put(pos, client.level.getBlockState(pos));
            client.level.setBlock(pos, (pos.equals(probe) ? net.minecraft.world.level.block.Blocks.STONE
                : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 3);
        }
        try {
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(probe));
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            var method = net.minecraft.client.player.LocalPlayer.class.getDeclaredMethod("moveTowardsClosestSpace", double.class, double.class);
            method.setAccessible(true);
            method.invoke(player, player.getX(), player.getZ());
            if ((player.getDeltaMovement().horizontalDistanceSqr() == 0) != buried) throw new AssertionError("Buried push-out suppression or vanilla recovery failed");
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
        finally {
            originals.forEach((pos, state) -> client.level.setBlock(pos, state, 3));
            player.setPos(position);
            player.setDeltaMovement(motion);
        }
        if (!buried) System.out.println("[Client Audit] Slap-bury packets, movement freeze and native push-out suppression/recovery verified");
    }

    public static void frame() {
        var client = Minecraft.getInstance();
        if (!cameraVerified && ticks >= 70 && ticks < 100 && client.player != null) {
            var nativeRotation = com.cooptest.platform.ClientAccess.camera(client).rotation();
            var extracted = extractedRenderState(client).levelRenderState.cameraRenderState.orientation;
            float alignment = Math.abs(nativeRotation.dot(extracted));
            if (!Float.isFinite(alignment) || alignment < .9999f) throw new AssertionError("Camera extraction changed the native viewing direction without an active effect");
            cameraVerified = true;
            System.out.println("[Client Audit] Native/extracted camera direction invariant verified");
        }
        if (!startupCaptured && client.isGameLoadFinished()) {
            startupCaptured = true;
            System.out.println("[Client Audit] Startup screen: " + com.cooptest.platform.ClientAccess.screen(client));
            capture(client, "startup");
        }
        if (client.player == null || ticks < 140) return;
        if (CoopImpactHandler.playing) {
            capture(client, "impact_" + CoopImpactHandler.currentFrameType.name().toLowerCase(java.util.Locale.ROOT)
                    + "_" + ImpactComposite.capture().name().toLowerCase(java.util.Locale.ROOT));
        } else if (ticks < 480 && ticks % 3 == 0) {
            capture(client, "burst_" + ((ticks - 140) / 60));
        }
    }

    private static void capture(Minecraft client, String name) {
        if (!captured.add(name)) return;
        Screenshot.takeScreenshot(com.cooptest.platform.ClientAccess.target(client), image -> {
            try (image) {
                var directory = client.gameDirectory.toPath().resolve("screenshots");
                Files.createDirectories(directory);
                image.writeToFile(directory.resolve(name + ".png"));
                System.out.println("[Client Audit] Captured " + name + " " + image.getWidth() + "x" + image.getHeight());
            } catch (Exception exception) {
                throw new IllegalStateException("Could not capture " + name, exception);
            }
        });
    }

    private static net.minecraft.client.renderer.state.GameRenderState extractedRenderState(Minecraft client) {
        try {
            var field = net.minecraft.client.renderer.GameRenderer.class.getDeclaredField("gameRenderState");
            field.setAccessible(true);
            return (net.minecraft.client.renderer.state.GameRenderState)field.get(client.gameRenderer);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException("Cannot audit extracted camera state", exception); }
    }

    private static void verifyClientReceivers() {
        try {
            var entriesField = com.cooptest.platform.PayloadTypeRegistry.class.getDeclaredField("entries");
            entriesField.setAccessible(true);
            var entries = (java.util.List<com.cooptest.platform.PayloadTypeRegistry.Entry>)entriesField.get(
                    com.cooptest.platform.PayloadTypeRegistry.playS2C());
            var handlersField = com.cooptest.platform.ClientPlayNetworking.class.getDeclaredField("HANDLERS");
            handlersField.setAccessible(true);
            var handlers = (java.util.Map<?, ?>)handlersField.get(null);
            var missing = entries.stream().map(entry -> entry.id().id()).filter(id -> !handlers.containsKey(id)).toList();
            if (!missing.isEmpty()) throw new AssertionError("S2C packets without client handlers: " + missing);
            System.out.println("[Client Audit] Client receivers verified: " + entries.size());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot audit client packet handlers", exception);
        }
    }
    private ClientVerification() {}
}
