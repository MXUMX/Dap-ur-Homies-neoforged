package com.cooptest.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
public abstract class CraftingResultSlotMixin {
   @Shadow
   @Final
   private CraftingContainer craftSlots;

   @Shadow protected abstract void checkTakeAchievements(ItemStack stack);

   @Unique
   private boolean isMahitoPotion(ItemStack stack) {
      if (!stack.is(Items.POTION)) {
         return false;
      } else {
         PotionContents contents = (PotionContents)stack.get(DataComponents.POTION_CONTENTS);
         if (contents != null && contents.potion().isPresent()) {
            String potionId = ((Holder)contents.potion().get()).getRegisteredName();
            return potionId.contains("mahito");
         } else {
            return false;
         }
      }
   }

   @Inject(method = "onTake(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
   private void onTakeMahitoPotion(Player player, ItemStack stack, CallbackInfo ci) {
      if (this.isMahitoPotion(stack) && com.cooptest.MahitoCraftingHandler.isValidMahitoRecipe(craftSlots)) {
         checkTakeAchievements(stack);
         com.cooptest.MahitoCraftingHandler.consumeIngredients(craftSlots);
         this.craftSlots.setChanged();
         ci.cancel();
      }
   }
}
