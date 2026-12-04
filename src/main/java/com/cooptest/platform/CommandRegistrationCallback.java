package com.cooptest.platform;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands.CommandSelection;

@FunctionalInterface
public interface CommandRegistrationCallback {
   Event<CommandRegistrationCallback> EVENT = new Event<>();

   void register(CommandDispatcher<CommandSourceStack> var1, CommandBuildContext var2, CommandSelection var3);
}
