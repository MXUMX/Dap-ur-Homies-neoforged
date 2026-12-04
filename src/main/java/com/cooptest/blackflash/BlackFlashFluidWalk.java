package com.cooptest.blackflash;

import java.util.UUID;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;

public final class BlackFlashFluidWalk {
   private static volatile UUID slider = null;
   private static volatile boolean water = false;
   private static volatile boolean lava = false;

   public static void set(UUID who, boolean onWater, boolean onLava) {
      slider = who;
      water = onWater;
      lava = onLava;
   }

   public static void clear() {
      slider = null;
      water = false;
      lava = false;
   }

   public static boolean allows(Entity e, FluidState fluid) {
      if (!e.level().isClientSide()) return BlackFlashTodo.canWalkOnFluid(e, fluid);
      UUID s = slider;
      if (s == null || !s.equals(e.getUUID())) {
         return false;
      } else {
         return water && fluid.is(FluidTags.WATER) ? true : lava && fluid.is(FluidTags.LAVA);
      }
   }

   private BlackFlashFluidWalk() {
   }
}
