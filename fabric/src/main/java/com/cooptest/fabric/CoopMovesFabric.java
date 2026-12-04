package com.cooptest.fabric;

import com.cooptest.MahitoItems;
import com.cooptest.ModEffects;
import com.cooptest.ModSounds;
import com.cooptest.TestCoop;
import com.cooptest.platform.PlatformFabric;

public final class CoopMovesFabric implements net.fabricmc.api.ModInitializer {
    @Override public void onInitialize() {
        PlatformFabric.init();
        ModSounds.register();
        ModEffects.register();
        MahitoItems.registerItems();
        MahitoItems.register();
        new TestCoop().onInitialize();
        PlatformFabric.registerCreativeTabs();
    }
}
