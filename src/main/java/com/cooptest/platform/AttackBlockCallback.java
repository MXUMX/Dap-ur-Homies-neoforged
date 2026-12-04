package com.cooptest.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

@FunctionalInterface
public interface AttackBlockCallback {
   Event<AttackBlockCallback> EVENT = new Event<>();

   InteractionResult interact(Player var1, Level var2, InteractionHand var3, BlockPos var4, Direction var5);
}
