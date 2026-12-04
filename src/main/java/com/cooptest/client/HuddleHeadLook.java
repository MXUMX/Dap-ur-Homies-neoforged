package com.cooptest.client;

import com.cooptest.HuddleLook;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.zigythebird.playeranimcore.bones.AdvancedPlayerAnimBone;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;

@Environment(EnvType.CLIENT)
public final class HuddleHeadLook {
   private static final float MAX_YAW = 70.0F;
   private static final float MAX_PITCH_UP = 40.0F;
   private static final float MAX_PITCH_DOWN = 45.0F;
   private static final float SMOOTH = 0.25F;
   private static final Map<UUID, float[]> looks = new HashMap<>();
   private static float sentYaw = 999.0F;
   private static float sentPitch = 999.0F;
   private static int sendCooldown = 0;

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(
         HuddleLook.LookSyncPayload.ID, (payload, ctx) -> ctx.client().execute(() -> target(payload.player(), payload.yaw(), payload.pitch()))
      );
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player == null) {
            looks.clear();
         } else {
            UUID me = client.player.getUUID();
            if (!HuddleFreeLook.active()) {
               if (sentYaw != 999.0F && client.getConnection() != null && CoopAnimationHandler.isInHuddleAnim(me)) {
                  ClientPlayNetworking.send(new HuddleLook.LookPayload(0.0F, 0.0F));
               }

               sentPitch = 999.0F;
               sentYaw = 999.0F;
               target(me, 0.0F, 0.0F);
            } else {
               float y = HuddleFreeLook.yawOffset();
               float p = HuddleFreeLook.pitchOffset();
               target(me, y, p);
               if (--sendCooldown <= 0 && (Math.abs(y - sentYaw) > 1.5F || Math.abs(p - sentPitch) > 1.5F)) {
                  sendCooldown = 2;
                  sentYaw = y;
                  sentPitch = p;
                  ClientPlayNetworking.send(new HuddleLook.LookPayload(y, p));
               }
            }
         }
      });
   }

   private static void target(UUID id, float yaw, float pitch) {
      float[] l = looks.computeIfAbsent(id, k -> new float[4]);
      l[0] = Math.max(-70.0F, Math.min(70.0F, yaw));
      l[1] = Math.max(-40.0F, Math.min(45.0F, pitch));
   }

   public static void apply(Entity player, Function<String, AdvancedPlayerAnimBone> bones) {
      if (player != null) {
         UUID id = player.getUUID();
         float[] l = looks.get(id);
         if (l != null) {
            if (!CoopAnimationHandler.isInHuddleAnim(id)) {
               l[2] = l[3] = 0.0F;
            } else {
               l[2] += (l[0] - l[2]) * 0.25F;
               l[3] += (l[1] - l[3]) * 0.25F;
               if (!(Math.abs(l[2]) < 0.05F) || !(Math.abs(l[3]) < 0.05F)) {
                  AdvancedPlayerAnimBone head = bones.apply("head");
                  if (head != null) {
                     head.rotation.y -= (float)Math.toRadians(l[2]);
                     head.rotation.x -= (float)Math.toRadians(l[3]);
                  }
               }
            }
         }
      }
   }

   private HuddleHeadLook() {
   }
}
