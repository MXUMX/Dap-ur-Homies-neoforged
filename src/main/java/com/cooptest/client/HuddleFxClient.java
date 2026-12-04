package com.cooptest.client;

import com.cooptest.HuddleFx;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class HuddleFxClient {
   static final double PX = 0.0625;
   static final double HAND_H = 1.2;
   static final double RALLY_R = 2.6;
   static final double BEAM_H = 40.0;
   static final int MAX_LIVE = 90;
   static final long STALE_MS = 3000L;
   static final int WHITE = 16777215;
   static final int CYAN = 3393244;
   static final int TEAL = 3991210;
   static final int GOLD = 16763955;
   static final int GREY = 9211020;
   static final int DIRT = 8806467;
   static final int GRASS = 6329916;
   static final int BEAM = 7926015;
   private static final Map<Long, HuddleFxClient.Huddle> huddles = new HashMap<>();
   private static final Map<Long, HuddleFxClient.Beacon> beacons = new HashMap<>();
   private static final List<HuddleFxClient.Px> pixels = new ArrayList<>();
   private static final List<long[]> pendingBreaks = new ArrayList<>();
   private static final Random R = new Random();
   private static long lastFrame = 0L;
   private static long lastMote = 0L;
   private static final long[][] BEATS = new long[][]{{667L, 1458L}, {417L}, {333L}, {542L}};

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(HuddleFx.FxPayload.ID, (p, ctx) -> ctx.client().execute(() -> onFx(p)));
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(HuddleFxClient::clear));
      HuddleFxDraw.register();
   }

   private static void clear() {
      huddles.clear();
      beacons.clear();
      pixels.clear();
      pendingBreaks.clear();
   }

   private static void onFx(HuddleFx.FxPayload p) {
      long now = System.currentTimeMillis();
      Vec3 pos = new Vec3(p.x(), p.y(), p.z());
      switch (p.kind()) {
         case 0: {
            HuddleFxClient.Huddle hxx = huddles.get(p.id());
            if (hxx == null) {
               hxx = new HuddleFxClient.Huddle();
               huddles.put(p.id(), hxx);
               formKick(pos);
            }

            boolean stageUp = hxx.state >= 1 && p.arg() > hxx.state;
            if (p.arg() != hxx.state || hxx.stateAt == 0L) {
               hxx.stateAt = now;
               hxx.lastPhase = -1L;
            }

            hxx.c = pos;
            hxx.state = p.arg();
            hxx.seen = now;
            if (stageUp && isLocalMember(pos)) {
               CoopCameraShakeHandler.shake(0.45F, 140L);
               HuddleHud.flash(140L);
            }
            break;
         }
         case 1: {
            HuddleFxClient.Huddle hxx = huddles.get(p.id());
            int st = Math.max(1, p.arg());
            burst(pos.add(0.0, 1.2, 0.0), st >= 2 ? 2 : 1, 1.2, stageColour(st), false);
            if (p.whoMost() != 0L || p.whoLeast() != 0L) {
               HuddleHud.bounce(new UUID(p.whoMost(), p.whoLeast()));
            }

            if (hxx != null) {
               hxx.seen = now;
               hxx.lastPulse = now;
            }
            break;
         }
         case 2: {
            HuddleFxClient.Huddle hx = huddles.computeIfAbsent(p.id(), k -> new HuddleFxClient.Huddle());
            hx.c = pos;
            hx.state = 3;
            hx.seen = now;
            hx.successAt = now;
            if (isLocalMember(pos)) {
               HuddleHud.shatter();
            }
            break;
         }
         case 3: {
            HuddleFxClient.Huddle hxx = huddles.remove(p.id());
            Vec3 hpx = pos.add(0.0, 1.2, 0.0);
            int n = hxx != null ? Math.max(3, clusterCount(hxx.state)) : 5;

            for (int i = 0; i < n; i++) {
               double a = i * Math.PI * 2.0 / n;
               spawn(hpx.x + Math.cos(a) * 0.25, hpx.y, hpx.z + Math.sin(a) * 0.25, 0.0, 0.2, 0.0, 9.0, 1300L, 9211020, 1.0);
            }
            break;
         }
         case 4: {
            HuddleFxClient.Huddle h = huddles.get(p.id());
            if (h != null && h.successAt < 0L) {
               huddles.remove(p.id());
            }
            break;
         }
         case 5: {
            HuddleFxClient.Beacon bx = beacons.get(p.id());
            if (bx == null) {
               bx = new HuddleFxClient.Beacon();
               beacons.put(p.id(), bx);
               bx.litAt = now - Math.max(0, p.arg());
            }

            bx.p = pos;
            break;
         }
         case 6: {
            HuddleFxClient.Beacon b = beacons.get(p.id());
            if (b != null && b.offAt < 0L) {
               b.offAt = now;
            }
            break;
         }
         case 7: {
            Vec3 hp = pos.add(0.0, 1.2, 0.0);
            burst(hp, 10, 2.6, 16777215, true);
            if (isLocalMember(pos)) {
               HuddleHud.flash(120L);
            }
            break;
         }
         case 8: {
            pendingBreaks.add(new long[]{now + 250L, Double.doubleToLongBits(pos.x), Double.doubleToLongBits(pos.y), Double.doubleToLongBits(pos.z)});
         }
      }
   }

   private static void formKick(Vec3 c) {
      for (int i = 0; i < 14; i++) {
         double a = R.nextDouble() * Math.PI * 2.0;
         double r = 0.8 + R.nextDouble() * 0.4;
         spawn(
            c.x + Math.cos(a) * r,
            c.y + 0.05,
            c.z + Math.sin(a) * r,
            (R.nextDouble() - 0.5) * 0.8,
            1.6 + R.nextDouble() * 1.2,
            (R.nextDouble() - 0.5) * 0.8,
            9.0,
            650L,
            R.nextBoolean() ? 8806467 : 6329916,
            1.0
         );
      }
   }

   private static HuddleFxClient.Px spawn(double x, double y, double z, double vx, double vy, double vz, double g, long life, int rgb, double size) {
      if (pixels.size() >= 90) {
         pixels.remove(0);
      }

      HuddleFxClient.Px p = new HuddleFxClient.Px();
      p.x = x;
      p.y = y;
      p.z = z;
      p.vx = vx;
      p.vy = vy;
      p.vz = vz;
      p.g = g;
      p.born = System.currentTimeMillis();
      p.life = life;
      p.rgb = rgb;
      p.size = size;
      pixels.add(p);
      return p;
   }

   private static void burst(Vec3 at, int n, double speed, int rgb, boolean big) {
      for (int i = 0; i < n; i++) {
         double a = R.nextDouble() * Math.PI * 2.0;
         double e = (R.nextDouble() - 0.5) * 1.1;
         double sp = speed * (0.8 + R.nextDouble() * 0.4);
         HuddleFxClient.Px px = spawn(at.x, at.y, at.z, Math.cos(a) * sp, e * sp * 0.6, Math.sin(a) * sp, 0.0, 330 + R.nextInt(90), rgb, 1.0);
         px.drag = 5.0;
      }

      if (big) {
         double a = R.nextDouble() * Math.PI * 2.0;
         HuddleFxClient.Px px = spawn(at.x, at.y, at.z, Math.cos(a) * speed * 1.2, 0.3, Math.sin(a) * speed * 1.2, 0.0, 420L, rgb, 2.0);
         px.drag = 4.5;
      }
   }

   private static boolean isLocalMember(Vec3 c) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || c == null) {
         return false;
      } else {
         return !CoopAnimationHandler.isInHuddleAnim(mc.player.getUUID()) ? false : mc.player.distanceToSqr(c) < 25.0;
      }
   }

   private static void tone(float pitch, float volume) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getSoundManager() != null) {
         mc.getSoundManager().play(SimpleSoundInstance.forUI((SoundEvent)SoundEvents.NOTE_BLOCK_BIT.value(), Math.max(0.5F, Math.min(2.0F, pitch)), volume));
      }
   }

   static int stageColour(int st) {
      return st >= 3 ? 16763955 : (st == 2 ? 3991210 : (st == 1 ? 3393244 : 16777215));
   }

   private static int clusterCount(int st) {
      return st >= 3 ? 7 : (st == 2 ? 5 : 3);
   }

   private static int argb(int rgb, double a) {
      a = Math.max(0.0, Math.min(1.0, Math.round(a * 4.0) / 4.0));
      return (int)(a * 255.0) << 24 | rgb;
   }

   public static void render(Vec3 cam, float yawDeg, float pitchDeg, HuddleFxClient.Sink sink) {
      long now = System.currentTimeMillis();
      double dt = lastFrame == 0L ? 0.0 : Math.min(0.1, (now - lastFrame) / 1000.0);
      lastFrame = now;
      if (!huddles.isEmpty() || !beacons.isEmpty() || !pixels.isEmpty()) {
         double yaw = Math.toRadians(yawDeg);
         double pitch = Math.toRadians(pitchDeg);
         double fx = -Math.sin(yaw) * Math.cos(pitch);
         double fy = -Math.sin(pitch);
         double fz = Math.cos(yaw) * Math.cos(pitch);
         double rx = -Math.cos(yaw);
         double ry = 0.0;
         double rz = -Math.sin(yaw);
         double ux = ry * fz - rz * fy;
         double uy = rz * fx - rx * fz;
         double uz = rx * fy - ry * fx;
         HuddleFxClient.Basis bs = new HuddleFxClient.Basis(cam, rx, ry, rz, ux, uy, uz, sink);
         Iterator<?> it = pendingBreaks.iterator();

         while (it.hasNext()) {
            long[] pb = (long[])it.next();
            if (now >= pb[0]) {
               it.remove();
               double bx = Double.longBitsToDouble(pb[1]);
               double by = Double.longBitsToDouble(pb[2]) + 1.2;
               double bz = Double.longBitsToDouble(pb[3]);

               for (int i = 0; i < 14; i++) {
                  double an = i * Math.PI * 2.0 / 14.0;
                  HuddleFxClient.Px px = spawn(bx, by, bz, Math.cos(an) * 5.5, 0.6, Math.sin(an) * 5.5, 0.0, 420L, i % 2 == 0 ? 16777215 : 16763955, 1.0);
                  px.drag = 4.0;
               }
            }
         }

         it = huddles.entrySet().iterator();

         while (it.hasNext()) {
            HuddleFxClient.Huddle h = (HuddleFxClient.Huddle)((Entry)it.next()).getValue();
            if (h.successAt >= 0L) {
               if (!drawSuccess(h, now, bs)) {
                  it.remove();
               }
            } else if (now - h.seen > 3000L) {
               it.remove();
            } else {
               drawCluster(h, now, bs);
            }
         }

         it = beacons.entrySet().iterator();

         while (it.hasNext()) {
            HuddleFxClient.Beacon b = (HuddleFxClient.Beacon)((Entry)it.next()).getValue();
            if (!drawBeacon(b, now, bs)) {
               it.remove();
            }
         }

         it = pixels.iterator();

         while (it.hasNext()) {
            HuddleFxClient.Px p = (HuddleFxClient.Px)it.next();
            long age = now - p.born;
            if (age >= p.life) {
               it.remove();
            } else {
               p.vy = p.vy - p.g * dt;
               if (p.drag > 0.0) {
                  double d = Math.exp(-p.drag * dt);
                  p.vx *= d;
                  p.vy *= d;
                  p.vz *= d;
               }

               p.x = p.x + p.vx * dt;
               p.y = p.y + p.vy * dt;
               p.z = p.z + p.vz * dt;
               if (p.g > 0.0 && p.vy < 0.0) {
                  double floor = groundNear(p.x, p.y, p.z);
                  if (p.y < floor + 0.02) {
                     p.y = floor + 0.02;
                     p.vx = p.vy = p.vz = 0.0;
                     p.g = 0.0;
                  }
               }

               double a = Math.min(1.0, (1.0 - (double)age / p.life) * 1.6);
               bs.billboard(p.x, p.y, p.z, 0.0625 * p.size, argb(p.rgb, a));
            }
         }
      }
   }

   private static double groundNear(double x, double y, double z) {
      double best = y - 100.0;

      for (HuddleFxClient.Huddle h : huddles.values()) {
         if (h.c != null && Math.abs(h.c.y - y) < 3.0 && h.c.y > best) {
            best = h.c.y;
         }
      }

      for (HuddleFxClient.Beacon b : beacons.values()) {
         if (b.p != null && Math.abs(b.p.y - y) < 3.0 && b.p.y > best) {
            best = b.p.y;
         }
      }

      return best;
   }

   private static void drawCluster(HuddleFxClient.Huddle h, long now, HuddleFxClient.Basis bs) {
      Vec3 hp = h.c.add(0.0, 1.2, 0.0);
      int st = Math.max(0, Math.min(3, h.state));
      int rgb = stageColour(st);
      double pulse = 0.65 + 0.35 * Math.sin(now / 120.0);
      bs.billboard(hp.x, hp.y, hp.z, 0.0625 * (st >= 3 ? 2.0 : 1.5), argb(rgb, pulse));
      long period = st == 0 ? 2000L : 1000L;
      long phase = (now - h.stateAt) % period;
      if (h.lastPhase >= 0L) {
         for (long beat : BEATS[st]) {
            boolean crossed = h.lastPhase <= phase ? h.lastPhase < beat && beat <= phase : h.lastPhase < beat || beat <= phase;
            if (crossed) {
               switch (st) {
                  case 0:
                     burst(hp, 2, 0.5, 16777215, false);
                     break;
                  case 1:
                     burst(hp, 3, 1.6, rgb, false);
                     break;
                  case 2:
                     burst(hp, 4, 1.9, rgb, false);
                     break;
                  default:
                     burst(hp, 4, 2.2, rgb, true);
               }
            }
         }
      }

      h.lastPhase = phase;
   }

   private static boolean drawSuccess(HuddleFxClient.Huddle h, long now, HuddleFxClient.Basis bs) {
      long a = now - h.successAt;
      Vec3 hp = h.c.add(0.0, 1.2, 0.0);
      if (a < 550L) {
         double k = 1.0 - a / 550.0;
         double t = now / 1000.0;

         for (int i = 0; i < 7; i++) {
            double an = i * Math.PI * 2.0 / 7.0 + t * 8.0;
            bs.billboard(hp.x + Math.cos(an) * 0.25 * k, hp.y, hp.z + Math.sin(an) * 0.25 * k, 0.0625, argb(16763955, 1.0));
         }

         bs.billboard(hp.x, hp.y, hp.z, 0.125, argb(16777215, 1.0));
      } else if (!h.burst) {
         h.burst = true;

         for (int i = 0; i < 12; i++) {
            double an = R.nextDouble() * Math.PI * 2.0;
            spawn(
               h.c.x + Math.cos(an) * 0.15,
               h.c.y + 0.05,
               h.c.z + Math.sin(an) * 0.15,
               Math.cos(an) * 0.8,
               2.2 + R.nextDouble() * 1.5,
               Math.sin(an) * 0.8,
               9.0,
               800L,
               R.nextBoolean() ? 8806467 : 7926015,
               1.0
            );
         }
      }

      double k = (a - 700L) / 900.0;
      if (k > 0.0 && k < 1.45) {
         double rad = 0.2 + Math.min(1.0, k) * 2.6;
         double alpha = k < 1.0 ? 1.0 - k * 0.4 : 0.6 * (1.0 - (k - 1.0) / 0.45);
         ring(bs, h.c, rad, 40, 2, alpha, 7926015, 0.0);
      }

      return a < 2200L;
   }

   private static boolean drawBeacon(HuddleFxClient.Beacon b, long now, HuddleFxClient.Basis bs) {
      long age = now - b.litAt;
      double drain = b.offAt < 0L ? 0.0 : Math.min(1.0, (now - b.offAt) / 1000.0);
      if (b.offAt >= 0L && now - b.offAt > 1700L) {
         return false;
      }

      double climb = Math.max(0.0, Math.min(1.0, (age - 550L) / 450.0));
      double top = 40.0 * climb * (1.0 - drain);

      for (double y = 0.0; y < top; y += 0.25) {
         int rgb = (int)(y * 4.0) % 2 == 0 ? 7926015 : 12122367;
         bs.column(b.p.x, b.p.y + y, b.p.z, 0.125, 0.25, argb(rgb, 0.8));
      }

      if (climb > 0.0 && drain < 1.0) {
         bs.billboard(b.p.x, b.p.y + 0.12, b.p.z, 0.1875, argb(16777215, 1.0 - drain));
      }

      if (b.offAt < 0L && climb >= 1.0 && now - lastMote > 160L) {
         lastMote = now;
         spawn(b.p.x + (R.nextDouble() - 0.5) * 0.1, b.p.y + 0.2, b.p.z + (R.nextDouble() - 0.5) * 0.1, 0.0, 3.2, 0.0, 0.0, 1600L, 16777215, 1.0);
      }

      double ringIn = Math.max(0.0, Math.min(1.0, (age - 1500L) / 400.0));
      if (ringIn > 0.0) {
         ring(bs, b.p, 2.6, 40, 4, 0.5 * ringIn * (1.0 - drain), 7926015, now / 6000.0);
      }

      if (b.offAt >= 0L && now - b.offAt >= 1000L && now - b.offAt < 1040L) {
         for (int i = 0; i < 10; i++) {
            spawn(
               b.p.x + (R.nextDouble() - 0.5) * 0.3,
               b.p.y + 0.3,
               b.p.z + (R.nextDouble() - 0.5) * 0.3,
               (R.nextDouble() - 0.5) * 0.8,
               1.0 + R.nextDouble(),
               (R.nextDouble() - 0.5) * 0.8,
               9.0,
               900L,
               9211020,
               1.0
            );
         }
      }

      return true;
   }

   private static void ring(HuddleFxClient.Basis bs, Vec3 c, double radius, int n, int every, double alpha, int rgb, double spin) {
      int i = 0;

      while (i < n) {
         double a = i * Math.PI * 2.0 / n + spin;
         bs.flat(c.x + Math.cos(a) * radius, c.y + 0.03, c.z + Math.sin(a) * radius, 0.125, argb(rgb, alpha));
         i += every;
      }
   }

   private HuddleFxClient() {
   }

   private record Basis(Vec3 cam, double rx, double ry, double rz, double ux, double uy, double uz, HuddleFxClient.Sink sink) {
      void billboard(double x, double y, double z, double size, int argb) {
         if (argb >>> 24 != 0) {
            double h = size / 2.0;
            double cx = x - this.cam.x;
            double cy = y - this.cam.y;
            double cz = z - this.cam.z;
            double ax = this.rx * h;
            double ay = this.ry * h;
            double az = this.rz * h;
            double bx = this.ux * h;
            double by = this.uy * h;
            double bz = this.uz * h;
            this.sink
               .quad(
                  cx - ax - bx,
                  cy - ay - by,
                  cz - az - bz,
                  cx + ax - bx,
                  cy + ay - by,
                  cz + az - bz,
                  cx + ax + bx,
                  cy + ay + by,
                  cz + az + bz,
                  cx - ax + bx,
                  cy - ay + by,
                  cz - az + bz,
                  argb
               );
         }
      }

      void column(double x, double y, double z, double width, double height, int argb) {
         if (argb >>> 24 != 0) {
            double h = width / 2.0;
            double cx = x - this.cam.x;
            double cy = y - this.cam.y;
            double cz = z - this.cam.z;
            double ax = this.rx * h;
            double az = this.rz * h;
            this.sink.quad(cx - ax, cy, cz - az, cx + ax, cy, cz + az, cx + ax, cy + height, cz + az, cx - ax, cy + height, cz - az, argb);
         }
      }

      void flat(double x, double y, double z, double size, int argb) {
         if (argb >>> 24 != 0) {
            double h = size / 2.0;
            double cx = x - this.cam.x;
            double cy = y - this.cam.y;
            double cz = z - this.cam.z;
            this.sink.quad(cx - h, cy, cz - h, cx + h, cy, cz - h, cx + h, cy, cz + h, cx - h, cy, cz + h, argb);
         }
      }
   }

   private static final class Beacon {
      Vec3 p;
      long litAt;
      long offAt = -1L;
   }

   private static final class Huddle {
      Vec3 c;
      int state;
      long seen;
      long successAt = -1L;
      boolean burst;
      long lastPulse;
      long stateAt;
      long lastPhase = -1L;
   }

   private static final class Px {
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      double g;
      double drag;
      long born;
      long life;
      int rgb;
      double size;
      boolean ground;
   }

   public interface Sink {
      void quad(
         double var1,
         double var3,
         double var5,
         double var7,
         double var9,
         double var11,
         double var13,
         double var15,
         double var17,
         double var19,
         double var21,
         double var23,
         int var25
      );
   }
}
