package com.cooptest.neoforge;

import com.cooptest.MahitoItems;
import com.cooptest.ModEffects;
import com.cooptest.ModSounds;
import com.cooptest.TestCoop;
import com.cooptest.TestCoopClient;
import com.cooptest.platform.PlatformNeoForge;
import com.cooptest.platform.PlatformNeoForgeClient;
import net.minecraft.core.registries.Registries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod("coopmoves")
public final class CoopMovesNeoForge {
   public CoopMovesNeoForge(IEventBus modBus) {
      PlatformNeoForge.init(modBus);
      modBus.addListener((net.neoforged.neoforge.registries.RegisterEvent e) -> {
         if (e.getRegistryKey().equals(Registries.SOUND_EVENT)) {
            ModSounds.register();
         } else if (e.getRegistryKey().equals(Registries.MOB_EFFECT)) {
            ModEffects.register();
         } else if (e.getRegistryKey().equals(Registries.ITEM)) {
            MahitoItems.registerItems();
         } else if (e.getRegistryKey().equals(Registries.POTION)) {
            MahitoItems.register();
         }
      });
      new TestCoop().onInitialize();
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         CoopMovesNeoForge.ClientInit.init(modBus);
      }
   }

   private static final class ClientInit {
      static void init(IEventBus modBus) {
         PlatformNeoForgeClient.init(modBus);
         new TestCoopClient().onInitializeClient();
      }
   }
}
