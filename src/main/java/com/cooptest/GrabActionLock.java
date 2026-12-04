package com.cooptest;

import com.cooptest.platform.AttackBlockCallback;
import com.cooptest.platform.AttackEntityCallback;
import com.cooptest.platform.PlayerBlockBreakEvents;
import com.cooptest.platform.UseBlockCallback;
import com.cooptest.platform.UseEntityCallback;
import com.cooptest.platform.UseItemCallback;
import java.util.UUID;
import net.minecraft.world.InteractionResult;
import com.cooptest.platform.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class GrabActionLock {
   public static boolean isInGrab(UUID playerId) {
      if (playerId == null) {
         return false;
      }

      if (GrabMechanic.holding.containsKey(playerId)) {
         return true;
      }

      if (GrabMechanic.heldBy.containsKey(playerId)) {
         return true;
      }

      PoseState pose = PoseNetworking.poseStates.getOrDefault(playerId, PoseState.NONE);
      return pose == PoseState.GRAB_HOLDING || pose == PoseState.GRABBED;
   }

   public static boolean isInGrab(Player player) {
      return player != null && isInGrab(player.getUUID());
   }

   public static boolean isGrabbed(UUID playerId) {
      return GrabMechanic.heldBy.containsKey(playerId) || PoseNetworking.poseStates.getOrDefault(playerId, PoseState.NONE) == PoseState.GRABBED;
   }

   public static boolean isHolding(UUID playerId) {
      return GrabMechanic.holding.containsKey(playerId) || PoseNetworking.poseStates.getOrDefault(playerId, PoseState.NONE) == PoseState.GRAB_HOLDING;
   }

   public static void register() {
      UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
         if (world.isClientSide()) {
            return InteractionResult.PASS;
         } else {
            return isInGrab(player) ? InteractionResult.FAIL : InteractionResult.PASS;
         }
      });
      UseItemCallback.EVENT.register((player, world, hand) -> {
         ItemStack stack = player.getItemInHand(hand);
         if (world.isClientSide()) {
            return InteractionResultHolder.pass(stack);
         } else {
            return isInGrab(player) ? InteractionResultHolder.fail(stack) : InteractionResultHolder.pass(stack);
         }
      });
      AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
         if (world.isClientSide()) {
            return InteractionResult.PASS;
         } else {
            return isInGrab(player) ? InteractionResult.FAIL : InteractionResult.PASS;
         }
      });
      AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
         if (world.isClientSide()) {
            return InteractionResult.PASS;
         } else {
            return isInGrab(player) ? InteractionResult.FAIL : InteractionResult.PASS;
         }
      });
      UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
         if (world.isClientSide()) {
            return InteractionResult.PASS;
         } else {
            return isInGrab(player) ? InteractionResult.FAIL : InteractionResult.PASS;
         }
      });
      PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> world.isClientSide() ? true : !isInGrab(player));
   }
}
