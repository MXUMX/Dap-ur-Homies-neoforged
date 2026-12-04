package com.cooptest.platform;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;

public final class FabricLoader {
   private static final FabricLoader INSTANCE = new FabricLoader();
   private final FabricLoader.ObjectShare objectShare = new FabricLoader.ObjectShare();

   public static FabricLoader getInstance() {
      return INSTANCE;
   }

   public boolean isModLoaded(String id) {
      ModList list = ModList.get();
      return list != null ? list.isLoaded(id) : LoadingModList.get().getModFileById(id) != null;
   }

   public Path getConfigDir() {
      return FMLPaths.CONFIGDIR.get();
   }

   public Path getGameDir() {
      return FMLPaths.GAMEDIR.get();
   }

   public EnvType getEnvironmentType() {
      return FMLEnvironment.getDist().isClient() ? EnvType.CLIENT : EnvType.SERVER;
   }

   public FabricLoader.ObjectShare getObjectShare() {
      return this.objectShare;
   }

   private FabricLoader() {
   }

   public static final class ObjectShare {
      private final Map<String, Object> map = new ConcurrentHashMap<>();

      public Object get(String key) {
         return this.map.get(key);
      }

      public Object put(String key, Object value) {
         return value == null ? this.map.remove(key) : this.map.put(key, value);
      }

      public Object remove(String key) {
         return this.map.remove(key);
      }
   }
}
