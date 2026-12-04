package com.cooptest.client.compat;

import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.FabricLoader;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;

@Environment(EnvType.CLIENT)
public final class PunchyCompat {
   private static final String KEY = "coopmoves";

   private PunchyCompat() {
   }

   public static void init() {
      if (FabricLoader.getInstance().isModLoaded("punchy")) {
         try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            Method disable = api.getMethod("disable", String.class, BooleanSupplier.class);
            disable.invoke(null, "coopmoves", (BooleanSupplier) PunchyCompat::ourHandsShowing);
         } catch (Throwable t) {
            System.err.println("[CoopMoves] Punchy compat failed to register: " + t);
         }
      }
   }

   static boolean ourHandsShowing() {
      Minecraft client = Minecraft.getInstance();
      return client.player == null ? false : FirstPersonAnimationTest.isActive() && CoopAnimationHandler.isAnimating(client.player.getUUID());
   }
}
