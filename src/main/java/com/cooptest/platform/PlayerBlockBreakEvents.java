package com.cooptest.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class PlayerBlockBreakEvents {
   public static final Event<PlayerBlockBreakEvents.Before> BEFORE = new Event<>();
   public static final Event<PlayerBlockBreakEvents.After> AFTER = new Event<>();

   private PlayerBlockBreakEvents() {
   }

   @FunctionalInterface
   public interface Before {
      boolean beforeBlockBreak(Level var1, Player var2, BlockPos var3, BlockState var4, @Nullable BlockEntity var5);
   }

   @FunctionalInterface
   public interface After {
      void afterBlockBreak(Level world, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity entity);
   }
}
