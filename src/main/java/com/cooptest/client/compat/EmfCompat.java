package com.cooptest.client.compat;

import com.cooptest.platform.FabricLoader;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public final class EmfCompat {
   public static void init() {
      if (FabricLoader.getInstance().isModLoaded("entity_model_features")) {
         try {
            Class<?> api = Class.forName("traben.entity_model_features.EMFAnimationApi");
            Method reg = null;

            for (Method m : api.getMethods()) {
               if (m.getName().equals("registerPauseCondition") && m.getParameterCount() == 1) {
                  reg = m;
               }
            }

            if (reg == null) {
               return;
            }

            Class<?> fn = reg.getParameterTypes()[0];
            Object condition = Proxy.newProxyInstance(
               fn.getClassLoader(),
               new Class[]{fn},
               EmfPauseCondition.INSTANCE
            );
            reg.invoke(null, condition);
         } catch (Throwable t) {
            System.err.println("[CoopMod] EMF pause hook not available: " + t);
         }
      }
   }

   private EmfCompat() {
   }
}
