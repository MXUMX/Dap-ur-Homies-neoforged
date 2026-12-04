package com.cooptest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public class HeavenDapCommand {
   private static final int OP_LEVEL = 2;

   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("heavendap").requires(src -> src.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
               .executes(HeavenDapCommand::execute))
            .then(
               ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("easy").executes(ctx -> setRecMode(ctx, !ChargedDapHandler.heavenRecMode)))
                     .then(Commands.literal("on").executes(ctx -> setRecMode(ctx, true))))
                  .then(Commands.literal("off").executes(ctx -> setRecMode(ctx, false)))
            )
      );
   }

   private static int setRecMode(CommandContext<CommandSourceStack> ctx, boolean on) {
      ChargedDapHandler.heavenRecMode = on;
      if (on) {
         ((CommandSourceStack)ctx.getSource())
            .sendSuccess(() -> Component.literal("§d§l✨ Heaven Rec Mode ON §7— range 4.0, perfect 400ms, release 1500ms, heaven ready in 2.0s"), true);
      } else {
         ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("§7Heaven Rec Mode §cOFF §7— normal difficulty"), true);
      }

      return 1;
   }

   private static int execute(CommandContext<CommandSourceStack> context) {
      ServerPlayer player = ((CommandSourceStack)context.getSource()).getPlayer();
      if (player == null) {
         return 0;
      }

      ServerPlayer partner = null;
      double closest = 10.0;

      for (ServerPlayer other : player.level().players()) {
         if (other != player) {
            double d = player.distanceTo(other);
            if (d < closest) {
               closest = d;
               partner = other;
            }
         }
      }

      if (partner == null) {
         ((CommandSourceStack)context.getSource()).sendFailure(Component.literal("§cNo nearby player found (must be within 10 blocks)."));
         return 0;
      } else {
         Vec3 mid = player.position().add(partner.position()).scale(0.5).add(0.0, 1.4, 0.0);
         ServerPlayer finalPartner = partner;
         ChargedDapHandler.startHeavenDap(player, finalPartner, mid, player.level());
         ((CommandSourceStack)context.getSource())
            .sendSuccess(() -> Component.literal("§d§l✨ HEAVEN DAP triggered with " + finalPartner.getName().getString() + "!"), false);
         return 1;
      }
   }
}
