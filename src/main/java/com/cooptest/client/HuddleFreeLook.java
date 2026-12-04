package com.cooptest.client;

import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

@Environment(EnvType.CLIENT)
public final class HuddleFreeLook {
   private static final float MAX_YAW = 135.0F;
   private static final float SENS = 0.15F;
   private static float yawOffset = 0.0F;
   private static float pitchOffset = 0.0F;

   public static boolean active() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && HuddleClientHandler.isCameraPinned();
   }

   public static void look(double dx, double dy) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         yawOffset = Mth.clamp(yawOffset + (float)dx * 0.15F, -135.0F, 135.0F);
         float bodyPitch = mc.player.getXRot();
         pitchOffset = Mth.clamp(pitchOffset + (float)dy * 0.15F, -90.0F - bodyPitch, 90.0F - bodyPitch);
      }
   }

   public static float yawOffset() {
      return active() ? yawOffset : 0.0F;
   }

   public static float pitchOffset() {
      return active() ? pitchOffset : 0.0F;
   }

   public static void register() {
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (!active()) {
            yawOffset = 0.0F;
            pitchOffset = 0.0F;
         }
      });
   }

   private HuddleFreeLook() {
   }
}
