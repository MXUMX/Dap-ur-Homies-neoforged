package com.cooptest.platform;

import net.minecraft.world.InteractionHand;
import com.cooptest.platform.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

@FunctionalInterface
public interface UseItemCallback {
   Event<UseItemCallback> EVENT = new Event<>();

   InteractionResultHolder<ItemStack> interact(Player var1, Level var2, InteractionHand var3);
}
