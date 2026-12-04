package com.cooptest.platform;

import java.nio.file.Path;

public final class FabricLoader {
    private static final FabricLoader INSTANCE = new FabricLoader();
    public static FabricLoader getInstance() { return INSTANCE; }
    public Path getConfigDir() { return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir(); }
    public Path getGameDir() { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir(); }
    public net.fabricmc.loader.api.ObjectShare getObjectShare() { return net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare(); }
    public boolean isModLoaded(String id) { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(id); }
    public EnvType getEnvironmentType() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType() == net.fabricmc.api.EnvType.CLIENT
                ? EnvType.CLIENT : EnvType.SERVER;
    }
    private FabricLoader() {}
}
