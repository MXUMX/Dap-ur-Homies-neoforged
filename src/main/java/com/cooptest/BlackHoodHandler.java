package com.cooptest;

import com.cooptest.platform.CommandRegistrationCallback;
import com.cooptest.platform.ServerLivingEntityEvents;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.cooptest.platform.UseEntityCallback;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.datafixers.util.Pair;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class BlackHoodHandler {
   private static final Map<UUID, UUID> hoodedPlayers = new HashMap<>();

   public static void register() {
      registerInteraction();
      registerTickEnforcement();
      registerJoinSync();
      registerDeathListener();
      registerCommand();
   }

   private static void registerDeathListener() {
      ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
         if (entity instanceof ServerPlayer player) {
            UUID playerId = player.getUUID();
            if (hoodedPlayers.containsKey(playerId)) {
               hoodedPlayers.remove(playerId);
               if (player.level().getServer() != null) {
                  BlackHoodNetworking.broadcastHoodState(player.level().getServer(), playerId, false);
               }
            }
         }
      });
   }

   private static void registerCommand() {
      CommandRegistrationCallback.EVENT
         .register(
            (dispatcher, registryAccess, environment) -> dispatcher.register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("unhood").requires(src -> src.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
                  .then(
                     Commands.argument("player", EntityArgument.player())
                        .executes(
                           ctx -> {
                              ServerPlayer target;
                              try {
                                 target = EntityArgument.getPlayer(ctx, "player");
                              } catch (Exception e) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("Player not found."));
                                 return 0;
                              }

                              if (!hoodedPlayers.containsKey(target.getUUID())) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal(target.getName().getString() + " is not hooded."));
                                 return 0;
                              } else {
                                 removeHoodByCommand(((CommandSourceStack)ctx.getSource()).getServer(), target);
                                 ((CommandSourceStack)ctx.getSource())
                                    .sendSuccess(() -> Component.literal("§a[Hood] Removed from " + target.getName().getString() + "."), false);
                                 return 1;
                              }
                           }
                        )
                  )
            )
         );
   }

   private static void registerInteraction() {
      UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
         if (world.isClientSide()) {
            return InteractionResult.PASS;
         } else if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
         } else if (!(player instanceof ServerPlayer clicker)) {
            return InteractionResult.PASS;
         } else if (entity instanceof ServerPlayer target) {
            if (clicker.getUUID().equals(target.getUUID())) {
               return InteractionResult.PASS;
            }

            UUID targetId = target.getUUID();
            UUID clickerId = clicker.getUUID();
            if (clicker.isShiftKeyDown() && hoodedPlayers.containsKey(targetId)) {
               boolean isOriginalHooder = clickerId.equals(hoodedPlayers.get(targetId));
               boolean isOp = clicker.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
               if (isOriginalHooder || isOp) {
                  removeHood(clicker.level().getServer(), target, clicker);
                  return InteractionResult.SUCCESS;
               }
            }

            if (!clicker.isShiftKeyDown()) {
               ItemStack heldItem = clicker.getItemInHand(hand);
               if (!heldItem.isEmpty() && heldItem.is(MahitoItems.BLACK_HOOD) && !hoodedPlayers.containsKey(targetId)) {
                  equipHood(clicker, target, hand);
                  return InteractionResult.SUCCESS;
               }
            }

            return InteractionResult.PASS;
         } else {
            return InteractionResult.PASS;
         }
      });
   }

   private static void equipHood(ServerPlayer equiper, ServerPlayer target, InteractionHand hand) {
      ItemStack existing = (ItemStack)target.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
      if (!existing.isEmpty()) {
         target.spawnAtLocation(target.level(), existing.copy());
         target.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
      }

      target.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(MahitoItems.BLACK_HOOD));
      target.getInventory().setChanged();
      target.level()
         .players()
         .forEach(
            p -> p.connection
               .send(new ClientboundSetEquipmentPacket(target.getId(), List.of(new Pair(EquipmentSlot.HEAD, new ItemStack(MahitoItems.BLACK_HOOD)))))
         );
      if (!equiper.isCreative()) {
         equiper.getItemInHand(hand).shrink(1);
      }

      hoodedPlayers.put(target.getUUID(), equiper.getUUID());
      MinecraftServer server = equiper.level().getServer();
      if (server != null) {
         BlackHoodNetworking.broadcastHoodState(server, target.getUUID(), true);
      }

      com.cooptest.neoforge.PlayerActions.message(equiper, Component.literal("§c[Hood] ").append(target.getName()).append(Component.literal(" can't see a thing.")), true);
      com.cooptest.neoforge.PlayerActions.message(target, Component.literal("§8[Hood] §cSomething was just put on your head..."), false);
   }

   private static void removeHoodByCommand(MinecraftServer server, ServerPlayer target) {
      UUID targetId = target.getUUID();
      hoodedPlayers.remove(targetId);
      ItemStack headSlot = (ItemStack)target.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
      if (!headSlot.isEmpty() && headSlot.is(MahitoItems.BLACK_HOOD)) {
         target.spawnAtLocation(target.level(), headSlot.copy());
         target.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
         target.getInventory().setChanged();
      }

      target.level()
         .players()
         .forEach(p -> p.connection.send(new ClientboundSetEquipmentPacket(target.getId(), List.of(new Pair(EquipmentSlot.HEAD, ItemStack.EMPTY)))));
      if (server != null) {
         BlackHoodNetworking.broadcastHoodState(server, targetId, false);
      }

      com.cooptest.neoforge.PlayerActions.message(target, Component.literal("§a[Hood] §fYour hood was removed by an admin."), false);
   }

   private static void removeHood(MinecraftServer server, ServerPlayer target, ServerPlayer remover) {
      UUID targetId = target.getUUID();
      hoodedPlayers.remove(targetId);
      ItemStack headSlot = (ItemStack)target.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
      if (!headSlot.isEmpty() && headSlot.is(MahitoItems.BLACK_HOOD)) {
         target.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
         target.getInventory().setChanged();
         ItemStack returnStack = new ItemStack(MahitoItems.BLACK_HOOD);
         if (!remover.getInventory().add(returnStack)) {
            remover.spawnAtLocation(remover.level(), returnStack);
         }
      }

      target.level()
         .players()
         .forEach(p -> p.connection.send(new ClientboundSetEquipmentPacket(target.getId(), List.of(new Pair(EquipmentSlot.HEAD, ItemStack.EMPTY)))));
      if (server != null) {
         BlackHoodNetworking.broadcastHoodState(server, targetId, false);
      }

      com.cooptest.neoforge.PlayerActions.message(remover, Component.literal("§a[Hood] Removed from ").append(target.getName()).append(Component.literal(".")), true);
      com.cooptest.neoforge.PlayerActions.message(target, Component.literal("§a[Hood] §fThe hood has been removed. You can see again!"), false);
   }

   private static void registerTickEnforcement() {
      ServerTickEvents.END_SERVER_TICK
         .register(
            server -> {
               if (!hoodedPlayers.isEmpty()) {
                  for (UUID targetId : hoodedPlayers.keySet()) {
                     ServerPlayer player = server.getPlayerList().getPlayer(targetId);
                     if (player != null) {
                        ItemStack headSlot = (ItemStack)player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
                        boolean hoodPresent = !headSlot.isEmpty() && headSlot.is(MahitoItems.BLACK_HOOD);
                        if (!hoodPresent) {
                           if (!headSlot.isEmpty()) {
                              player.spawnAtLocation(player.level(), headSlot.copy());
                           }

                           player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(MahitoItems.BLACK_HOOD));
                           player.getInventory().setChanged();
                           player.level()
                              .players()
                              .forEach(
                                 p -> p.connection
                                    .send(
                                       new ClientboundSetEquipmentPacket(
                                          player.getId(), List.of(new Pair(EquipmentSlot.HEAD, new ItemStack(MahitoItems.BLACK_HOOD)))
                                       )
                                    )
                              );
                        }

                        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                           ItemStack slot = player.getInventory().getItem(i);
                           if (!slot.isEmpty() && slot.is(MahitoItems.BLACK_HOOD)) {
                              player.getInventory().removeItemNoUpdate(i);
                           }
                        }
                     }
                  }
               }
            }
         );
   }

   private static void registerJoinSync() {
      ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
         ServerPlayer newPlayer = handler.getPlayer();

         for (UUID hoodedId : hoodedPlayers.keySet()) {
            ServerPlayNetworking.send(newPlayer, new BlackHoodNetworking.HoodStatePayload(hoodedId, true));
         }
      });
   }

   public static void onPlayerLeave(UUID playerId) {
   }

   public static boolean isHooded(UUID playerId) {
      return hoodedPlayers.containsKey(playerId);
   }
}
