package com.cooptest.blackflash;

import com.cooptest.ChargedDapHandler;
import com.cooptest.DapPositioning;
import com.cooptest.DapSession;
import com.cooptest.DapSessionManager;
import com.cooptest.HighFiveHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.platform.CommandRegistrationCallback;
import com.cooptest.platform.PlayerLookup;
import com.cooptest.platform.ServerLifecycleEvents;
import com.cooptest.platform.ServerPlayConnectionEvents;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

public final class BlackFlashDap {
   private static final long IMPACT_DELAY_MS = 250L;
   private static final int BLACK_FLASH_ANIM = 135;
   private static final long FREEZE_MS = 1000L;
   private static final long SILENCE_SLACK_MS = 150L;
   private static final double CLEAN_DAP_SEPARATION = 1.45;
   private static final int RESULT_TIER = 1;
   private static boolean alwaysOn = false;
   private static final int ZONE_DAPS = 3;
   private static final long ZONE_MS = 10000L;
   private static final Map<UUID, Long> zoneUntil = new HashMap<>();
   private static final Map<UUID, Integer> zoneLeft = new HashMap<>();
   private static final Random RNG = new Random();
   private static final List<BlackFlashDap.Pending> PENDING = new ArrayList<>();
   private static final long FART_COOLDOWN_MS = 350L;
   private static final double FART_BACK = 0.35;
   private static final double FART_HEIGHT = 0.75;
   private static final Map<UUID, Boolean> wasSneaking = new HashMap<>();
   private static final Map<UUID, Long> lastFart = new HashMap<>();
   private static final List<BlackFlashDap.Unfreeze> UNFREEZE = new ArrayList<>();
   private static final List<BlackFlashDap.PendingSparks> SPARKS = new ArrayList<>();
   private static final long SPARKS_AFTER_PERFECT_MS = 260L;

   public static boolean isAlwaysOn() {
      return alwaysOn;
   }

   static void register() {
      ServerTickEvents.END_SERVER_TICK.register(BlackFlashDap::tick);
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
         alwaysOn = false;
         PENDING.clear();
         UNFREEZE.clear();
         SPARKS.clear();
         wasSneaking.clear();
         lastFart.clear();
         zoneUntil.clear();
         zoneLeft.clear();
      });
      ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
         wasSneaking.remove(handler.getPlayer().getUUID());
         lastFart.remove(handler.getPlayer().getUUID());
         zoneUntil.remove(handler.getPlayer().getUUID());
         zoneLeft.remove(handler.getPlayer().getUUID());
      });
      CommandRegistrationCallback.EVENT
         .register(
            (dispatcher, registryAccess, environment) -> dispatcher.register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("blackflashdap")
                           .requires(src -> src.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
                        .executes(ctx -> set((CommandSourceStack)ctx.getSource(), !alwaysOn)))
                     .then(Commands.literal("on").executes(ctx -> set((CommandSourceStack)ctx.getSource(), true))))
                  .then(Commands.literal("off").executes(ctx -> set((CommandSourceStack)ctx.getSource(), false)))
            )
         );
   }

   private static int set(CommandSourceStack source, boolean on) {
      alwaysOn = on;
      source.sendSuccess(() -> Component.literal(on ? "§4§lBLACK FLASH §r§fis ON — every dap is a black flash." : "§4§lBLACK FLASH §r§7is off."), true);
      return 1;
   }

   public static boolean rollPerfect(ServerPlayer p1, ServerPlayer p2, long timeDiffMs, long windowMs) {
      long now = System.currentTimeMillis();
      boolean zone = inZone(p1, now) || inZone(p2, now);
      double chance = chanceFor(zone, timeDiffMs, windowMs);
      if (zone) {
         spendZoneDap(p1);
         if (p2 != p1) {
            spendZoneDap(p2);
         }
      }

      return RNG.nextDouble() < chance;
   }

   private static double chanceFor(boolean zone, long timeDiffMs, long windowMs) {
      BlackFlashConfig cfg = BlackFlashConfig.get();
      return zone ? cfg.blackFlashZoneChance : cfg.blackFlashChance;
   }

   public static void testRoll(ServerPlayer p) {
      long now = System.currentTimeMillis();
      long window = ChargedDapHandler.perfectWindowMs();
      long diff = RNG.nextInt((int)Math.max(1L, window) + 1);
      boolean zone = inZone(p, now);
      int pct = (int)Math.round(chanceFor(zone, diff, window) * 100.0);
      boolean hit = rollPerfect(p, p, diff, window);
      String left = zone ? " §8(" + zoneLeft.getOrDefault(p.getUUID(), 0) + " zone daps left)" : "";
      p.sendSystemMessage(
         Component.literal(
            "§7Perfect dap §8(sync "
               + diff
               + "ms) §7— "
               + (zone ? "§4§lIN THE ZONE §r§7" : "")
               + pct
               + "% → "
               + (hit ? "§4§lBLACK FLASH!" : "§fnormal perfect dap")
               + left
         ),
         false
      );
      if (hit) {
         executeSolo(p);
      }
   }

   public static void enterZone(ServerPlayer p) {
      if (p != null) {
         zoneUntil.put(p.getUUID(), System.currentTimeMillis() + 10000L);
         zoneLeft.put(p.getUUID(), 3);
      }
   }

   public static void showLabel(ServerPlayer p) {
      showLabel(p, 1);
   }

   public static void showLabel(ServerPlayer p, int link) {
      if (p != null && !p.isRemoved()) {
         com.cooptest.neoforge.PlayerActions.message(p, Component.literal(link >= 2 ? "§4§lBLACK FLASH ×" + link + "!" : "§4§lBLACK FLASH!"), true);
      }
   }

   static void redapNext(ServerPlayer a, ServerPlayer b, int link, boolean counted) {
      if (!a.isRemoved() && a.isAlive()) {
         if (b == null || !b.isRemoved() && b.isAlive()) {
            PoseNetworking.broadcastAnimState(a, 135);
            freeze(a);
            if (b != null) {
               PoseNetworking.broadcastAnimState(b, 135);
               freeze(b);
            }

            PENDING.add(new BlackFlashDap.Pending(a, b, System.currentTimeMillis() + 250L, counted, link));
         }
      }
   }

   private static boolean inZone(ServerPlayer p, long now) {
      Long until = zoneUntil.get(p.getUUID());
      if (until == null) {
         return false;
      }

      if (now <= until && zoneLeft.getOrDefault(p.getUUID(), 0) > 0) {
         return true;
      }

      zoneUntil.remove(p.getUUID());
      zoneLeft.remove(p.getUUID());
      return false;
   }

   private static void spendZoneDap(ServerPlayer p) {
      Integer left = zoneLeft.get(p.getUUID());
      if (left != null) {
         if (left <= 1) {
            zoneLeft.remove(p.getUUID());
            zoneUntil.remove(p.getUUID());
         } else {
            zoneLeft.put(p.getUUID(), left - 1);
         }
      }
   }

   public static void execute(ServerPlayer p1, ServerPlayer p2) {
      execute(p1, p2, false);
   }

   public static void execute(ServerPlayer p1, ServerPlayer p2, boolean counted) {
      ServerLevel world = (ServerLevel)p1.level();
      com.cooptest.platform.EntityActions.swing(p1, InteractionHand.MAIN_HAND, true);
      com.cooptest.platform.EntityActions.swing(p2, InteractionHand.MAIN_HAND, true);
      ChargedDapHandler.speedHistory.remove(p1.getUUID());
      ChargedDapHandler.speedHistory.remove(p2.getUUID());
      ChargedDapHandler.chargeStartTime.remove(p1.getUUID());
      ChargedDapHandler.chargeStartTime.remove(p2.getUUID());
      ChargedDapHandler.broadcastChargeCancel(p1);
      ChargedDapHandler.broadcastChargeCancel(p2);
      Runnable start = () -> {
         PoseNetworking.broadcastAnimState(p1, 135);
         PoseNetworking.broadcastAnimState(p2, 135);
         BlackFlashHandler.silenceAround((ServerLevel)p1.level(), p1.position().add(p2.position()).scale(0.5), 400L);
         freeze(p1);
         freeze(p2);
         PENDING.add(new BlackFlashDap.Pending(p1, p2, System.currentTimeMillis() + 250L, counted, 1));
      };
      DapSession session = DapSessionManager.createSession(p1, p2, 1.45, DapSession.DapType.NORMAL_DAP);
      if (session == null) {
         start.run();
      } else {
         session.onComplete(start);
      }

      DapPositioning.closeIn(p1, p2);
      DapPositioning.faceEachOther(p1, p2);
      Vec3 mid = p1.position().add(p2.position()).scale(0.5).add(0.0, 1.2, 0.0);
      ChargedDapHandler.DapResultPayload result = new ChargedDapHandler.DapResultPayload(mid.x, mid.y, mid.z, p1.getUUID(), p2.getUUID(), 1, false);

      for (ServerPlayer other : PlayerLookup.all(world.getServer())) {
         ServerPlayNetworking.send(other, result);
      }
   }

   public static void executeSolo(ServerPlayer player) {
      PoseNetworking.broadcastAnimState(player, 135);
      BlackFlashHandler.silenceAround((ServerLevel)player.level(), player.position(), 400L);
      freeze(player);
      PENDING.add(new BlackFlashDap.Pending(player, null, System.currentTimeMillis() + 250L, false, 1));
   }

   public static void perfectDapSparks(ServerPlayer p1, ServerPlayer p2) {
      perfectDapSparks(p1, p2, () -> true);
   }

   public static void perfectDapSparks(ServerPlayer p1, ServerPlayer p2, BooleanSupplier current) {
      BlackFlashConfig cfg = BlackFlashConfig.get();
      if (cfg.perfectDapSparks && !(RNG.nextDouble() >= cfg.perfectDapSparkChance)) {
         SPARKS.add(new BlackFlashDap.PendingSparks(p1, p2, System.currentTimeMillis() + 260L, current));
      }
   }

   private static void tickSparks(long now) {
      if (!SPARKS.isEmpty()) {
         Iterator<BlackFlashDap.PendingSparks> it = SPARKS.iterator();
         List<BlackFlashDap.PendingSparks> due = new ArrayList<>();

         while (it.hasNext()) {
            BlackFlashDap.PendingSparks sp = it.next();
            if (!sp.current().getAsBoolean()) { it.remove(); continue; }
            if (now >= sp.atMs()) {
               it.remove();
               due.add(sp);
            }
         }

         for (BlackFlashDap.PendingSparks sp : due) {
            ServerPlayer a = sp.p1();
            ServerPlayer b = sp.p2();
            if (sp.current().getAsBoolean() && !a.isRemoved() && !b.isRemoved() && a.level() == b.level()
                  && a.level().getServer().getPlayerList().getPlayer(a.getUUID()) == a
                  && b.level().getServer().getPlayerList().getPlayer(b.getUUID()) == b) {
               Vec3 pa = a.position();
               Vec3 pb = b.position();
               Vec3 center = pa.add(pb).scale(0.5).add(0.0, 1.2, 0.0);
               Vec3 axis = new Vec3(pb.x - pa.x, 0.0, pb.z - pa.z);
               if (axis.lengthSqr() < 1.0E-4) {
                  axis = HighFiveHandler.horizontalForward(a);
               }

               BlackFlashHandler.fire((ServerLevel)a.level(), center, Math.min(pa.y, pb.y), axis, 2);
            }
         }
      }
   }

   private static void freeze(ServerPlayer p) {
      ServerPlayNetworking.send(p, new ChargedDapHandler.PerfectDapFreezePayload(true));
      ChargedDapHandler.setBlockingAnimation(p.getUUID(), 1000L);
      UNFREEZE.removeIf(u -> u.id().equals(p.getUUID()));
      UNFREEZE.add(new BlackFlashDap.Unfreeze(p.getUUID(), System.currentTimeMillis() + 1000L));
   }

   private static void tickUnfreeze(MinecraftServer server) {
      if (!UNFREEZE.isEmpty()) {
         long now = System.currentTimeMillis();
         Iterator<BlackFlashDap.Unfreeze> it = UNFREEZE.iterator();

         while (it.hasNext()) {
            BlackFlashDap.Unfreeze u = it.next();
            if (now >= u.atMs()) {
               it.remove();
               ServerPlayer p = server.getPlayerList().getPlayer(u.id());
               if (p != null) {
                  ServerPlayNetworking.send(p, new ChargedDapHandler.PerfectDapFreezePayload(false));
               }
            }
         }
      }
   }

   private static void tickFarts(MinecraftServer server) {
      if (!alwaysOn) {
         if (!wasSneaking.isEmpty()) {
            wasSneaking.clear();
         }
      } else {
         long now = System.currentTimeMillis();

         for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            boolean sneaking = p.isShiftKeyDown() && p.isAlive() && !p.isSpectator();
            boolean was = wasSneaking.getOrDefault(id, false);
            wasSneaking.put(id, sneaking);
            if (sneaking && !was && now - lastFart.getOrDefault(id, 0L) >= 350L) {
               lastFart.put(id, now);
               Vec3 fwd = HighFiveHandler.horizontalForward(p);
               Vec3 feet = p.position();
               Vec3 butt = feet.subtract(fwd.scale(0.35)).add(0.0, 0.75, 0.0);
               BlackFlashHandler.fire((ServerLevel)p.level(), butt, feet.y, fwd, true);
            }
         }
      }
   }

   private static void tick(MinecraftServer server) {
      tickFarts(server);
      tickUnfreeze(server);
      tickSparks(System.currentTimeMillis());
      if (!PENDING.isEmpty()) {
         long now = System.currentTimeMillis();
         Iterator<BlackFlashDap.Pending> it = PENDING.iterator();

         while (it.hasNext()) {
            BlackFlashDap.Pending p = it.next();
            if (now >= p.fireAtMs()) {
               it.remove();
               ServerPlayer a = p.p1();
               ServerPlayer b = p.p2();
               if (b == null) {
                  if (!a.isRemoved() && a.isAlive()) {
                     Vec3 fwd = HighFiveHandler.horizontalForward(a);
                     Vec3 feet = a.position();
                     Vec3 center = feet.add(fwd.scale(1.5)).add(0.0, 1.2, 0.0);
                     BlackFlashHandler.fire((ServerLevel)a.level(), center, feet.y, fwd, BlackFlashHandler.BlackFlashPayload.forLink(p.chain()));
                     BlackFlashRewards.grant(a);
                     enterZone(a);
                     showLabel(a, p.chain());
                     BlackFlashRedap.open(a, null, p.chain(), false);
                  }
               } else if (!a.isRemoved() && !b.isRemoved() && a.isAlive() && b.isAlive() && a.level() == b.level()) {
                  Vec3 pa = a.position();
                  Vec3 pb = b.position();
                  Vec3 center = pa.add(pb).scale(0.5).add(0.0, 1.2, 0.0);
                  Vec3 axis = new Vec3(pb.x - pa.x, 0.0, pb.z - pa.z);
                  if (axis.lengthSqr() < 1.0E-4) {
                     axis = HighFiveHandler.horizontalForward(a);
                  }

                  BlackFlashHandler.fire((ServerLevel)a.level(), center, Math.min(pa.y, pb.y), axis, BlackFlashHandler.BlackFlashPayload.forLink(p.chain()));
                  BlackFlashRewards.grant(a);
                  BlackFlashRewards.grant(b);
                  enterZone(a);
                  enterZone(b);
                  if (p.counted()) {
                     BlackFlashStats.addDap(a);
                     BlackFlashStats.addDap(b);
                  }

                  showLabel(a, p.chain());
                  showLabel(b, p.chain());
                  BlackFlashRedap.open(a, b, p.chain(), p.counted());
               }
            }
         }
      }
   }

   private BlackFlashDap() {
   }

   private record Pending(ServerPlayer p1, ServerPlayer p2, long fireAtMs, boolean counted, int chain) {
   }

   private record PendingSparks(ServerPlayer p1, ServerPlayer p2, long atMs, BooleanSupplier current) {
   }

   private record Unfreeze(UUID id, long atMs) {
   }
}
