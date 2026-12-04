package com.cooptest.platform;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;

@FunctionalInterface
public interface ClientCommandRegistrationCallback {
   Event<ClientCommandRegistrationCallback> EVENT = new Event<>();

   void register(CommandDispatcher<CommandSourceStack> var1, CommandBuildContext var2);
}
