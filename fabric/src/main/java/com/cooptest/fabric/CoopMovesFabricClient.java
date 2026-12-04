package com.cooptest.fabric;

import com.cooptest.TestCoopClient;
import com.cooptest.platform.PlatformFabricClient;

public final class CoopMovesFabricClient implements net.fabricmc.api.ClientModInitializer {
    @Override public void onInitializeClient() {
        new TestCoopClient().onInitializeClient();
        PlatformFabricClient.init();
    }
}
