package com.cooptest.fabric.test;

import com.cooptest.gametest.NetworkVerification;
import net.fabricmc.api.ClientModInitializer;

public final class FabricNetworkVerification implements ClientModInitializer {
    @Override public void onInitializeClient() {
        if (Boolean.getBoolean("coopmoves.packagedAudit")) {
            verifyOrigin(com.cooptest.TestCoop.class, System.getProperty("coopmoves.expectedArtifact"));
            verifyOrigin(com.zigythebird.playeranimcore.animation.AnimationController.class, System.getProperty("coopmoves.expectedPal"));
            verifyOrigin(com.zigythebird.playeranim.animation.PlayerAnimationController.class, System.getProperty("coopmoves.expectedPal"));
            var classpath = System.getProperty("java.class.path");
            if (classpath.contains("/classes/java/main") || classpath.contains("/resources/main")
                    || classpath.contains("PlayerAnimationLibCore") || classpath.contains("PlayerAnimationLibFabric")
                    || classpath.contains("/com.zigythebird/mochafloats/") || classpath.contains("/org.redlance.mochafloats/")
                    || classpath.contains("/org.redlance.common-utils/")) {
                throw new AssertionError("Development mod/PAL components survived the packaged audit classpath filter");
            }
            System.out.println("[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars");
        }
        if (System.getProperty("coopmoves.networkAudit") != null) {
            if (com.cooptest.gametest.DuoPoseInputAudit.enabled()) com.cooptest.gametest.DuoPoseInputAudit.init();
            else if (com.cooptest.gametest.LegendaryInputAudit.enabled()) com.cooptest.gametest.LegendaryInputAudit.init();
            else if (com.cooptest.gametest.PactInputAudit.enabled()) com.cooptest.gametest.PactInputAudit.init();
            else if (com.cooptest.gametest.BrosInputAudit.enabled()) com.cooptest.gametest.BrosInputAudit.init();
            else if (com.cooptest.gametest.BlackFlashInputAudit.enabled()) com.cooptest.gametest.BlackFlashInputAudit.init();
            else if (com.cooptest.gametest.MahitoInputAudit.enabled()) com.cooptest.gametest.MahitoInputAudit.init();
            else if (com.cooptest.gametest.SikeInputAudit.enabled()) com.cooptest.gametest.SikeInputAudit.init();
            else if (com.cooptest.gametest.SpearInputAudit.enabled()) com.cooptest.gametest.SpearInputAudit.init();
            else if (com.cooptest.gametest.AirInputAudit.enabled()) com.cooptest.gametest.AirInputAudit.init();
            else if (com.cooptest.gametest.ShieldInputAudit.enabled()) com.cooptest.gametest.ShieldInputAudit.init();
            else if (com.cooptest.gametest.SitInputAudit.enabled()) com.cooptest.gametest.SitInputAudit.init();
            else if (com.cooptest.gametest.HeavenInputAudit.enabled()) com.cooptest.gametest.HeavenInputAudit.init();
            else if (com.cooptest.gametest.DapComboInputAudit.enabled()) com.cooptest.gametest.DapComboInputAudit.init();
            else if (com.cooptest.gametest.FallDapInputAudit.enabled()) com.cooptest.gametest.FallDapInputAudit.init();
            else if (com.cooptest.gametest.SpinPoundInputAudit.enabled()) com.cooptest.gametest.SpinPoundInputAudit.init();
            else if (com.cooptest.gametest.ClapInputAudit.enabled()) com.cooptest.gametest.ClapInputAudit.init();
            else if (com.cooptest.gametest.MarioInputAudit.enabled()) com.cooptest.gametest.MarioInputAudit.init();
            else if (com.cooptest.gametest.FallCatchInputAudit.enabled()) com.cooptest.gametest.FallCatchInputAudit.init();
            else if (com.cooptest.gametest.KickInputAudit.enabled()) com.cooptest.gametest.KickInputAudit.init();
            else if (com.cooptest.gametest.GrabInputAudit.enabled()) com.cooptest.gametest.GrabInputAudit.init();
            else if (com.cooptest.gametest.ReadyFiveInputAudit.enabled()) com.cooptest.gametest.ReadyFiveInputAudit.init();
            else if (com.cooptest.gametest.ReadyHugInputAudit.enabled()) com.cooptest.gametest.ReadyHugInputAudit.init();
            else if (com.cooptest.gametest.HighFiveInputAudit.enabled()) com.cooptest.gametest.HighFiveInputAudit.init();
            else if (com.cooptest.gametest.FireDapInputAudit.enabled()) com.cooptest.gametest.FireDapInputAudit.init();
            else if (com.cooptest.gametest.HuddleGroupAudit.enabled()) com.cooptest.gametest.HuddleGroupAudit.init();
            else if (com.cooptest.gametest.HuddleCancelAudit.enabled()) com.cooptest.gametest.HuddleCancelAudit.init();
            else NetworkVerification.init();
        }
    }

    private static void verifyOrigin(Class<?> type, String expected) {
        var location = type.getProtectionDomain().getCodeSource().getLocation().toExternalForm().replace("%2B", "+").replace("%2b", "+");
        if (expected == null || !location.contains(expected)) throw new AssertionError("Unexpected code origin for " + type.getName() + ": " + location);
        System.out.println("[Packaged Audit] " + type.getName() + " <- " + location);
    }
}
