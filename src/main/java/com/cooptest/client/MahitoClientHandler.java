package com.cooptest.client;

import com.cooptest.MahitoTrollHandler;
import com.cooptest.platform.ClientPlayNetworking;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;

public class MahitoClientHandler {
   private static final Map<UUID, Long> mahitoStartTime = new HashMap<>();

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(MahitoTrollHandler.MahitoAnimPayload.ID, (payload, context) -> context.client().execute(() -> {
         UUID playerId = payload.playerId();
         mahitoStartTime.put(playerId, System.currentTimeMillis());
         if (context.client().level != null) {
            for (Player player : context.client().level.players()) {
               if (player.getUUID().equals(playerId)) {
                  if (CoopAnimationHandler.getAnimState(playerId) != CoopAnimationHandler.AnimState.MAHITO) {
                     CoopAnimationHandler.playMahitoAnimation(player);
                  }
                  break;
               }
            }
         }
      }));
   }

   public static boolean isBeingMahitod(UUID playerId) {
      return mahitoStartTime.containsKey(playerId);
   }

   public static void cleanup(UUID playerId) {
      mahitoStartTime.remove(playerId);
   }
}
