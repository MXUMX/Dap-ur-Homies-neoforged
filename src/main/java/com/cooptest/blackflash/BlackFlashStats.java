package com.cooptest.blackflash;

import com.cooptest.platform.CommandRegistrationCallback;
import com.cooptest.platform.FabricLoader;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class BlackFlashStats {
   private static final int TOP_N = 10;
   private static final Map<UUID, BlackFlashStats.Entry> STATS = new HashMap<>();
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private static Path savePath() {
      return FabricLoader.getInstance().getConfigDir().resolve("coopmoves_blackflash.json");
   }

   public static void addDap(ServerPlayer p) {
      if (p != null) {
         entry(p).daps++;
         save();
      }
   }

   private static BlackFlashStats.Entry entry(ServerPlayer p) {
      BlackFlashStats.Entry e = STATS.computeIfAbsent(p.getUUID(), k -> new BlackFlashStats.Entry());
      e.name = p.getName().getString();
      return e;
   }

   static void load() {
      try {
         Path p = savePath();
         if (!Files.exists(p)) {
            return;
         }

         try (Reader r = Files.newBufferedReader(p)) {
            Map<UUID, BlackFlashStats.Entry> loaded = (Map<UUID, BlackFlashStats.Entry>)GSON.fromJson(
               r, (new TypeToken<Map<UUID, BlackFlashStats.Entry>>() {}).getType()
            );
            if (loaded != null) {
               STATS.putAll(loaded);
            }
         }
      } catch (Exception e) {
         System.err.println("[BlackFlash] could not load stats: " + e);
      }
   }

   private static void save() {
      try (Writer w = Files.newBufferedWriter(savePath())) {
         GSON.toJson(STATS, w);
      } catch (Exception e) {
         System.err.println("[BlackFlash] could not save stats: " + e);
      }
   }

   static void register() {
      load();
      CommandRegistrationCallback.EVENT
         .register(
            (dispatcher, registryAccess, environment) -> dispatcher.register(
               (LiteralArgumentBuilder)Commands.literal("handshake").then(Commands.literal("blackflash").executes(ctx -> {
                  show(((CommandSourceStack)ctx.getSource()).getPlayerOrException());
                  return 1;
               }))
            )
         );
   }

   private static void show(ServerPlayer me) {
      List<Map.Entry<UUID, BlackFlashStats.Entry>> rows = new ArrayList<>(STATS.entrySet());
      rows.removeIf(r -> r.getValue().total() <= 0);
      rows.sort((a, b) -> Integer.compare(b.getValue().total(), a.getValue().total()));
      com.cooptest.neoforge.PlayerActions.message(me, Component.literal("§4§l⚡ BLACK FLASH LEADERBOARD"), false);
      if (rows.isEmpty()) {
         com.cooptest.neoforge.PlayerActions.message(me, Component.literal("§7Nobody has landed a black flash yet."), false);
      } else {
         int myRank = -1;

         for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).getKey().equals(me.getUUID())) {
               myRank = i;
            }

            if (i < 10) {
               com.cooptest.neoforge.PlayerActions.message(me, line(i + 1, rows.get(i).getValue(), rows.get(i).getKey().equals(me.getUUID())), false);
            }
         }

         if (myRank >= 10) {
            com.cooptest.neoforge.PlayerActions.message(me, Component.literal("§8..."), false);
            com.cooptest.neoforge.PlayerActions.message(me, line(myRank + 1, rows.get(myRank).getValue(), true), false);
         } else if (myRank < 0) {
            com.cooptest.neoforge.PlayerActions.message(me, Component.literal("§7You haven't landed one yet."), false);
         }
      }
   }

   private static Component line(int rank, BlackFlashStats.Entry e, boolean you) {
      String medal = switch (rank) {
         case 1 -> "§6";
         case 2 -> "§f";
         case 3 -> "§c";
         default -> "§7";
      };
      return Component.literal(
         medal + "#" + rank + " " + (you ? "§a" : "§f") + e.name + " §8— §4§l" + e.total() + " §7black flash" + (e.total() == 1 ? "" : "es")
      );
   }

   private BlackFlashStats() {
   }

   public static final class Entry {
      public String name = "?";
      public int daps = 0;
      public int kicks = 0;

      int total() {
         return this.daps;
      }
   }
}
