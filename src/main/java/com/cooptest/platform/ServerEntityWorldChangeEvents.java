package com.cooptest.platform;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class ServerEntityWorldChangeEvents {
   public static final Event<ServerEntityWorldChangeEvents.AfterPlayerChange> AFTER_PLAYER_CHANGE_WORLD = new Event<>();

   private ServerEntityWorldChangeEvents() {
   }

   @FunctionalInterface
   public interface AfterPlayerChange {
      void afterChangeWorld(ServerPlayer var1, ServerLevel var2, ServerLevel var3);
   }
}
