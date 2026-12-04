package com.cooptest.platform;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

public final class ClientFeedback {
    public static void send(Object source, Component message) { ((FabricClientCommandSource)source).sendFeedback(message); }
    private ClientFeedback() {}
}
