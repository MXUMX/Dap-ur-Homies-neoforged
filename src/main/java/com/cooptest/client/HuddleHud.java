package com.cooptest.client;

import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class HuddleHud {
   private static final int ABOVE_HOTBAR = 100;
   private static final int FACE = 8;
   private static int face = 8;
   private static final int RADIUS = 15;
   private static final int DOTS = 28;
   private static final float SHAKE_PX = 0.9F;
   private static final double MEMBER_RANGE = 6.0;
   private static final int CYAN = -13383972;
   private static final int GOLD = -13261;
   private static final int TRACK = 1442840575;
   private static final Map<UUID, Long> bounces = new HashMap<>();
   private static long flashUntil = 0L;
   private static long shatterAt = -1L;

   private static int faceFor(int n) {
      return n <= 3 ? 8 : (n <= 5 ? 7 : (n <= 7 ? 6 : 5));
   }

   public static void bounce(UUID who) {
      if (who != null) {
         bounces.put(who, System.currentTimeMillis());
      }
   }

   public static void flash(long ms) {
      flashUntil = Math.max(flashUntil, System.currentTimeMillis() + ms);
   }

   public static void shatter() {
      shatterAt = System.currentTimeMillis();
   }

   public static void render(GuiGraphicsExtractor ctx, float tickDelta, boolean barActive, float fill, Set<UUID> holders, int holdingCount, int holdingOf) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && !com.cooptest.platform.ClientAccess.hudHidden(mc)) {
         List<AbstractClientPlayer> members = members(mc);
         face = faceFor(members.size());
         int cx = ctx.guiWidth() / 2;
         int cy = ctx.guiHeight() - 100;
         long now = System.currentTimeMillis();
         boolean afterSuccess = shatterAt >= 0L && now - shatterAt < 2500L;
         if (barActive) {
            drawCircle(ctx, mc, members, cx, cy, tickDelta, fill);
         } else if (!afterSuccess && CoopAnimationHandler.getAnimState(mc.player.getUUID()) != CoopAnimationHandler.AnimState.HUDDLE_END) {
            drawCrest(ctx, mc, members, cx, cy, holders, holdingCount, holdingOf);
         }

         if (afterSuccess) {
            drawShards(ctx, cx, cy, now);
         }

         drawBreak(ctx, mc, cx, cy);
      }
   }

   private static void drawCrest(
      GuiGraphicsExtractor ctx, Minecraft mc, List<AbstractClientPlayer> members, int cx, int cy, Set<UUID> holders, int holdingCount, int holdingOf
   ) {
      int n = members.size();
      int gap = 2;
      int w = n * face + (n - 1) * gap + 6;
      int h = face + 6;
      int x0 = cx - w / 2;
      int y0 = cy - h / 2;
      ctx.fill(x0 + 1, y0, x0 + w - 1, y0 + h, -1610612736);
      ctx.fill(x0, y0 + 1, x0 + 1, y0 + h - 1, -1610612736);
      ctx.fill(x0 + w - 1, y0 + 1, x0 + w, y0 + h - 1, -1610612736);
      int fx = x0 + 3;

      for (AbstractClientPlayer p : members) {
         boolean holding = holders.contains(p.getUUID());
         drawFace(ctx, mc, p, fx, y0 + 3, p == mc.player);
         if (holding) {
            ctx.fill(fx, y0 + 3, fx + face, y0 + 3 + face, -1342177280);
         }

         fx += face + gap;
      }

      String sub = holdingCount > 0 ? "§7let go of §fG §8" + (holdingOf - holdingCount) + "/" + holdingOf : "§7get ready";
      int sw = mc.font.width(sub);
      ctx.text(mc.font, sub, cx - sw / 2, y0 + h + 3, -1, true);
   }

   private static void drawCircle(GuiGraphicsExtractor ctx, Minecraft mc, List<AbstractClientPlayer> members, int cx, int cy, float tickDelta, float fill) {
      fill = Math.max(0.0F, Math.min(1.0F, fill));
      int lit = Math.round(fill * 28.0F);
      int on = fill >= 0.68F ? -13261 : -13383972;
      boolean shattered = shatterAt >= 0L && System.currentTimeMillis() - shatterAt < 2500L;
      if (System.currentTimeMillis() < flashUntil) {
         on = -1;
      }

      for (int i = 0; i < 28 && !shattered; i++) {
         double a = (-Math.PI / 2) + (Math.PI * 2) * i / 28.0;
         int dx = cx + (int)Math.round(Math.cos(a) * 15.0);
         int dy = cy + (int)Math.round(Math.sin(a) * 15.0);
         ctx.fill(dx - 2, dy - 2, dx + 2, dy + 2, -1442840576);
         ctx.fill(dx - 1, dy - 1, dx + 1, dy + 1, i >= lit && System.currentTimeMillis() >= flashUntil ? 1442840575 : on);
      }

      Vec3 centre = Vec3.ZERO;

      for (AbstractClientPlayer p : members) {
         centre = centre.add(p.getPosition(tickDelta));
      }

      centre = centre.scale(1.0 / Math.max(1, members.size()));
      double yaw = Math.toRadians(com.cooptest.platform.ClientAccess.camera(mc).yRot());
      double fx = -Math.sin(yaw);
      double fz = Math.cos(yaw);
      double rx = -Math.cos(yaw);
      double rz = -Math.sin(yaw);

      for (AbstractClientPlayer p : members) {
         Vec3 v = p.getPosition(tickDelta).subtract(centre);
         double sx = v.x * rx + v.z * rz;
         double sy = v.x * fx + v.z * fz;
         double len = Math.sqrt(sx * sx + sy * sy);
         if (len < 0.001) {
            sx = 0.0;
            sy = -1.0;
            len = 1.0;
         }

         int px = cx + (int)Math.round(sx / len * 15.0) - face / 2;
         int py = cy - (int)Math.round(sy / len * 15.0) - face / 2;
         drawFace(ctx, mc, p, px, py, p == mc.player);
      }

      long t = System.currentTimeMillis();
      int jx = Math.round((float)Math.sin(t / 55.0) * 0.9F);
      int jy = Math.round((float)Math.cos(t / 43.0) * 0.9F);
      drawKey(ctx, mc, "G", cx + jx, cy + jy);
   }

   private static void drawFace(GuiGraphicsExtractor ctx, Minecraft mc, AbstractClientPlayer p, int x, int y, boolean self) {
      Long b = bounces.get(p.getUUID());
      if (b != null) {
         long age = System.currentTimeMillis() - b;
         if (age < 160L) {
            y -= (int)Math.round(Math.sin(age / 160.0 * Math.PI) * 3.0);
         }
      }

      ctx.fill(x - 1, y - 1, x + face + 1, y + face + 1, self ? -1 : -15066598);
      PlayerInfo entry = mc.getConnection() != null ? mc.getConnection().getPlayerInfo(p.getUUID()) : null;
      if (entry != null) {
         var skin = entry.getSkin().body().texturePath();
         ctx.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin, x, y, 8, 8, face, face, 8, 8, 64, 64);
         ctx.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin, x, y, 40, 8, face, face, 8, 8, 64, 64);
      } else {
         ctx.fill(x, y, x + face, y + face, -8750470);
      }
   }

   private static void drawShards(GuiGraphicsExtractor ctx, int cx, int cy, long now) {
      long age = now - shatterAt;
      if (age <= 520L) {
         float k = (float)age / 520.0F;
         int alpha = Math.round((1.0F - k) * 4.0F) * 63;
         if (alpha > 0) {
            for (int i = 0; i < 28; i++) {
               double a = (-Math.PI / 2) + (Math.PI * 2) * i / 28.0;
               double r = 15.0F + k * 26.0F + i % 3 * k * 6.0F;
               int x = cx + (int)Math.round(Math.cos(a) * r);
               int y = cy + (int)Math.round(Math.sin(a) * r);
               ctx.fill(x - 1, y - 1, x + 1, y + 1, alpha << 24 | 16763955);
            }
         }
      }
   }

   private static void drawBreak(GuiGraphicsExtractor ctx, Minecraft mc, int cx, int cy) {
      float left = HuddleClientHandler.breakLeft();
      if (!(left <= 0.0F)) {
         boolean sent = HuddleClientHandler.breakSent();
         String label = sent ? "§aBREAK!" : "§fBREAK!";
         int lw = mc.font.width(label);
         int ty = cy - 15 - 18;
         int total = 12 + lw;
         int x0 = cx - total / 2;
         int kx = x0 + 4;
         int ky = ty + 3 + (sent ? 1 : 0);
         ctx.fill(kx - 4, ky - 4 + 1, kx + 5, ky + 5 + (sent ? 0 : 1), sent ? -12809146 : -8750470);
         ctx.fill(kx - 4, ky - 4, kx + 5, ky + 5, sent ? -8519798 : -986896);
         int gw = mc.font.width("G");
         ctx.text(mc.font, "G", kx - gw / 2 + 1, ky - 3, -15000805, false);
         ctx.text(mc.font, label, x0 + 12, ty, -1, true);
         int bw = 24;
         int bx = cx - bw / 2;
         int by = ty + 11;
         ctx.fill(bx, by, bx + bw, by + 1, -2013265920);
         ctx.fill(bx, by, bx + Math.round(bw * left), by + 1, sent ? -8519798 : -13261);
      }
   }

   private static void drawKey(GuiGraphicsExtractor ctx, Minecraft mc, String label, int cx, int cy) {
      int s = 9;
      int x = cx - s / 2;
      int y = cy - s / 2;
      ctx.fill(x, y + 1, x + s, y + s + 1, -8750470);
      ctx.fill(x, y, x + s, y + s, -986896);
      int lw = mc.font.width(label);
      ctx.text(mc.font, label, cx - lw / 2 + 1, y + 1, -15000805, false);
   }

   private static List<AbstractClientPlayer> members(Minecraft mc) {
      List<AbstractClientPlayer> out = new ArrayList<>();
      out.add(mc.player);
      List<AbstractClientPlayer> others = new ArrayList<>();

      for (AbstractClientPlayer p : mc.level.players()) {
         if (p != mc.player && !(p.distanceToSqr(mc.player) > 36.0) && CoopAnimationHandler.isInHuddleAnim(p.getUUID())) {
            others.add(p);
         }
      }

      others.sort(Comparator.comparing(Entity::getUUID));
      out.addAll(others);
      return out;
   }

   private HuddleHud() {
   }
}
