package com.cooptest.platform;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.jetbrains.annotations.Nullable;

@FunctionalInterface
public interface AttackEntityCallback {
   Event<AttackEntityCallback> EVENT = new Event<>();

   InteractionResult interact(Player var1, Level var2, InteractionHand var3, Entity var4, @Nullable EntityHitResult var5);
}
