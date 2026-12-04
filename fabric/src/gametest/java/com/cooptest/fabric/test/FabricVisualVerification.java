package com.cooptest.fabric.test;

import com.cooptest.gametest.ClientVerification;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class FabricVisualVerification implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            context.waitFor(client -> client.player != null && client.level != null);
            context.waitTicks(20);
            context.runOnClient(client -> {
                ClientVerification.deferDisconnectToWorldOwner = true;
                try {
                    var dispatcher = net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher();
                    var source = (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource)client.getConnection().getSuggestionsProvider();
                    dispatcher.execute("dap settings shake off", source);
                    if (com.cooptest.client.CoopClientSettings.get().cameraShakeEnabled) throw new AssertionError("Shake command ignored");
                    dispatcher.execute("dap settings impactframes off", source);
                    if (com.cooptest.client.CoopClientSettings.get().impactFramesEnabled) throw new AssertionError("Impact command ignored");
                    dispatcher.execute("dap settings reset", source);
                    if (!com.cooptest.client.CoopClientSettings.get().cameraShakeEnabled
                            || !com.cooptest.client.CoopClientSettings.get().impactFramesEnabled) throw new AssertionError("Comfort reset ignored");
                    System.out.println("[Fabric Audit] Native client command source and feedback verified");
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
                    throw new AssertionError("Native Fabric client command failed", exception);
                }
            });
            context.runOnClient(client -> net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(instance -> {
                if (!ClientVerification.completed) {
                    ClientVerification.tick();
                }
            }));
            context.waitFor(client -> ClientVerification.readyForOwnedDisconnect(), 1200);
        }
        context.runOnClient(client -> ClientVerification.completeOwnedDisconnect());
        System.out.println("[Fabric Audit] Shared visual scene passed");
    }
}
