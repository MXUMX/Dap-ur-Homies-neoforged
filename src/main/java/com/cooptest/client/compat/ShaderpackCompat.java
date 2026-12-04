package com.cooptest.client.compat;

import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.FabricLoader;
import java.lang.reflect.Method;

@Environment(EnvType.CLIENT)
public final class ShaderpackCompat {
   private static boolean looked = false;
   private static Object api;
   private static Method inUse;

   public static boolean shaderPackInUse() {
      if (!looked) {
         looked = true;
         if (FabricLoader.getInstance().isModLoaded("iris")) {
            try {
               Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
               api = c.getMethod("getInstance").invoke(null);
               inUse = c.getMethod("isShaderPackInUse");
            } catch (Throwable t) {
               System.err.println("[CoopMod] Iris found but its API isn't — shaderpack impact frames off: " + t);
               api = null;
            }
         }
      }

      if (api == null) {
         return false;
      }

      try {
         return (Boolean)inUse.invoke(api);
      } catch (Throwable t) {
         return false;
      }
   }

   private ShaderpackCompat() {
   }
}
