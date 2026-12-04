package com.cooptest.platform;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;

public final class ResourceManagerHelper {
   static final List<PreparableReloadListener> CLIENT = new ArrayList<>();
   private static final ResourceManagerHelper CLIENT_HELPER = new ResourceManagerHelper(true);
   private static final ResourceManagerHelper SERVER_HELPER = new ResourceManagerHelper(false);
   private final boolean client;

   private ResourceManagerHelper(boolean client) {
      this.client = client;
   }

   public static ResourceManagerHelper get(PackType type) {
      return type == PackType.CLIENT_RESOURCES ? CLIENT_HELPER : SERVER_HELPER;
   }

   public void registerReloadListener(PreparableReloadListener listener) {
      if (this.client) {
         CLIENT.add(listener);
      }
   }
}
