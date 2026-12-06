package com.cooptest.gametest;

import com.cooptest.HuddleHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.platform.ServerLivingEntityEvents;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Seeded server membership fixtures, real registered damage/input and cleanup paths; not socket playthroughs. */
final class HuddleMembershipTests {
    static final List<String> CASES = List.of("member_damage", "outsider_damage", "environment_damage", "self_damage",
        "cleanup_founder", "cleanup_other_founder", "cleanup_joiner", "cleanup_without_server",
        "offline_founder", "dead_founder", "offline_joiner", "pair_departure", "cancel_auxiliary");

    static void run(GameTestHelper helper, String feature) {
        try (var actors = new TestPlayers(helper, "huddle-member")) {
            var a = actors.first; var b = actors.second; var c = actors.add("huddle-member-third");
            c.setPos(a.getX(), a.getY(), a.getZ() + 1.5);
            var players = List.of(a, b, c);
            var server = helper.getLevel().getServer();
            Object session = session(players);
            switch (feature) {
                case "member_damage" -> check(helper, !allows(b, b.damageSources().playerAttack(a)),
                    "Huddle member can hurt another member");
                case "outsider_damage" -> {
                    var outside = actors.add("huddle-outsider");
                    check(helper, allows(b, b.damageSources().playerAttack(outside)), "Huddle grants protection from outsiders");
                }
                case "environment_damage" -> check(helper, allows(b, b.damageSources().generic()), "Huddle grants environmental invulnerability");
                case "self_damage" -> check(helper, allows(a, a.damageSources().playerAttack(a)), "Huddle blocks self-attributed damage");
                case "cleanup_founder", "cleanup_other_founder", "cleanup_joiner", "cleanup_without_server" -> {
                    var leaver = feature.equals("cleanup_other_founder") ? b : feature.equals("cleanup_joiner") ? c : a;
                    if (feature.equals("cleanup_without_server")) HuddleHandler.cleanup(leaver.getUUID());
                    else PlayerCleanupHandler.cleanup(leaver);
                    survivors(helper, session, players, leaver);
                    if (!feature.equals("cleanup_without_server")) {
                        tick(session, server);
                        survivors(helper, session, players, leaver);
                    }
                }
                case "offline_founder", "dead_founder", "offline_joiner" -> {
                    var leaver = feature.equals("offline_joiner") ? c : a;
                    var lookup = CoopMovesGameTests.testPlayers(server);
                    if (feature.equals("dead_founder")) leaver.setHealth(0);
                    else lookup.remove(leaver.getUUID());
                    try { tick(session, server); survivors(helper, session, players, leaver); }
                    finally { lookup.put(leaver.getUUID(), leaver); }
                }
                case "pair_departure" -> {
                    HuddleHandler.cleanup(c.getUUID(), server);
                    HuddleHandler.cleanup(a.getUUID(), server);
                    for (var player : players) check(helper, !HuddleHandler.isInHuddle(player.getUUID()), "Singleton huddle survived departure");
                }
                case "cancel_auxiliary" -> {
                    GameTestPlatform.receive(a, new HuddleHandler.HuddleCancelPayload());
                    survivors(helper, session, players, a);
                }
                default -> throw new IllegalArgumentException(feature);
            }
            System.out.println("[Huddle Membership Audit] " + feature + " passed; seeded server membership fixture");
            helper.succeed();
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }

    private static boolean allows(ServerPlayer victim, DamageSource source) {
        return ServerLivingEntityEvents.ALLOW_DAMAGE.listeners().stream().allMatch(listener -> listener.allowDamage(victim, source, 1));
    }
    private static void survivors(GameTestHelper helper, Object session, List<ServerPlayer> players, ServerPlayer leaver)
            throws ReflectiveOperationException {
        var expected = players.stream().filter(player -> player != leaver).map(ServerPlayer::getUUID).toList();
        check(helper, list(session, "players").equals(expected), "Wrong survivor membership after " + leaver.getName().getString());
        check(helper, !HuddleHandler.isInHuddle(leaver.getUUID()), "Leaver retained membership index");
        for (UUID id : expected) check(helper, HuddleHandler.isInHuddle(id), "Departure erased a surviving member");
        for (String name : List.of("holdsF", "holdsOpen", "cancelArmed", "qteHits", "breakHits"))
            check(helper, !((Set<?>)field(session.getClass(), name).get(session)).contains(leaver.getUUID()), "Leaver retained " + name);
        for (String name : List.of("joinerEnterMs", "fHoldStart", "lastFullCharge"))
            check(helper, !map(name).containsKey(leaver.getUUID()), "Leaver retained " + name);
        for (Object glide : glides()) check(helper, field(glide.getClass(), "player").get(glide) != leaver, "Leaver's pending glide survived");
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object session(List<ServerPlayer> players) throws ReflectiveOperationException {
        var type = Class.forName("com.cooptest.HuddleHandler$HuddleSession");
        var constructor = type.getDeclaredConstructor(List.class); constructor.setAccessible(true);
        var ids = players.stream().map(ServerPlayer::getUUID).toList();
        Object session = constructor.newInstance(ids);
        var stage = field(type, "stage"); stage.set(session, Enum.valueOf((Class)stage.getType(), "IDLE"));
        field(type, "center").set(session, players.getFirst().position());
        String key = ids.get(0).compareTo(ids.get(1)) < 0 ? ids.get(0) + ":" + ids.get(1) : ids.get(1) + ":" + ids.get(0);
        map("sessions").put(key, session);
        var glide = Class.forName("com.cooptest.HuddleHandler$Glide").getDeclaredConstructor(ServerPlayer.class,
            double.class, double.class, double.class, float.class, int.class);
        glide.setAccessible(true);
        for (var player : players) {
            UUID id = player.getUUID(); map("playerSession").put(id, key);
            for (String name : List.of("joinerEnterMs", "fHoldStart", "lastFullCharge")) map(name).put(id, System.currentTimeMillis());
            for (String name : List.of("holdsF", "holdsOpen", "cancelArmed", "qteHits", "breakHits"))
                ((Set<UUID>)field(type, name).get(session)).add(id);
            glides().add(glide.newInstance(player, player.getX(), player.getY(), player.getZ(), 0F, 6));
        }
        return session;
    }
    private static void tick(Object session, MinecraftServer server) throws ReflectiveOperationException {
        var method = HuddleHandler.class.getDeclaredMethod("tickSession", session.getClass(), MinecraftServer.class, long.class);
        method.setAccessible(true); method.invoke(null, session, server, System.currentTimeMillis());
    }
    @SuppressWarnings("unchecked") private static List<UUID> list(Object session, String name) throws ReflectiveOperationException {
        return (List<UUID>)field(session.getClass(), name).get(session);
    }
    @SuppressWarnings("unchecked") private static List<Object> glides() throws ReflectiveOperationException {
        return (List<Object>)field(HuddleHandler.class, "pendingGlide").get(null);
    }
    @SuppressWarnings("unchecked") private static Map<Object, Object> map(String name) throws ReflectiveOperationException {
        return (Map<Object, Object>)field(HuddleHandler.class, name).get(null);
    }
    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        var field = type.getDeclaredField(name); field.setAccessible(true); return field;
    }
    private HuddleMembershipTests() {}
}
