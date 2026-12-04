package com.cooptest.platform;

import com.mojang.blaze3d.platform.InputConstants.Key;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;

public final class KeyBindingHelper {
   public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(
      net.minecraft.resources.Identifier.fromNamespaceAndPath("coopmoves", "controls"));
   static final List<KeyMapping> PENDING = new ArrayList<>();

   public static KeyMapping registerKeyBinding(KeyMapping binding) {
      PENDING.add(binding);
      return binding;
   }

   public static Key getBoundKeyOf(KeyMapping binding) {
      return binding.getKey();
   }

   private KeyBindingHelper() {
   }
}
