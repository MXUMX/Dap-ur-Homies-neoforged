package com.cooptest.gametest;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class FabricGameTestBootstrap implements ModInitializer {
    @Override public void onInitialize() {
        GameTestPlatform.init();
        CoopMovesGameTests.functions().forEach((name, function) ->
            Registry.register(BuiltInRegistries.TEST_FUNCTION, Identifier.fromNamespaceAndPath("coopmoves_tests", name), function));
        if (Boolean.getBoolean("coopmoves.packagedAudit") && FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER) {
            CoopMovesGameTests.verifyPackagedOrigins(false);
            var classpath = System.getProperty("java.class.path");
            if (classpath.contains("/classes/java/main") || classpath.contains("/resources/main")
                    || classpath.contains("PlayerAnimationLibCore") || classpath.contains("PlayerAnimationLibFabric")
                    || classpath.contains("/com.zigythebird/mochafloats/") || classpath.contains("/org.redlance.mochafloats/")
                    || classpath.contains("/org.redlance.common-utils/")) throw new AssertionError("Development mod/PAL components survived the packaged server filter");
            System.out.println("[Fabric Server Audit] Dedicated-server origins and classpath verified");
        }
        System.out.println("[Fabric Server Audit] Shared test functions registered: " + CoopMovesGameTests.functions().size());
    }
}
