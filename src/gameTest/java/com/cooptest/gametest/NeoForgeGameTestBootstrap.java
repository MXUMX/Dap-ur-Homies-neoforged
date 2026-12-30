package com.cooptest.gametest;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("coopmoves_tests")
public final class NeoForgeGameTestBootstrap {
    public NeoForgeGameTestBootstrap(IEventBus bus) {
        boolean client = net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT;
        if (Boolean.getBoolean("coopmoves.packagedAudit")) CoopMovesGameTests.verifyPackagedOrigins(client);
        if (System.getProperty("coopmoves.networkAudit") != null) {
            if (DuoPoseInputAudit.enabled()) DuoPoseInputAudit.init();
            else if (LegendaryInputAudit.enabled()) LegendaryInputAudit.init();
            else if (PactInputAudit.enabled()) PactInputAudit.init();
            else if (BrosInputAudit.enabled()) BrosInputAudit.init();
            else if (BlackFlashInputAudit.enabled()) BlackFlashInputAudit.init();
            else if (MahitoInputAudit.enabled()) MahitoInputAudit.init();
            else if (SikeInputAudit.enabled()) SikeInputAudit.init();
            else if (SpearInputAudit.enabled()) SpearInputAudit.init();
            else if (AirInputAudit.enabled()) AirInputAudit.init();
            else if (ShieldInputAudit.enabled()) ShieldInputAudit.init();
            else if (SitInputAudit.enabled()) SitInputAudit.init();
            else if (HeavenInputAudit.enabled()) HeavenInputAudit.init();
            else if (DapComboInputAudit.enabled()) DapComboInputAudit.init();
            else if (FallDapInputAudit.enabled()) FallDapInputAudit.init();
            else if (SpinPoundInputAudit.enabled()) SpinPoundInputAudit.init();
            else if (ClapInputAudit.enabled()) ClapInputAudit.init();
            else if (MarioInputAudit.enabled()) MarioInputAudit.init();
            else if (FallCatchInputAudit.enabled()) FallCatchInputAudit.init();
            else if (KickInputAudit.enabled()) KickInputAudit.init();
            else if (GrabInputAudit.enabled()) GrabInputAudit.init();
            else if (ReadyFiveInputAudit.enabled()) ReadyFiveInputAudit.init();
            else if (ReadyHugInputAudit.enabled()) ReadyHugInputAudit.init();
            else if (HighFiveInputAudit.enabled()) HighFiveInputAudit.init();
            else if (FireDapInputAudit.enabled()) FireDapInputAudit.init();
            else if (HuddleGroupAudit.enabled()) HuddleGroupAudit.init();
            else if (HuddleCancelAudit.enabled()) HuddleCancelAudit.init();
            else NetworkVerification.init();
        }
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            (net.neoforged.neoforge.event.server.ServerStartedEvent event) -> {
                if (event.getServer() instanceof net.minecraft.gametest.framework.GameTestServer
                        && event.getServer().getWorldData() instanceof net.minecraft.world.level.storage.PrimaryLevelData data) data.withConfirmedWarning(true);
            });
        if (client && Boolean.getBoolean("coopmoves.visualAudit")) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> ClientVerification.tick());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) -> ClientVerification.frame());
            System.out.println("[Client Audit] Registered verification callbacks");
        }
        DeferredRegister<Consumer<GameTestHelper>> registry = DeferredRegister.create(Registries.TEST_FUNCTION, "coopmoves_tests");
        CoopMovesGameTests.functions().forEach((name, function) -> registry.register(name, () -> function));
        registry.register(bus);
    }
}
