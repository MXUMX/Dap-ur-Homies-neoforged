package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.DapFusionHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.QTEButtonPressPayload;
import com.cooptest.StrongSlapHandler;
import com.cooptest.client.CoopAnimationHandler.AnimState;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Actual delayed cues and completion; QTE routing/cycle age and status expiry are seeded explicitly. */
final class StrongSlapBoundaryTests {
    static final List<String> CASES = List.of("delayed_start", "cleanup_delayed_start", "complete", "cancel_hit", "cancel_fire",
        "reentry_late_reset", "null_input", "stale_input", "role_conflict", "timeout_pairs", "runtime_disable", "disabled_start",
        "superseded_animation", "neck_cure", "neck_resist", "neck_expiry", "non_smooth_start");
    static void run(GameTestHelper helper, String feature) { helper.runAfterDelay(20, () -> begin(helper, feature)); }
    private static void begin(GameTestHelper helper, String feature) {
        DapTimelineTests.useRealTime();
        var actors = new TestPlayers(helper, "strong-boundary-" + feature);
        guard(actors, () -> {
            var a = actors.first; var b = actors.second;
            align(a, b);
            if (feature.equals("disabled_start")) {
                var cfg = CoopMovesConfig.get(); boolean before = cfg.enableSlap;
                try { cfg.enableSlap = false; check(helper, !StrongSlapHandler.tryStrongSlap(a, 500), "Disabled strong slap accepted entry"); }
                finally { cfg.enableSlap = before; }
                finish(helper, actors, feature); return;
            }
            var cfg = CoopMovesConfig.get(); boolean smooth = cfg.enableStrongSlapSmoothTp;
            try { cfg.enableStrongSlapSmoothTp = !feature.equals("non_smooth_start");
                check(helper, StrongSlapHandler.tryStrongSlap(a, 500), "Strong boundary fixture failed entry"); }
            finally { cfg.enableStrongSlapSmoothTp = smooth; }
            for (int i = 0; i < 5; i++) tick(a);
            Object session = session(a);
            if (List.of("complete", "cancel_hit", "cancel_fire", "reentry_late_reset").contains(feature)) {
                after(helper, 1150, () -> guard(actors, () -> {
                    check(helper, bool(session, "qteOpen"), "Original delayed strong QTE did not open");
                    set(session, "chargeAnimStartMs", System.currentTimeMillis() - 5658L);
                    for (int stage = 0; stage < 6; stage++) {
                        if (!bool(session, "qteOpen")) open(a, session);
                        GameTestPlatform.receive(a, new QTEButtonPressPayload("G"));
                    }
                    after(helper, 150, () -> guard(actors, () -> {
                        check(helper, animation(a) == AnimState.STRONG_SLAP_HIT.ordinal(), "Strong hit did not enter after its seeded cycle boundary");
                        hitChecks(helper, actors, feature, session);
                    }));
                })); return;
            }
            switch (feature) {
                case "delayed_start", "non_smooth_start" -> {
                    check(helper, !bool(session, "qteOpen"), "Strong QTE opened before 958ms start cue");
                    after(helper, 1150, () -> guard(actors, () -> {
                        check(helper, animation(a) == AnimState.STRONG_SLAP_CHARGE.ordinal() && bool(session, "qteOpen")
                            && TestPackets.received(a.getUUID(), DapFusionHandler.FusionQTEPayload.class).stream().filter(p -> p.open() && p.qteType() == 1).count() == 1,
                            "Strong charge/QTE did not arrive once after original start cue");
                        finish(helper, actors, feature);
                    })); return;
                }
                case "cleanup_delayed_start" -> {
                    StrongSlapHandler.onPlayerLeave(b.getUUID()); TestPackets.watch(a.getUUID());
                    after(helper, 1150, () -> guard(actors, () -> {
                        check(helper, TestPackets.received(a.getUUID(), DapFusionHandler.FusionQTEPayload.class).stream().noneMatch(DapFusionHandler.FusionQTEPayload::open)
                            && animation(a) == AnimState.NONE.ordinal(), "Retired strong start delivered a QTE/charge animation");
                        finish(helper, actors, feature);
                    })); return;
                }
                case "null_input", "stale_input" -> {
                    open(a, session);
                    if (feature.equals("null_input")) check(helper, !StrongSlapHandler.onButtonPress(a, null), "Null strong input was consumed");
                    else GameTestPlatform.receive(GameTestPlatform.testPlayer(a.level(), "strong-stale-sender", a.getUUID()), new QTEButtonPressPayload("G"));
                    check(helper, bool(session, "qteOpen") && ((Number)value(session, "currentStage")).intValue() == 0,
                        "Invalid/stale strong input advanced or closed the original window");
                }
                case "role_conflict" -> {
                    check(helper, !StrongSlapHandler.tryStrongSlap(b, 500), "A reserved strong victim started an attacking role");
                    var c = actors.add("strong-conflicting-role"); c.setPos(a.position().subtract(1.2, 0, 0)); c.setYRot(-90); c.setYHeadRot(-90);
                    check(helper, !StrongSlapHandler.tryStrongSlap(c, 500) && StrongSlapHandler.isAttackerInSession(a.getUUID())
                        && StrongSlapHandler.isVictimInSession(b.getUUID()), "A new strong pair stole an occupied role");
                }
                case "timeout_pairs" -> {
                    var c = actors.add("strong-timeout-c"); var d = actors.add("strong-timeout-d");
                    c.setPos(a.position().add(0, 0, 20)); d.setPos(c.position().add(1.4, 0, 0)); align(c, d);
                    check(helper, StrongSlapHandler.tryStrongSlap(c, 500), "Second strong timeout pair failed entry");
                    for (int i = 0; i < 5; i++) tick(c);
                    Object second = session(c); open(a, session); open(c, second);
                    set(session, "stageStart", System.currentTimeMillis() - 2800); set(second, "stageStart", System.currentTimeMillis() - 2800); tick(a);
                    check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID()) && !StrongSlapHandler.isAttackerInSession(c.getUUID())
                        && releases(a) == 1 && releases(c) == 1, "Concurrent strong timeouts did not retire both pairs safely");
                }
                case "runtime_disable" -> {
                    boolean before = cfg.enableSlap;
                    try { cfg.enableSlap = false; tick(a); } finally { cfg.enableSlap = before; }
                    check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID()) && releases(a) == 1,
                        "Disabling strong slap retained its active owner/freeze");
                }
                case "superseded_animation" -> {
                    TestPackets.watch(a.getUUID()); PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal()); tick(a);
                    check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID()) && animation(a) == AnimState.SHIELD.ordinal()
                        && resets(a) == 0 && releases(a) == 1, "Strong cancellation reset a newer animation or retained its own freeze");
                }
                case "neck_cure", "neck_resist", "neck_expiry" -> {
                    invoke("applyVictimEffects", new Class<?>[]{session.getClass()}, session);
                    check(helper, TestPackets.received(b.getUUID(), StrongSlapHandler.NeckBrokenPayload.class).stream().anyMatch(p -> p.durationMs() == 180000L)
                        && looksReleased(b) == 1, "Strong neck effect did not release the old pitch lock before its own 180-second status");
                    if (feature.equals("neck_cure")) invoke("cureNeckBroken", new Class<?>[]{ServerPlayer.class}, b);
                    else if (feature.equals("neck_expiry")) { map("neckBroken").put(b.getUUID(), System.currentTimeMillis() - 1); tick(a); }
                    else {
                        b.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); markLoaded(b);
                        float before = b.getHealth();
                        GameTestPlatform.receive(b, new StrongSlapHandler.NeckResistPayload(b.getUUID()));
                        GameTestPlatform.receive(b, new StrongSlapHandler.NeckResistPayload(b.getUUID()));
                        check(helper, b.getHealth() == before - 1, "Strong resistance did not preserve its 600ms damage cooldown");
                        var stale = GameTestPlatform.testPlayer(b.level(), "strong-old-neck-instance", b.getUUID());
                        stale.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); markLoaded(stale);
                        map("lastResistDamageMs").put(b.getUUID(), System.currentTimeMillis() - 700);
                        float health = stale.getHealth();
                        GameTestPlatform.receive(stale, new StrongSlapHandler.NeckResistPayload(stale.getUUID()));
                        check(helper, stale.getHealth() == health, "Stale neck resistance damaged a replaced player instance");
                    }
                    if (!feature.equals("neck_resist")) check(helper, !map("neckBroken").containsKey(b.getUUID())
                        && TestPackets.received(b.getUUID(), StrongSlapHandler.NeckBrokenPayload.class).getLast().durationMs() == 0,
                        "Cured/expired strong neck status remained on the client/server");
                }
                default -> throw new IllegalArgumentException(feature);
            }
            finish(helper, actors, feature);
        });
    }
    private static void hitChecks(GameTestHelper helper, TestPlayers actors, String feature, Object old) {
        var a = actors.first; var b = actors.second;
        if (feature.equals("complete")) {
            after(helper, 5350, () -> guard(actors, () -> {
                check(helper, !StrongSlapHandler.isAttackerInSession(a.getUUID()) && !StrongSlapHandler.isVictimInSession(b.getUUID())
                    && releases(a) == 1 && looksReleased(a) == 1 && looksReleased(b) == 1,
                    "Completed strong slap did not release its owner and controls exactly once");
                check(helper, TestPackets.received(b.getUUID(), StrongSlapHandler.NeckBrokenPayload.class).stream().filter(p -> p.durationMs() == 180000L).count() == 1
                    && b.getEffect(MobEffects.NAUSEA) != null && b.getEffect(MobEffects.NAUSEA).getAmplifier() == 1,
                    "Completed strong slap did not apply the original neck/nausea status once");
                finish(helper, actors, feature);
            }));
        } else if (feature.equals("cancel_hit")) {
            StrongSlapHandler.onPlayerLeave(b.getUUID()); PoseNetworking.broadcastAnimState(a, AnimState.SHIELD.ordinal());
            TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID());
            after(helper, 4400, () -> guard(actors, () -> {
                check(helper, TestPackets.received(b.getUUID(), StrongSlapHandler.NeckBrokenPayload.class).isEmpty()
                    && animation(a) == AnimState.SHIELD.ordinal() && resets(a) == 0, "Retired strong impact/reset acted on its replacement");
                finish(helper, actors, feature);
            }));
        } else if (feature.equals("cancel_fire")) {
            after(helper, 3000, () -> guard(actors, () -> {
                StrongSlapHandler.onPlayerLeave(b.getUUID()); TestPackets.watch(a.getUUID()); TestPackets.watch(b.getUUID());
                after(helper, 1600, () -> guard(actors, () -> {
                    check(helper, TestPackets.received(b.getUUID(), StrongSlapHandler.NeckBrokenPayload.class).isEmpty()
                        && TestPackets.packets(a.getUUID(), ClientboundSoundPacket.class).stream().noneMatch(p ->
                            p.getSound().value().location().equals(SoundEvents.BLAZE_SHOOT.location())
                                && Math.hypot(p.getX() - a.getX(), p.getZ() - a.getZ()) < 3), "Retired strong fire burst or impact survived cancellation");
                    finish(helper, actors, feature);
                }));
            }));
        } else {
            after(helper, 4300, () -> guard(actors, () -> {
                check(helper, bool(old, "recovering"), "Strong hit did not reach recovery lease");
                StrongSlapHandler.onPlayerLeave(b.getUUID()); b.setPos(b.position().add(0, 0, 10));
                var c = actors.add("strong-recovery-next"); c.setPos(a.position().add(1.4, 0, 0)); align(a, c);
                TestPackets.watch(a.getUUID());
                check(helper, StrongSlapHandler.tryStrongSlap(a, 500), "Strong recovery cancellation prevented reentry");
                for (int i = 0; i < 5; i++) tick(a);
                after(helper, 1000, () -> guard(actors, () -> {
                    check(helper, StrongSlapHandler.isAttackerInSession(a.getUUID()) && StrongSlapHandler.isVictimInSession(c.getUUID())
                        && resets(a) == 0 && releases(a) == 0, "Old strong recovery deadline released/reset the new pair");
                    finish(helper, actors, feature);
                }));
            }));
        }
    }
    private static void align(ServerPlayer a, ServerPlayer b) { a.setYRot(-90); a.setYHeadRot(-90); b.setYRot(-90); b.setYHeadRot(-90); }
    private static void markLoaded(ServerPlayer player) {
        try { var method = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredMethod("markClientLoaded");
            method.setAccessible(true); method.invoke(player.connection); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static long releases(ServerPlayer p) { return TestPackets.received(p.getUUID(), StrongSlapHandler.MoveFreezePayload.class).stream().filter(packet -> !packet.frozen()).count(); }
    private static long looksReleased(ServerPlayer p) { return TestPackets.received(p.getUUID(), StrongSlapHandler.LookLockPayload.class).stream().filter(packet -> !packet.locked()).count(); }
    private static long resets(ServerPlayer p) { return TestPackets.received(p.getUUID(), PoseNetworking.AnimStateSyncPayload.class).stream().filter(packet -> packet.playerId().equals(p.getUUID()) && packet.animStateOrdinal() == 0).count(); }
    private static int animation(ServerPlayer p) { return (int)invoke(PoseNetworking.class, "serverAnimation", new Class<?>[]{UUID.class}, p.getUUID()); }
    private static Object session(ServerPlayer p) { return map("sessions").get(p.getUUID()); }
    private static void tick(ServerPlayer p) { invoke("tick", new Class<?>[]{MinecraftServer.class}, p.level().getServer()); }
    private static void open(ServerPlayer p, Object s) { invoke("openQTEStage", new Class<?>[]{ServerPlayer.class, s.getClass()}, p, s); }
    @SuppressWarnings("unchecked") private static Map<UUID, Object> map(String name) {
        try { var field = StrongSlapHandler.class.getDeclaredField(name); field.setAccessible(true); return (Map<UUID, Object>)field.get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object value(Object s, String name) {
        try { var field = s.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(s); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static boolean bool(Object s, String name) { return (boolean)value(s, name); }
    private static void set(Object s, String name, long value) {
        try { var field = s.getClass().getDeclaredField(name); field.setAccessible(true); field.setLong(s, value); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static Object invoke(String name, Class<?>[] types, Object... args) { return invoke(StrongSlapHandler.class, name, types, args); }
    private static Object invoke(Class<?> type, String name, Class<?>[] types, Object... args) {
        try { var method = type.getDeclaredMethod(name, types); method.setAccessible(true); return method.invoke(null, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void after(GameTestHelper helper, long millis, Runnable action) {
        long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(System.nanoTime() >= until, "Waiting for native strong-slap cue")).thenExecute(action);
    }
    private static void guard(TestPlayers actors, Runnable action) { try { action.run(); } catch (Throwable e) { close(actors); throw e; } }
    private static void close(TestPlayers actors) {
        invoke("cureNeckBroken", new Class<?>[]{ServerPlayer.class}, actors.second); actors.close();
    }
    private static void finish(GameTestHelper helper, TestPlayers actors, String feature) {
        close(actors); System.out.println("[Strong Boundary Audit] " + feature + " passed"); helper.succeed();
    }
    private StrongSlapBoundaryTests() {}
}
