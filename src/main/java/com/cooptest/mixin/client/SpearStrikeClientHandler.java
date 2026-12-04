package com.cooptest.mixin.client;

import com.cooptest.SpearStrikeHandler;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class SpearStrikeClientHandler {
   private static int targetId = -2;
   private static float speed;
   private static float turn;
   private static boolean missile;

   private SpearStrikeClientHandler() {
   }

   public static boolean isSteering() {
      return targetId != -2;
   }

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(SpearStrikeHandler.SpearLockPayload.ID, (p, ctx) -> {
         targetId = p.targetId();
         speed = p.speed();
         turn = p.turn();
         missile = p.missile();
      });
      ClientTickEvents.END_CLIENT_TICK.register(SpearStrikeClientHandler::tick);
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> clear());
   }

   private static void clear() {
      targetId = -2;
   }

   private static void tick(Minecraft mc) {
      if (mc.player == null || mc.level == null) {
         clear();
      } else if (targetId != -2) {
         if (!mc.player.onGround() && !mc.player.isPassenger()) {
            Vec3 want;
            if (targetId >= 0) {
               Entity t = mc.level.getEntity(targetId);
               if (t == null || !t.isAlive()) {
                  clear();
                  return;
               }

               want = t.getBoundingBox().getCenter().subtract(mc.player.getBoundingBox().getCenter());
               if (want.lengthSqr() < 1.0E-6) {
                  return;
               }

               want = want.normalize();
            } else {
               if (!missile) {
                  return;
               }

               want = mc.player.getLookAngle().normalize();
            }

            Vec3 v = mc.player.getDeltaMovement();
            double sp = missile ? speed : Math.max(v.length(), speed);
            Vec3 cur = v.lengthSqr() > 1.0E-6 ? v.normalize() : want;
            Vec3 dir = cur.scale(1.0 - turn).add(want.scale(turn)).normalize();
            mc.player.setDeltaMovement(dir.scale(sp));
            mc.player.resetFallDistance();
         } else {
            clear();
         }
      }
   }
}
