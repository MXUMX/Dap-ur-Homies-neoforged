package com.cooptest.gametest;

import com.cooptest.MahitoItems;
import com.mojang.authlib.GameProfile;
import java.util.HashSet;
import java.util.UUID;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTabOutput;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import static com.cooptest.gametest.CoopMovesGameTests.check;

final class GameTestPlatform {
    private static final java.util.Set<UUID> canceledDeaths = new HashSet<>();

    static void init() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !canceledDeaths.contains(entity.getUUID()));
    }
    static ServerPlayer testPlayer(ServerLevel level, String name) {
        return testPlayer(level, name, UUID.randomUUID());
    }
    static ServerPlayer testPlayer(ServerLevel level, String name, UUID id) {
        var profile = new GameProfile(id, name);
        var player = new ServerPlayer(level.getServer(), level, profile, net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { TestPackets.capture(player.getUUID(), packet); }
        };
        return player;
    }
    static void logout(ServerPlayer player) {
        ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(player.connection, player.level().getServer());
    }
    static void login(ServerPlayer player) {
        ServerPlayConnectionEvents.JOIN.invoker().onPlayReady(player.connection, ServerPlayNetworking.getSender(player), player.level().getServer());
    }
    static void dimension(ServerPlayer player) {
        var level = player.level();
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.invoker().afterChangeLevel(
            player, level, level.getServer().getLevel(net.minecraft.world.level.Level.NETHER));
    }
    static void death(ServerPlayer player, boolean canceled) {
        if (canceled) canceledDeaths.add(player.getUUID());
        try {
            var source = player.level().damageSources().generic();
            boolean allowed = ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(player, source, 1000);
            if (allowed == canceled) throw new AssertionError("Unexpected native death veto: canceled=" + canceled);
            if (allowed) ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(player, source);
        } finally { canceledDeaths.remove(player.getUUID()); }
    }
    static void creativeTabs(GameTestHelper helper) {
        var level = helper.getLevel();
        var params = new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess());
        var output = new FabricCreativeModeTabOutput(params, new java.util.ArrayList<>(), new java.util.ArrayList<>());
        output.accept(MahitoItems.createMahitoPotion(), net.minecraft.world.item.CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        var event = CreativeModeTabEvents.modifyOutputEvent(net.minecraft.world.item.CreativeModeTabs.FOOD_AND_DRINKS);
        event.invoker().modifyOutput(output);
        event.invoker().modifyOutput(output);
        check(helper, output.getDisplayStacks().size() == 2 && output.getSearchTabStacks().size() == 2,
            "Duplicate creative potions must not crash or be inserted twice");
    }
    static boolean hasReceiver(Identifier id) { return ServerPlayNetworking.getGlobalReceivers().contains(id); }
    @SuppressWarnings("unchecked")
    static <T extends CustomPacketPayload> void receive(ServerPlayer player, T payload) {
        // The public API exposes registered IDs but not handlers; inspect the pinned native registry without removing a receiver.
        var receiver = (ServerPlayNetworking.PlayPayloadHandler<T>)net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl.PLAY.getHandler(payload.type().id());
        if (receiver == null) throw new AssertionError("No receiver for " + payload.type());
        receiver.receive(payload, new ServerPlayNetworking.Context() {
            public ServerPlayer player() { return player; }
            public net.minecraft.server.MinecraftServer server() { return player.level().getServer(); }
            public net.fabricmc.fabric.api.networking.v1.PacketSender responseSender() { return ServerPlayNetworking.getSender(player); }
        });
    }
    private GameTestPlatform() {}
}
