package com.cooptest.platform;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public final class ItemGroupEvents {
   static final Map<ResourceKey<CreativeModeTab>, Event<ItemGroupEvents.ModifyEntries>> EVENTS = new HashMap<>();

   public static Event<ItemGroupEvents.ModifyEntries> modifyEntriesEvent(ResourceKey<CreativeModeTab> key) {
      return EVENTS.computeIfAbsent(key, k -> new Event<>());
   }

   private ItemGroupEvents() {
   }

   public interface Entries {
      void add(ItemStack var1);

      default void add(ItemLike item) {
         this.add(new ItemStack(item));
      }
   }

   @FunctionalInterface
   public interface ModifyEntries {
      void modifyEntries(ItemGroupEvents.Entries var1);
   }
}
