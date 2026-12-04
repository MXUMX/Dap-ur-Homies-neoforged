package com.cooptest.platform;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

public final class ClientFeedback {
    public static void send(Object source, Component message) { ((CommandSourceStack)source).sendSuccess(() -> message, false); }
    private ClientFeedback() {}
}
