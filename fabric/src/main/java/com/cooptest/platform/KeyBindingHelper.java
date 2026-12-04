package com.cooptest.platform;

import com.mojang.blaze3d.platform.InputConstants.Key;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class KeyBindingHelper {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("coopmoves", "controls"));
    public static KeyMapping registerKeyBinding(KeyMapping binding) {
        return net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(binding);
    }
    public static Key getBoundKeyOf(KeyMapping binding) {
        return net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(binding);
    }
    private KeyBindingHelper() {}
}
