package com.cooptest;

import com.cooptest.platform.ItemGroupEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

public class MahitoItems {
   public static Holder<Potion> MAHITO_POTION;
   public static Holder<Potion> TODO_POTION;
   public static Item BLACK_HOOD;

   public static void registerItems() {
      if (BLACK_HOOD == null) {
         BLACK_HOOD = (Item)Registry.register(
            BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath("testcoop", "black_hood"), new Item(new Properties()
               .setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,
                  Identifier.fromNamespaceAndPath("testcoop", "black_hood"))).stacksTo(1))
         );
      }
   }

   public static void register() {
      ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> entries.add(BLACK_HOOD));
      Potion mahitoPotion = new Potion("mahito_stuff", new MobEffectInstance(ModEffects.MAHITO, 1200, 0));
      MAHITO_POTION = Registry.registerForHolder(BuiltInRegistries.POTION, Identifier.fromNamespaceAndPath("testcoop", "mahito_stuff"), mahitoPotion);
      Potion todoPotion = new Potion("todo_potion", new MobEffectInstance(ModEffects.TODO, 2400, 0));
      TODO_POTION = Registry.registerForHolder(BuiltInRegistries.POTION, Identifier.fromNamespaceAndPath("testcoop", "todo_potion"), todoPotion);
      ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(content -> {
         ItemStack mahitoStack = new ItemStack(Items.POTION);
         mahitoStack.set(DataComponents.POTION_CONTENTS, new PotionContents(MAHITO_POTION));
         content.add(mahitoStack);
         ItemStack todoStack = new ItemStack(Items.POTION);
         todoStack.set(DataComponents.POTION_CONTENTS, new PotionContents(TODO_POTION));
         content.add(todoStack);
      });
   }

   public static ItemStack createMahitoPotion() {
      ItemStack stack = new ItemStack(Items.POTION);
      stack.set(DataComponents.POTION_CONTENTS, new PotionContents(MAHITO_POTION));
      return stack;
   }

   public static ItemStack createTodoPotion() {
      ItemStack stack = new ItemStack(Items.POTION);
      stack.set(DataComponents.POTION_CONTENTS, new PotionContents(TODO_POTION));
      return stack;
   }
}
