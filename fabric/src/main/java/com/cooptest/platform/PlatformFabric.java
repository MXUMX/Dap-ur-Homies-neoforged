package com.cooptest.platform;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.InteractionResult;

public final class PlatformFabric {
    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
            for (var listener : ServerTickEvents.START_SERVER_TICK.listeners()) listener.onStartTick(server);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var listener : ServerTickEvents.END_SERVER_TICK.listeners()) listener.onEndTick(server);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            for (var listener : ServerLifecycleEvents.SERVER_STARTING.listeners()) listener.onServerStarting(server);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            for (var listener : ServerLifecycleEvents.SERVER_STARTED.listeners()) listener.onServerStarted(server);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var listener : ServerLifecycleEvents.SERVER_STOPPING.listeners()) listener.onServerStopping(server);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (var listener : ServerLifecycleEvents.SERVER_STOPPED.listeners()) listener.onServerStopped(server);
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            for (var listener : ServerPlayConnectionEvents.JOIN.listeners()) listener.onPlayReady(handler, payload ->
                    ServerPlayNetworking.send(handler.player, payload), server);
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            for (var listener : ServerPlayConnectionEvents.DISCONNECT.listeners()) listener.onPlayDisconnect(handler, server);
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
            for (var listener : ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.listeners()) listener.afterChangeWorld(player, from, to);
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            for (var listener : ServerLivingEntityEvents.ALLOW_DAMAGE.listeners()) if (!listener.allowDamage(entity, source, amount)) return false;
            return true;
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            for (var listener : ServerLivingEntityEvents.ALLOW_DEATH.listeners()) if (!listener.allowDeath(entity, source, amount)) return false;
            return true;
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            for (var listener : ServerLivingEntityEvents.AFTER_DEATH.listeners()) listener.afterDeath(entity, source);
        });
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            for (var listener : UseEntityCallback.EVENT.listeners()) {
                var result = listener.interact(player, world, hand, target, hit);
                if (result != InteractionResult.PASS) return result;
            }
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            for (var listener : AttackEntityCallback.EVENT.listeners()) {
                var result = listener.interact(player, world, hand, target, hit);
                if (result != InteractionResult.PASS) return result;
            }
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            for (var listener : UseBlockCallback.EVENT.listeners()) {
                var result = listener.interact(player, world, hand, hit);
                if (result != InteractionResult.PASS) return result;
            }
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> {
            for (var listener : UseItemCallback.EVENT.listeners()) {
                var result = listener.interact(player, world, hand);
                if (result.getResult() != InteractionResult.PASS) return result.getResult();
            }
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, world, hand, pos, face) -> {
            for (var listener : AttackBlockCallback.EVENT.listeners()) {
                var result = listener.interact(player, world, hand, pos, face);
                if (result != InteractionResult.PASS) return result;
            }
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
            for (var listener : PlayerBlockBreakEvents.BEFORE.listeners()) if (!listener.beforeBlockBreak(world, player, pos, state, entity)) return false;
            return true;
        });
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
            for (var listener : CommandRegistrationCallback.EVENT.listeners()) listener.register(dispatcher, context, selection);
        });
    }

    public static void registerCreativeTabs() {
        ItemGroupEvents.EVENTS.forEach((key, event) -> CreativeModeTabEvents.modifyOutputEvent(key).register(output -> {
            ItemGroupEvents.Entries entries = stack -> {
                if (output.getDisplayStacks().stream().noneMatch(existing -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(existing, stack))) output.accept(stack);
            };
            for (var listener : event.listeners()) listener.modifyEntries(entries);
        }));
    }
    private PlatformFabric() {}
}
