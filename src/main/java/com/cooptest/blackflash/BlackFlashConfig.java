package com.cooptest.blackflash;

import com.cooptest.platform.FabricLoader;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BlackFlashConfig {
   public boolean todoSlideEnabled = true;
   public boolean slideRequiresYeetedPlayer = true;
   public long slideDurationMs = 6000L;
   public float slideStartSpeed = 0.95F;
   public float slideFadePower = 1.0F;
   public double slideStepBonus = 0.5;
   public boolean slideWalkOnWater = true;
   public boolean slideWalkOnLava = true;
   public boolean slideFireImmune = true;
   public boolean slideAura = true;
   public boolean slideAuraFirstPerson = true;
   public boolean slideAfterimages = true;
   public boolean slideGroundScrape = true;
   public float slideFovKick = 0.25F;
   public boolean slideTrailParticles = true;
   public boolean slideWaterParticles = true;
   public double blackFlashChance = 0.05;
   public double blackFlashZoneChance = 0.5;
   public boolean perfectDapSparks = true;
   public double perfectDapSparkChance = 0.11;
   public boolean blackFlashSilence = true;
   public float kickDamageMob = 30.0F;
   public float kickDamagePlayer = 14.0F;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static BlackFlashConfig INSTANCE = new BlackFlashConfig();

   public static BlackFlashConfig get() {
      return INSTANCE;
   }

   private static Path path() {
      return FabricLoader.getInstance().getConfigDir().resolve("coopmoves_blackflash_config.json");
   }

   static void load() {
      Path p = path();

      try {
         if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p)) {
               BlackFlashConfig c = (BlackFlashConfig)GSON.fromJson(r, BlackFlashConfig.class);
               if (c != null) {
                  INSTANCE = c;
               }
            }
         }
      } catch (Exception e) {
         System.err.println("[BlackFlash] bad config, using defaults: " + e);
         INSTANCE = new BlackFlashConfig();
      }

      try (Writer w = Files.newBufferedWriter(p)) {
         GSON.toJson(INSTANCE, w);
      } catch (Exception e) {
         System.err.println("[BlackFlash] could not write config: " + e);
      }
   }

   private BlackFlashConfig() {
   }
}
