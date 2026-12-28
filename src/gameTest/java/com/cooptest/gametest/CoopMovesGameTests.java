package com.cooptest.gametest;

import com.cooptest.GrabMechanic;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.*;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class CoopMovesGameTests {
    public static java.util.Map<String, Consumer<GameTestHelper>> functions() {
        DapTimelineTests.registerClockGate();
        var functions = new java.util.LinkedHashMap<String, Consumer<GameTestHelper>>();
        functions.put("grab_dismount", CoopMovesGameTests::grabDismount);
        functions.put("packet_codecs", CoopMovesGameTests::packetCodecs);
        functions.put("clap_idle", helper -> ClapTests.run(helper, false));
        functions.put("clap_busy_ready", helper -> ClapTests.run(helper, true));
        for (String name : PoundLandingTests.CASES) functions.put("pound_landing_" + name, helper -> PoundLandingTests.run(helper, name));
        for (String name : PoundRiderDamageTests.CASES) functions.put("pound_rider_damage_" + name, helper -> PoundRiderDamageTests.run(helper, name));
        for (String name : FallDapSweepTests.CASES) functions.put("fall_dap_sweep_" + name, helper -> FallDapSweepTests.run(helper, name));
        for (String name : DapComboRoutingTests.CASES) functions.put("dap_combo_routing_" + name, helper -> DapComboRoutingTests.run(helper, name));
        for (String name : HeavenReturnTests.CASES) functions.put("heaven_return_" + name, helper -> HeavenReturnTests.run(helper, name));
        for (String name : SitFallDistanceTests.CASES) functions.put("sit_fall_" + name, helper -> SitFallDistanceTests.run(helper, name));
        for (String name : SpearTests.CASES) functions.put("spear_" + name, helper -> SpearTests.run(helper, name));
        for (String name : SikeFollowUpTests.CASES) functions.put("sike_followup_" + name, helper -> SikeFollowUpTests.run(helper, name));
        for (String name : MahitoTests.CASES) functions.put("mahito_core_" + name, helper -> MahitoTests.run(helper, name));
        functions.put("no_grief", TerrainProtectionTests::run);
        for (String name : DapMotionTests.CASES) {
            functions.put("dap_motion_" + name, helper -> DapMotionTests.run(helper, name));
        }
        for (String name : HighFiveMotionTests.CASES) {
            functions.put("highfive_motion_" + name, helper -> HighFiveMotionTests.run(helper, name));
        }
        for (String name : ReadyFiveTests.CASES) {
            functions.put("readyfive_" + name, helper -> ReadyFiveTests.run(helper, name));
        }
        for (String name : HuddleMembershipTests.CASES) {
            functions.put("huddle_membership_" + name, helper -> HuddleMembershipTests.run(helper, name));
        }
        for (String name : SlapInputTests.CASES) {
            functions.put("slap_input_" + name, helper -> SlapInputTests.run(helper, name));
        }
        for (String name : DapItemBoundaryTests.CASES) {
            functions.put("dap_item_" + name, helper -> DapItemBoundaryTests.run(helper, name));
        }
        for (String name : OrdinarySlapTests.CASES) {
            functions.put("ordinary_slap_" + name, helper -> OrdinarySlapTests.run(helper, name));
        }
        for (String name : OrdinarySlapBoundaryTests.CASES) {
            functions.put("slap_boundary_" + name, helper -> OrdinarySlapBoundaryTests.run(helper, name));
        }
        for (String name : StrongSlapTests.CASES) {
            functions.put("strong_slap_" + name, helper -> StrongSlapTests.run(helper, name));
        }
        for (String name : StrongSlapBoundaryTests.CASES) {
            functions.put("strong_boundary_" + name, helper -> StrongSlapBoundaryTests.run(helper, name));
        }
        for (String name : NormalFacingDapTests.CASES) {
            functions.put("normal_facing_" + name, helper -> NormalFacingDapTests.run(helper, name));
        }
        for (String name : NormalFacingBoundaryTests.CASES) {
            functions.put("normal_boundary_" + name, helper -> NormalFacingBoundaryTests.run(helper, name));
        }
        for (String name : PerfectDapTests.CASES) {
            functions.put("perfect_dap_" + name, helper -> PerfectDapTests.run(helper, name));
        }
        for (String name : PerfectDapBoundaryTests.CASES) {
            functions.put("perfect_boundary_" + name, helper -> PerfectDapBoundaryTests.run(helper, name));
        }
        for (String name : ReadyChargeTests.CASES) {
            functions.put("ready_charge_" + name, helper -> ReadyChargeTests.run(helper, name));
        }
        for (String name : FacingDapTests.CASES) {
            functions.put("facing_dap_" + name, helper -> FacingDapTests.run(helper, name));
        }
        for (String name : CleanDapTests.CASES) {
            functions.put("clean_dap_" + name, helper -> CleanDapTests.run(helper, name));
        }
        for (String name : FlairWindowTests.CASES) {
            functions.put("flair_window_" + name, helper -> FlairWindowTests.run(helper, name));
        }
        for (String name : DapTimelineTests.CASES) {
            functions.put("dap_timeline_" + name, helper -> DapTimelineTests.run(helper, name));
        }
        for (String name : QteRoutingTests.CASES) {
            functions.put("qte_routing_" + name, helper -> QteRoutingTests.run(helper, name));
        }
        for (String name : PosePacketTests.CASES) {
            functions.put("pose_packet_" + name, helper -> PosePacketTests.run(helper, name));
        }
        for (String name : ChargedDapTests.CASES) {
            functions.put("charged_dap_" + name, helper -> ChargedDapTests.run(helper, name));
        }
        for (String name : HandshakeTests.CASES) {
            functions.put("handshake_" + name, helper -> HandshakeTests.run(helper, name));
        }
        for (String name : SlapBuryTests.CASES) {
            functions.put("slap_bury_" + name, helper -> SlapBuryTests.run(helper, name));
        }
        for (String name : new String[]{"blackflash_roll", "readyfive_arm", "readyhug_cleanup", "readyhug_keepalive", "handspin_cleanup",
                "bros_cleanup", "flair_barrier", "hype_streak", "pact_cleanup", "mahito_crafting", "todo_slide",
                "pass_cleanup", "pact_config", "spin_yeet_cleanup"}) {
            functions.put(name, helper -> UpstreamFeatureTests.run(helper, name));
        }
        for (String name : new String[]{"holder_death", "rider_death", "holder_dimension", "rider_dimension",
                "shield_death", "canceled_death", "huddle_cleanup", "daphold_cleanup", "slow_login",
                "creative_tabs", "invalid_throw", "holder_logout", "rider_logout", "pending_throw_logout"}) {
            functions.put(name, helper -> upstreamRegression(helper, name));
        }
        for (String name : new String[]{"drop_escape", "throw", "shield_roundtrip", "qte_success",
                "qte_timeout", "fusion_cancel", "meteor_cleanup", "mahito_transfer", "disabled_throw",
                "disabled_mahito", "highfive_cleanup"}) {
            functions.put(name, helper -> audit(helper, name));
        }
        functions.put("shield_return_visuals", helper -> grabVisuals(helper, false));
        functions.put("throw_visuals", helper -> grabVisuals(helper, true));
        return functions;
    }

    private static void grabVisuals(GameTestHelper helper, boolean throwing) {
        try (var actors = new TestPlayers(helper, "grab-visual")) {
            var a = actors.first; var b = actors.second;
            grab(helper, a, b);
            if (throwing) {
                TestPackets.watch(a.getUUID());
                check(helper, GrabMechanic.tryThrow(a, 1), "Actual throw did not start");
                check(helper, TestPackets.received(a.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
                    .anyMatch(packet -> packet.playerId().equals(a.getUUID())
                        && packet.animStateOrdinal() == com.cooptest.client.CoopAnimationHandler.AnimState.GRAB_THROWING.ordinal()),
                    "Accepted throw clears the thrower's animation instead of acknowledging throw playback");
            } else {
                check(helper, GrabMechanic.toggleShieldMode(a), "Shield entry failed");
                GrabMechanic.shieldSwapCooldown.remove(a.getUUID());
                TestPackets.watch(b.getUUID());
                check(helper, GrabMechanic.toggleShieldMode(a) && b.getVehicle() == a, "Shield exit did not remount holder");
                check(helper, TestPackets.received(b.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream()
                    .anyMatch(packet -> packet.playerId().equals(b.getUUID()) && packet.animStateOrdinal() == 0),
                    "Shield return does not send the passenger's animation reset");
            }
            helper.succeed();
        }
    }

    public static void verifyPackagedOrigins(boolean client) {
        verifyOrigin(TestCoop.class, System.getProperty("coopmoves.expectedArtifact"));
        verifyOrigin(com.zigythebird.playeranimcore.animation.AnimationController.class, System.getProperty("coopmoves.expectedPal"));
        if (client) {
            verifyOrigin(com.zigythebird.playeranim.animation.PlayerAnimationController.class, System.getProperty("coopmoves.expectedPal"));
        }
        System.out.println("[Packaged Audit] Origins verified; main and PAL loaded from installable jars");
    }

    private static void verifyOrigin(Class<?> type, String expected) {
        var location = type.getProtectionDomain().getCodeSource().getLocation().toExternalForm().replace("%2B", "+").replace("%2b", "+");
        if (expected == null || !location.contains(expected)) throw new AssertionError("Unexpected code origin for " + type.getName() + ": " + location);
        System.out.println("[Packaged Audit] " + type.getName() + " <- " + location);
    }

    private static void grabDismount(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var holder = testPlayer(level, "grab-holder");
        var held = testPlayer(level, "grab-rider");
        holder.setPos(0, 100, 0);
        held.setPos(1, 100, 0);
        var players = testPlayers(server);
        players.put(holder.getUUID(), holder);
        players.put(held.getUUID(), held);
        try {
            // Ordinary vanilla mounting must remain blocked for unsaved player vehicles.
            check(helper, !held.startRiding(holder), "Unforced player mounting should remain blocked");
            PoseNetworking.poseStates.put(holder.getUUID(), PoseState.GRAB_READY);
            check(helper, GrabMechanic.tryGrab(holder, held), "Grab should mount a player on another player");
            check(helper, held.getVehicle() == holder, "Grabbed player must have the holder as vehicle");
            check(helper, GrabMechanic.isHolding(holder), "Holder state must be active");
            held.stopRiding();
            GrabMechanic.tick(server);
            check(helper, !GrabMechanic.isHolding(holder), "Dismount must clear holder state");
            check(helper, !GrabMechanic.isBeingHeld(held), "Dismount must clear grabbed state");
            check(helper, PoseNetworking.poseStates.get(holder.getUUID()) == PoseState.NONE,
                    "Dismount must reset the holder pose");
            check(helper, PoseNetworking.poseStates.get(held.getUUID()) == PoseState.NONE,
                    "Dismount must reset the grabbed player pose");
        } finally {
            held.stopRiding();
            GrabMechanic.forceRelease(holder.getUUID());
            GrabMechanic.forceRelease(held.getUUID());
            players.remove(holder.getUUID());
            players.remove(held.getUUID());
        }
        helper.succeed();
    }

    static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) helper.fail(Component.literal(message));
    }

    private static void audit(GameTestHelper helper, String feature) {
        var server = helper.getLevel().getServer();
        var a = testPlayer(helper.getLevel(), "audit-holder");
        var b = testPlayer(helper.getLevel(), "audit-partner");
        a.setPos(0, 100, 0);
        b.setPos(1, 100, 0);
        var players = testPlayers(server);
        players.put(a.getUUID(), a);
        players.put(b.getUUID(), b);
        var cfg = CoopMovesConfig.get();
        boolean oldThrow = cfg.enableThrow, oldMahito = cfg.enableMahito;
        try {
            switch (feature) {
                case "drop_escape" -> {
                    grab(helper, a, b);
                    check(helper, GrabMechanic.tryDrop(a), "Drop rejected");
                    released(helper, a, b);
                    b.setPos(1, 100, 0);
                    grab(helper, a, b);
                    check(helper, GrabMechanic.tryEscape(b), "Escape rejected");
                    released(helper, a, b);
                }
                case "throw", "disabled_throw" -> {
                    grab(helper, a, b);
                    if (feature.equals("disabled_throw")) cfg.enableThrow = false;
                    boolean thrown = GrabMechanic.tryThrow(a, 1);
                    if (!cfg.enableThrow) {
                        check(helper, !thrown, "enableThrow=false still allows throwing");
                    } else {
                        check(helper, thrown, "Throw rejected");
                        for (int i = 0; i < 4; i++) GrabMechanic.tick(server);
                        check(helper, !b.isPassenger() && b.getDeltaMovement().length() > 0,
                                "Throw must detach and apply velocity");
                        check(helper, GrabMechanic.isPlayerThrown(b.getUUID()), "Thrown tracking missing");
                    }
                }
                case "shield_roundtrip" -> {
                    grab(helper, a, b);
                    check(helper, GrabMechanic.toggleShieldMode(a), "Shield entry failed");
                    check(helper, GrabMechanic.isInShieldMode(a.getUUID()) && b.isPassenger()
                            && b.getVehicle() != a, "Shield must mount its stand");
                    check(helper, !GrabMechanic.toggleShieldMode(a), "Shield cooldown not enforced");
                    var field = GrabMechanic.class.getDeclaredField("shieldSwapCooldown");
                    field.setAccessible(true);
                    ((java.util.Map<?, ?>) field.get(null)).remove(a.getUUID());
                    check(helper, GrabMechanic.toggleShieldMode(a), "Shield exit failed");
                    check(helper, b.getVehicle() == a, "Shield exit did not remount holder");
                    check(helper, PoseNetworking.poseStates.get(a.getUUID()) == PoseState.GRAB_HOLDING,
                            "Shield exit leaves holder pose NONE instead of GRAB_HOLDING");
                }
                case "qte_success", "qte_timeout" -> {
                    boolean[] success = {false}, failure = {false};
                    var qte = QTEManager.triggerQTE(a, b, 1, (x,y) -> success[0] = true,
                            (x,y) -> failure[0] = true, null);
                    check(helper, qte != null, "QTE not created");
                    if (feature.equals("qte_success")) {
                        for (int i = 0; i < qte.delayTicks; i++) QTEManager.tick(server);
                        QTEManager.onButtonPress(a, qte.expectedButton);
                        check(helper, !success[0], "QTE completed without partner");
                        QTEManager.onButtonPress(b, qte.expectedButton);
                        check(helper, success[0] && !failure[0], "QTE completion callback missing");
                    } else {
                        for (int i = 0; i < 30; i++) QTEManager.tick(server);
                        check(helper, failure[0] && !success[0], "QTE timeout callback missing");
                    }
                    check(helper, !QTEManager.isInQTE(a.getUUID()) && !QTEManager.isInQTE(b.getUUID()),
                            "QTE session leaked");
                }
                case "fusion_cancel" -> {
                    DapFusionHandler.openFusionWindow(a, b);
                    check(helper, DapFusionHandler.isInFusion(a.getUUID()) && DapFusionHandler.isInFusion(b.getUUID()),
                            "Fusion window missing partner");
                    DapFusionHandler.cleanup(a.getUUID());
                    check(helper, !DapFusionHandler.isInFusion(b.getUUID()), "Fusion cleanup leaked partner");
                }
                case "meteor_cleanup" -> {
                    MeteorStrikeHandler.grantAbility(a, b);
                    check(helper, MeteorStrikeHandler.hasAbility(a.getUUID()) && MeteorStrikeHandler.hasAbility(b.getUUID()),
                            "Meteor grant missing partner");
                    MeteorStrikeHandler.cleanup(a.getUUID());
                    check(helper, !MeteorStrikeHandler.hasAbility(a.getUUID()), "Meteor ability leaked");
                }
                case "mahito_transfer", "disabled_mahito" -> {
                    a.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.MAHITO, 1200));
                    if (feature.equals("disabled_mahito")) cfg.enableMahito = false;
                    MahitoTrollHandler.checkForMahitoTroll(a, b);
                    check(helper, MahitoTrollHandler.isBeingTrolled(b.getUUID()) == cfg.enableMahito,
                            "Mahito transfer ignores enableMahito=false");
                }
                case "highfive_cleanup" -> {
                    var request = HighFiveHandler.class.getDeclaredMethod("onHighFiveRequest", ServerPlayer.class);
                    request.setAccessible(true);
                    request.invoke(null, a);
                    check(helper, HighFiveHandler.hasHandRaised(a.getUUID()), "High-five hand state missing");
                    HighFiveHandler.cleanup(a.getUUID());
                    check(helper, !HighFiveHandler.hasHandRaised(a.getUUID()), "High-five cleanup leaked hand state");
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            cfg.enableThrow = oldThrow;
            cfg.enableMahito = oldMahito;
            b.stopRiding();
            GrabMechanic.cleanupGrab(a.getUUID());
            for (var p : new ServerPlayer[]{a,b}) {
                GrabMechanic.forceRelease(p.getUUID());
                QTEManager.cancelQTE(p.getUUID());
                DapFusionHandler.cleanup(p.getUUID());
                MeteorStrikeHandler.cleanup(p.getUUID());
                MahitoTrollHandler.cleanup(p.getUUID());
                HighFiveHandler.cleanup(p.getUUID());
                players.remove(p.getUUID());
            }
        }
        helper.succeed();
    }

    private static void grab(GameTestHelper helper, ServerPlayer a, ServerPlayer b) {
        PoseNetworking.poseStates.put(a.getUUID(), PoseState.GRAB_READY);
        check(helper, GrabMechanic.tryGrab(a,b), "Grab setup failed");
    }

    private static void upstreamRegression(GameTestHelper helper, String feature) {
        var level = helper.getLevel();
        var server = level.getServer();
        var a = testPlayer(level, "upstream-holder");
        var b = testPlayer(level, "upstream-rider");
        var c = testPlayer(level, "upstream-joiner");
        a.setPos(0, 100, 0);
        b.setPos(1, 100, 0);
        c.setPos(0, 100, 1);
        var players = testPlayers(server);
        for (var player : new ServerPlayer[]{a, b, c}) players.put(player.getUUID(), player);
        try {
            if (feature.equals("pending_throw_logout")) {
                grab(helper, a, b);
                check(helper, GrabMechanic.tryThrow(a, 1), "Pending throw setup failed");
                GameTestPlatform.logout(a);
                for (int i = 0; i < 4; i++) GrabMechanic.tick(server);
                check(helper, !GrabMechanic.isPlayerThrown(b.getUUID()), "Disconnected holder's throw still launched");
                check(helper, PoseNetworking.poseStates.getOrDefault(b.getUUID(), PoseState.NONE) == PoseState.NONE,
                        "Canceled pending throw left partner in a grabbed pose");
            } else if (feature.endsWith("death") || feature.endsWith("dimension") || feature.endsWith("logout")) {
                grab(helper, a, b);
                if (feature.equals("shield_death")) {
                    check(helper, GrabMechanic.toggleShieldMode(a), "Shield setup failed");
                }
                ServerPlayer departing = feature.startsWith("rider") ? b : a;
                if (feature.endsWith("logout")) {
                    GameTestPlatform.logout(departing);
                } else if (feature.endsWith("dimension")) {
                    GameTestPlatform.dimension(departing);
                } else {
                    GameTestPlatform.death(departing, feature.equals("canceled_death"));
                }
                if (feature.equals("canceled_death")) {
                    check(helper, GrabMechanic.isHolding(a) && b.getVehicle() == a,
                            "Canceled death must not terminate a grab");
                } else {
                    released(helper, a, b);
                    check(helper, GrabMechanic.shieldArmorStands.isEmpty(), "Shield stand leaked");
                    check(helper, PoseNetworking.poseStates.getOrDefault(b.getUUID(), PoseState.NONE) == PoseState.NONE,
                            "Partner pose leaked");
                }
            } else if (feature.equals("huddle_cleanup")) {
                Class<?> type = Class.forName("com.cooptest.HuddleHandler$HuddleSession");
                var constructor = type.getDeclaredConstructor(java.util.List.class);
                constructor.setAccessible(true);
                var ids = java.util.List.of(a.getUUID(), b.getUUID(), c.getUUID());
                Object session = constructor.newInstance(ids);
                String key = a.getUUID().compareTo(b.getUUID()) < 0 ? a.getUUID()+":"+b.getUUID()
                        : b.getUUID()+":"+a.getUUID();
                stateMap(HuddleHandler.class, "sessions").put(key, session);
                for (UUID id : ids) stateMap(HuddleHandler.class, "playerSession").put(id, key);
                PlayerCleanupHandler.cleanup(a);
                check(helper, !HuddleHandler.isInHuddle(a.getUUID()) && HuddleHandler.isInHuddle(b.getUUID())
                        && HuddleHandler.isInHuddle(c.getUUID()), "Founder departure did not preserve two survivors");
                PlayerCleanupHandler.cleanup(b);
                for (UUID id : ids) check(helper, !HuddleHandler.isInHuddle(id), "Singleton huddle member leaked");
            } else if (feature.equals("daphold_cleanup")) {
                stateMap(DapHoldHandler.class, "activePairs").put(a.getUUID(), b.getUUID());
                stateMap(DapHoldHandler.class, "groupJoiners").put(a.getUUID(),
                        new java.util.HashSet<>(java.util.List.of(c.getUUID())));
                stateMap(DapHoldHandler.class, "joinerGroup").put(c.getUUID(), a.getUUID());
                PlayerCleanupHandler.cleanup(c);
                check(helper, DapHoldHandler.getPairHfId(a.getUUID()) == null
                        && DapHoldHandler.getPairHfId(b.getUUID()) == null, "Dap-hold pair leaked");
                check(helper, !stateMap(DapHoldHandler.class, "joinerGroup").containsKey(c.getUUID()),
                        "Dap-hold joiner leaked");
            } else if (feature.equals("slow_login")) {
                var speed = a.connection.getPlayer().getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("testcoop", "sike_slow");
                var other = net.minecraft.resources.Identifier.fromNamespaceAndPath("othermod", "slow");
                var operation = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                speed.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, -1, operation));
                speed.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(other, -0.1, operation));
                GameTestPlatform.login(a);
                check(helper, speed.getModifier(id) == null && speed.getModifier(other) != null,
                        "Login must remove only Coop Moves slow modifiers");
            } else if (feature.equals("creative_tabs")) {
                GameTestPlatform.creativeTabs(helper);
            } else if (feature.equals("invalid_throw")) {
                grab(helper, a, b);
                check(helper, !GrabMechanic.tryThrow(a, Float.NaN)
                        && !GrabMechanic.tryThrow(a, Float.POSITIVE_INFINITY), "Non-finite throw accepted");
                check(helper, b.getVehicle() == a, "Rejected throw must preserve grab");
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        } finally {
            for (var player : new ServerPlayer[]{a, b, c}) {
                PlayerCleanupHandler.cleanup(player);
                player.stopRiding();
                players.remove(player.getUUID());
            }
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<Object, Object> stateMap(Class<?> owner, String field)
            throws ReflectiveOperationException {
        var declared = owner.getDeclaredField(field);
        declared.setAccessible(true);
        return (java.util.Map<Object, Object>) declared.get(null);
    }

    private static void released(GameTestHelper helper, ServerPlayer a, ServerPlayer b) {
        check(helper, !b.isPassenger() && !GrabMechanic.isHolding(a) && !GrabMechanic.isBeingHeld(b),
                "Release left a mount or grab state");
    }

    static ServerPlayer testPlayer(ServerLevel level, String name) {
        return GameTestPlatform.testPlayer(level, name);
    }

    @SuppressWarnings("unchecked")
    static java.util.Map<UUID, ServerPlayer> testPlayers(net.minecraft.server.MinecraftServer server) {
        try {
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            return (java.util.Map<UUID, ServerPlayer>)field.get(server.getPlayerList());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot install server test players", exception);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void packetCodecs(GameTestHelper helper) {
        int checked = 0;
        for (Class<?> owner : new Class<?>[]{PoseNetworking.class, GrabNetworking.class, GrabMechanic.class,
                ChargedDapHandler.class, HighFiveHandler.class, DapHoldHandler.class,
                FallDapHandler.class, FallCatchHandler.class, DapFusionHandler.class, MeteorStrikeHandler.class,
                GroundPoundHandler.class, SpinHandler.class, KickHandler.class, SlapHandler.class,
                HuddleHandler.class, SitHandler.class, NormalFacingDapHandler.class, MahitoTrollHandler.class,
                MarioJumpHandler.class, ClapHandler.class, HeavenDapPayloads.class,
                QTEButtonPressPayload.class, QTEWindowPayload.class, QTEClearPayload.class,
                HuddleFx.class, HuddleLook.class, DuoPoseHandler.class,
                DapPositioning.class, StrongSlapHandler.class, DapRunHandler.class, HighfiveDapHandler.class,
                DapFlair.class, SikeFollowUpHandler.class, PushInteractionHandler.class,
                BlackHoodNetworking.class, HighFivePassHandler.class, SpearStrikeHandler.class,
                com.cooptest.highfive.ReadyFiveHandler.class, com.cooptest.highfive.ReadyPushHandler.class,
                com.cooptest.highfive.ReadyHugHandler.class, com.cooptest.bros.BrosPayloads.class,
                com.cooptest.highfive.HighFiveShakeHandler.class,
                com.cooptest.slap.SlapBuryHandler.class,
                com.cooptest.bully.BullyDapHandler.class, com.cooptest.spin.HandSpinHandler.class,
                com.cooptest.blackflash.BlackFlashHandler.class, com.cooptest.blackflash.BlackFlashTodo.class,
                com.cooptest.blackflash.BlackFlashRedap.class, com.cooptest.meme.SpinYeetStartPayload.class,
                com.cooptest.meme.SpinYeetGrabberYawPayload.class, com.cooptest.meme.SpinYeetCameraPayload.class,
                com.cooptest.meme.SpinYeetReleasePayload.class, com.cooptest.meme.SpinYeetImpactPayload.class,
                com.cooptest.meme.SpinYeetGrabPayload.class, com.cooptest.meme.SpinYeetEndPayload.class}) {
            var types = new java.util.ArrayList<Class<?>>();
            types.add(owner);
            types.addAll(java.util.List.of(owner.getDeclaredClasses()));
            for (Class<?> type : types) {
                if (!type.isRecord() || !net.minecraft.network.protocol.common.custom.CustomPacketPayload.class
                        .isAssignableFrom(type)) continue;
                try {
                    var components = type.getRecordComponents();
                    Object[] values = new Object[components.length];
                    Class<?>[] parameters = new Class<?>[components.length];
                    for (int i = 0; i < components.length; i++) {
                        Class<?> t = parameters[i] = components[i].getType();
                        values[i] = t == UUID.class ? UUID.randomUUID() : t == String.class ? "G"
                                : t == int.class ? 1 : t == long.class ? 123L : t == float.class ? 0.5f
                                : t == double.class ? 0.5 : t == boolean.class ? true
                                : t == byte.class ? (byte)1 : t == short.class ? (short)1
                                : t == java.util.List.class ? java.util.List.of(UUID.randomUUID(), UUID.randomUUID())
                                : t.isEnum() ? t.getEnumConstants()[0] : null;
                        check(helper, values[i] != null, "Unsupported codec sample type: " + t);
                    }
                    Object original = type.getDeclaredConstructor(parameters).newInstance(values);
                    Object entry = null;
                    var packetId = ((net.minecraft.network.protocol.common.custom.CustomPacketPayload) original).type();
                    var registry = com.cooptest.platform.PayloadTypeRegistry.class.getDeclaredField("entries");
                    registry.setAccessible(true);
                    for (var direction : java.util.List.of(com.cooptest.platform.PayloadTypeRegistry.playC2S(),
                            com.cooptest.platform.PayloadTypeRegistry.playS2C())) {
                        for (var candidate : (java.util.List<com.cooptest.platform.PayloadTypeRegistry.Entry>) registry.get(direction)) {
                            if (candidate.id().equals(packetId)) entry = candidate;
                        }
                    }
                    check(helper, entry != null, "Packet not registered: " + type.getName());
                    var codecField = entry.getClass().getDeclaredField("codec");
                    codecField.setAccessible(true);
                    var codec = (net.minecraft.network.codec.StreamCodec) codecField.get(entry);
                    var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(
                            io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
                    try {
                        codec.encode(buffer, original);
                        Object decoded = codec.decode(buffer);
                        check(helper, original.equals(decoded) && buffer.readableBytes() == 0,
                                "Packet codec round-trip failed: " + type.getName());
                    } finally {
                        buffer.release();
                    }
                    checked++;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Codec test failed for " + type.getName(), e);
                }
            }
        }
        System.out.println("[Feature Audit] Packet codecs verified: " + checked);
        standaloneSit(helper);
        ChargedDapTests.disabledReceivers(helper);
        QteRoutingTests.bootCheck(helper);
        helper.succeed();
    }

    private static void standaloneSit(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var player = testPlayer(helper.getLevel(), "standalone-sitter");
        var players = testPlayers(server);
        players.put(player.getUUID(), player);
        player.setPos(0, 100, 0);
        try {
            check(helper, GameTestPlatform.hasReceiver(SitHandler.SitFHoldPayload.ID.id()),
                    "Sit assistance receiver missing when daps are disabled");
            var dispatcher = server.getCommands().getDispatcher();
            dispatcher.execute("sit", player.createCommandSourceStack());
            check(helper, SitHandler.isSitting(player.getUUID()), "Sit command did not start sitting");
            player.setPos(0, 101, 0);
            for (var listener : com.cooptest.platform.ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
            check(helper, player.getY() == 99.5, "Sit maintenance tick is missing or misplaced");
            dispatcher.execute("sit", player.createCommandSourceStack());
            check(helper, !SitHandler.isSitting(player.getUUID()) && player.getY() == 100, "Sit toggle did not restore the original height");
            System.out.println("[Feature Audit] Standalone sit command, receiver and maintenance verified; enableDap=" + CoopMovesConfig.get().enableDap);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            throw new IllegalStateException(exception);
        } finally {
            SitHandler.cleanup(player.getUUID());
            players.remove(player.getUUID());
        }
    }

    private CoopMovesGameTests() {}
}
