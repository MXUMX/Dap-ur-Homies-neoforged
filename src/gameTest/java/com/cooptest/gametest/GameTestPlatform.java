package com.cooptest.gametest;

import com.cooptest.MahitoItems;
import com.cooptest.platform.ServerPlayNetworking;
import com.mojang.authlib.GameProfile;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import static com.cooptest.gametest.CoopMovesGameTests.check;

/** Native event boundaries and packet transport used only by development tests. */
final class GameTestPlatform {
    static ServerPlayer testPlayer(ServerLevel level, String name) {
        return testPlayer(level, name, UUID.randomUUID());
    }
    static ServerPlayer testPlayer(ServerLevel level, String name, UUID id) {
        var profile = new GameProfile(id, name);
        var player = new ServerPlayer(level.getServer(), level, profile, net.minecraft.server.level.ClientInformation.createDefault());
        var connection = new net.neoforged.neoforge.common.util.FakePlayer(level, profile).connection.getConnection();
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { TestPackets.capture(player.getUUID(), packet); }
            @Override public boolean hasChannel(Identifier id) { return false; }
        };
        return player;
    }

    static void logout(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
    }
    static void login(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
    }
    static void dimension(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(
            player, net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER));
    }
    static void death(ServerPlayer player, boolean canceled) {
        var event = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player, player.level().damageSources().generic());
        event.setCanceled(canceled);
        NeoForge.EVENT_BUS.post(event);
    }
    static void creativeTabs(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        var tabKey = net.minecraft.world.item.CreativeModeTabs.FOOD_AND_DRINKS;
        var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(tabKey);
        var parent = new net.neoforged.neoforge.common.util.InsertableLinkedOpenCustomHashSet<
            net.minecraft.world.item.ItemStack>(net.minecraft.world.item.ItemStackLinkedSet.TYPE_AND_TAG);
        var search = new net.neoforged.neoforge.common.util.InsertableLinkedOpenCustomHashSet<
            net.minecraft.world.item.ItemStack>(net.minecraft.world.item.ItemStackLinkedSet.TYPE_AND_TAG);
        var params = new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess());
        var event = new net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent(tab, tabKey, params, parent, search);
        event.accept(MahitoItems.createMahitoPotion());
        var callback = com.cooptest.platform.PlatformNeoForge.class.getDeclaredMethod("onBuildCreativeTab", event.getClass());
        callback.setAccessible(true);
        callback.invoke(null, event);
        callback.invoke(null, event);
        check(helper, parent.size() == 2 && search.size() == 2, "Duplicate creative potions must not crash or be inserted twice");
    }
    static boolean hasReceiver(Identifier id) { return handlers().containsKey(id); }
    @SuppressWarnings("unchecked")
    static <T extends CustomPacketPayload> void receive(ServerPlayer player, T payload) {
        var receiver = (ServerPlayNetworking.PlayPayloadHandler<T>)handlers().get(payload.type().id());
        if (receiver == null) throw new AssertionError("No receiver for " + payload.type());
        receiver.receive(payload, new ServerPlayNetworking.Context() {
            public ServerPlayer player() { return player; }
            public net.minecraft.server.MinecraftServer server() { return player.level().getServer(); }
            public com.cooptest.platform.PacketSender responseSender() { return reply -> {}; }
        });
    }
    private static Map<?, ?> handlers() {
        try {
            var field = ServerPlayNetworking.class.getDeclaredField("HANDLERS");
            field.setAccessible(true);
            return (Map<?, ?>)field.get(null);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private GameTestPlatform() {}
}
