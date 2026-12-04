package com.cooptest.blackflash;

import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.WorldRenderContext;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.cooptest.client.render.WorldGeometry;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class BlackFlashRenderer {
   private static final int[] WAVE_DELAY_TICKS = new int[]{0, 4, 8, 10, 12};
   private static final int[] WAVE_BOLTS = new int[]{9, 6, 5, 5, 4};
   private static final float[] WAVE_MIN_LEN = new float[]{1.4F, 2.2F, 1.2F, 1.0F, 0.9F};
   private static final float[] WAVE_MAX_LEN = new float[]{2.6F, 3.6F, 2.4F, 2.0F, 1.6F};
   private static final float[] WAVE_LIFE_TICKS = new float[]{6.0F, 6.0F, 5.0F, 5.0F, 5.0F};
   private static final boolean[] WAVE_SCATTER = new boolean[]{false, false, true, true, true};
   private static final boolean SCATTER_ENABLED = true;
   private static final float SCATTER_FLY_SPEED = 0.18F;
   private static final double SCATTER_MIN_Y = -0.15;
   private static final float BOLT_GROW_TICKS = 1.5F;
   private static final int BOLT_SEGMENTS = 9;
   private static final float BOLT_JAG = 0.2F;
   private static final float BOLT_OFF_DISC = 0.3F;
   private static final float BOLT_START_OFFSET = 0.08F;
   private static final int BOLT_FLICKER_TICKS = 2;
   private static final float BOLT_FORK_CHANCE = 0.55F;
   private static final float BOLT_CORE_WIDTH = 0.055F;
   private static final float BOLT_TIP_WIDTH = 0.012F;
   private static final float BOLT_GLOW_WIDTH = 0.11F;
   private static final float CORE_MAX_RADIUS = 0.38F;
   private static final float CORE_GROW_TICKS = 1.5F;
   private static final float CORE_LIFE_TICKS = 6.0F;
   private static final float CORE_HALO = 0.9F;
   private static final float RING_MAX_RADIUS = 4.0F;
   private static final float RING_LIFE_TICKS = 9.0F;
   private static final float RING_BAND = 0.1F;
   private static final float RING_GLOW = 0.35F;
   private static final float RING2_DELAY_TICKS = 2.0F;
   private static final float RING2_SCALE = 0.6F;
   private static final float GROUND_RING_MAX = 5.0F;
   private static final float GROUND_RING_LIFE = 10.0F;
   private static final int MAX_BURSTS = 8;
   private static final int CORE_R = 8;
   private static final int CORE_G = 0;
   private static final int CORE_B = 4;
   private static final int GLOW_R = 255;
   private static final int GLOW_G = 18;
   private static final int GLOW_B = 32;
   private static final int CIRCLE_SEGMENTS = 32;
   private static final int[] SPARK_DELAY_TICKS = new int[]{0, 2, 4, 7, 10};
   private static final int[] SPARK_BOLTS = new int[]{4, 3, 3, 3, 2};
   private static final float SPARK_MIN_LEN = 0.3F;
   private static final float SPARK_MAX_LEN = 0.9F;
   private static final float SPARK_LIFE_TICKS = 4.0F;
   private static final int[] RING_DELAY_TICKS = new int[]{0, 3};
   private static final int[] RING_BOLTS = new int[]{8, 5};
   private static final float RING_MIN_LEN = 1.6F;
   private static final float RING_MAX_LEN = 3.0F;
   private static final float RING_BIG_RADIUS = 5.5F;
   private static final int[] PILLAR_DELAY_TICKS = new int[]{0, 2, 4};
   private static final int[] PILLAR_BOLTS = new int[]{5, 4, 3};
   private static final float PILLAR_MIN_LEN = 2.0F;
   private static final float PILLAR_MAX_LEN = 4.0F;
   private static final float PILLAR_SPREAD = 0.35F;
   private static final float FINALE_BOLTS_MULT = 1.5F;
   private static final float FINALE_LEN_MULT = 1.5F;
   private static final float FINALE_RING_MULT = 1.5F;
   private static final float CHAIN_LIFE_TICKS = 5.0F;
   public static final int VARIANT_FULL = 0;
   public static final int VARIANT_SPARKS = 1;
   public static final int VARIANT_RING = 2;
   public static final int VARIANT_PILLAR = 3;
   public static final int VARIANT_FINALE = 4;
   public static final float LIGHTNING_END_TICKS;
   private static final float TOTAL_LIFE_TICKS;
   private static final RenderType CORE_LAYER;
   private static final RenderType GLOW_LAYER;
   private static final BlackFlashRenderer.QuadSink CORE;
   private static final BlackFlashRenderer.QuadSink GLOW;
   private static boolean warnedOnce;
   private static final List<BlackFlashRenderer.Burst> BURSTS;

   private static Vec3 randomScatterDir(Random r, Vec3 fallback) {
      for (int tries = 0; tries < 8; tries++) {
         double z = r.nextDouble() * 2.0 - 1.0;
         double a = r.nextDouble() * Math.PI * 2.0;
         double rr = Math.sqrt(1.0 - z * z);
         Vec3 d = new Vec3(rr * Math.cos(a), z, rr * Math.sin(a));
         if (d.y >= -0.15) {
            return d;
         }
      }

      return fallback;
   }

   public static void add(Vec3 center, double groundY, float axisX, float axisZ, long seed, int nowTick) {
      add(center, groundY, axisX, axisZ, seed, nowTick, 0);
   }

   public static void add(Vec3 center, double groundY, float axisX, float axisZ, long seed, int nowTick, int variant) {
      Vec3 axis = safeNormalize(new Vec3(axisX, 0.0, axisZ), new Vec3(0.0, 0.0, 1.0));
      if (BURSTS.size() >= 8) {
         BURSTS.remove(0);
      }

      BURSTS.add(new BlackFlashRenderer.Burst(center, groundY, axis, seed, nowTick, variant));
   }

   public static void prune(int nowTick) {
      BURSTS.removeIf(b -> nowTick - b.startTick > TOTAL_LIFE_TICKS + 2.0F);
   }

   public static void clear() {
      BURSTS.clear();
   }

   public static void render(WorldRenderContext context) {
      if (!BURSTS.isEmpty()) {
         CORE.reset();
         GLOW.reset();

         try {
            Minecraft mc = Minecraft.getInstance();
            float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            float now = BlackFlashClient.ticks() + tickDelta;
            Vec3 camPos = BlackFlashLayers.cameraPos(context);

            for (BlackFlashRenderer.Burst b : BURSTS) {
               float age = now - b.startTick;
               if (!(age < 0.0F) && !(age > TOTAL_LIFE_TICKS)) {
                  Vec3 off = b.center.subtract(camPos);
                  Vec3 camLocal = camPos.subtract(b.center);
                  if (b.variant != 1) {
                     buildCoreFlash(b, age, camLocal, off);
                  }

                  buildBolts(b, age, camLocal, off);
                  if (b.variant != 1) {
                     buildRings(b, age, off);
                  }
               }
            }
         } catch (Throwable t) {
            if (!warnedOnce) {
               warnedOnce = true;
               System.err.println("[COOP] Black Flash render error — burst dropped instead of crashing. Please send this to the dev: " + t);
               t.printStackTrace();
            }

            BURSTS.clear();
            return;
         }

         Pose entry = BlackFlashLayers.entry(context);
         WorldGeometry buffers = BlackFlashLayers.buffers();
         if (!CORE.isEmpty()) {
            CORE.emit(buffers.getBuffer(CORE_LAYER), entry);
         }

         if (!GLOW.isEmpty()) {
            GLOW.emit(buffers.getBuffer(GLOW_LAYER), entry);
         }

         buffers.endBatch(CORE_LAYER);
         buffers.endBatch(GLOW_LAYER);
      }
   }

   private static void buildCoreFlash(BlackFlashRenderer.Burst b, float age, Vec3 camLocal, Vec3 off) {
      if (!(age > 6.0F)) {
         float radius = age < 1.5F ? 0.38F * easeOut(age / 1.5F) : 0.38F * (1.0F - (age - 1.5F) / 4.5F);
         if (!(radius <= 0.001F)) {
            Vec3 view = safeNormalize(camLocal, b.axis);
            Vec3 right = safeNormalize(view.cross(new Vec3(0.0, 1.0, 0.0)), b.discV);
            Vec3 up = right.cross(view);
            annulus(CORE, off, Vec3.ZERO, right, up, 0.0F, radius, 8, 0, 4, 240, 240);
            annulus(GLOW, off, Vec3.ZERO, right, up, radius, radius * 1.9F, 255, 18, 32, 230, 0);
         }
      }
   }

   private static void buildBolts(BlackFlashRenderer.Burst b, float age, Vec3 camLocal, Vec3 off) {
      int flickerBucket = (int)(age / 2.0F);

      for (BlackFlashRenderer.Bolt bolt : b.bolts) {
         float t = age - bolt.delay();
         if (!(t < 0.0F) && !(t > bolt.life())) {
            float grow = clamp01(t / 1.5F);
            float life = t / bolt.life();
            float fade = life < 0.5F ? 1.0F : 1.0F - (life - 0.5F) / 0.5F;
            float ws = 0.5F + 0.5F * fade;
            Random jr = new Random(bolt.jagSeed() ^ flickerBucket * -7046029254386353131L);
            Vec3 origin = bolt.dir().scale(bolt.fly() * t);
            Vec3[] pts = buildBolt(origin, bolt.dir(), bolt.length(), 0.08F, 9, bolt.jagA(), bolt.jagB(), 0.2F, jr);
            ribbon(CORE, GLOW, off, pts, grow, camLocal, 0.055F * ws, 0.012F * ws, 0.11F * ws, fade);
            if (bolt.fork() && grow > bolt.forkAt()) {
               int idx = Math.min(pts.length - 1, Math.round(bolt.forkAt() * (pts.length - 1)));
               float forkGrow = clamp01((grow - bolt.forkAt()) / (1.0F - bolt.forkAt()));
               Vec3[] fork = buildBolt(pts[idx], bolt.forkDir(), bolt.forkLen(), 0.0F, Math.max(3, 4), bolt.jagA(), bolt.jagB(), 0.2F, jr);
               ribbon(CORE, GLOW, off, fork, forkGrow, camLocal, 0.033F * ws, 0.012F * ws, 0.077F * ws, fade);
            }
         }
      }
   }

   private static void buildRings(BlackFlashRenderer.Burst b, float age, Vec3 off) {
      Vec3 groundOrigin0 = new Vec3(0.0, b.groundY + 0.04 - b.center.y, 0.0);
      if (b.variant == 2) {
         discRing(off, Vec3.ZERO, new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0), age, 9.0F, 5.5F);
      } else if (b.variant == 3) {
         discRing(off, groundOrigin0, new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0), age, 10.0F, 5.0F);
      } else if (b.variant == 4) {
         float m = 1.5F;
         discRing(off, Vec3.ZERO, b.discU, b.discV, age, 9.0F, 4.0F * m);
         discRing(off, Vec3.ZERO, b.discU, b.discV, age - 2.0F, 9.0F, 2.4F * m);
         discRing(off, groundOrigin0, new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0), age, 10.0F, 5.0F * m);
      } else {
         discRing(off, Vec3.ZERO, b.discU, b.discV, age, 9.0F, 4.0F);
         discRing(off, Vec3.ZERO, b.discU, b.discV, age - 2.0F, 9.0F, 2.4F);
         Vec3 groundOrigin = new Vec3(0.0, b.groundY + 0.04 - b.center.y, 0.0);
         discRing(off, groundOrigin, new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0), age, 10.0F, 5.0F);
      }
   }

   private static void discRing(Vec3 off, Vec3 origin, Vec3 bu, Vec3 bv, float t, float life, float maxR) {
      if (!(t < 0.0F) && !(t > life)) {
         float p = t / life;
         float r = maxR * easeOut(p);
         float fade = (1.0F - p) * (1.0F - p);
         annulus(CORE, off, origin, bu, bv, Math.max(0.0F, r - 0.1F), r, 8, 0, 4, (int)(220.0F * fade), (int)(220.0F * fade));
         annulus(GLOW, off, origin, bu, bv, r, r + 0.35F, 255, 18, 32, (int)(220.0F * fade), 0);
      }
   }

   private static Vec3[] buildBolt(Vec3 origin, Vec3 dir, float length, float startOffset, int segments, Vec3 jagA, Vec3 jagB, float jag, Random jr) {
      int segs = Math.max(1, segments);
      Vec3[] pts = new Vec3[segs + 1];

      for (int k = 0; k <= segs; k++) {
         float f = (float)k / segs;
         Vec3 p = origin.add(dir.scale(startOffset + f * (length - startOffset)));
         if (k > 0) {
            float amp = jag * (0.4F + 0.6F * f);
            p = p.add(jagA.scale((jr.nextFloat() * 2.0F - 1.0F) * amp)).add(jagB.scale((jr.nextFloat() * 2.0F - 1.0F) * amp * 0.5F));
         }

         pts[k] = p;
      }

      return pts;
   }

   private static void ribbon(
      BlackFlashRenderer.QuadSink core,
      BlackFlashRenderer.QuadSink glow,
      Vec3 off,
      Vec3[] full,
      float grow,
      Vec3 camLocal,
      float baseW,
      float tipW,
      float glowW,
      float fade
   ) {
      if (!(grow <= 0.0F) && full.length >= 2) {
         float reach = Math.min(grow, 1.0F) * (full.length - 1);
         int whole = Math.min((int)Math.floor(reach), full.length - 1);
         float frac = reach - whole;
         boolean partial = frac > 0.001F && whole + 1 < full.length;
         int n = partial ? whole + 2 : whole + 1;
         if (n >= 2) {
            Vec3[] pts = new Vec3[n];

            for (int i = 0; i <= whole; i++) {
               pts[i] = full[i];
            }

            if (partial) {
               pts[n - 1] = full[whole].add(full[whole + 1].subtract(full[whole]).scale(frac));
            }

            Vec3[] side = new Vec3[n];
            float[] w = new float[n];

            for (int i = 0; i < n; i++) {
               Vec3 tangent = pts[Math.min(i + 1, n - 1)].subtract(pts[Math.max(i - 1, 0)]);
               Vec3 toCam = camLocal.subtract(pts[i]);
               side[i] = safeNormalize(tangent.cross(toCam), new Vec3(0.0, 1.0, 0.0));
               float f = (float)i / (full.length - 1);
               w[i] = baseW + (tipW - baseW) * f;
            }

            int coreA = (int)(235.0F * fade);
            int glowA = (int)(210.0F * fade);

            for (int i = 0; i < n - 1; i++) {
               Vec3 a = pts[i].add(off);
               Vec3 c = pts[i + 1].add(off);
               Vec3 sa = side[i];
               Vec3 sc = side[i + 1];
               float wa = w[i];
               float wc = w[i + 1];
               core.quad(a.subtract(sa.scale(wa)), a.add(sa.scale(wa)), c.add(sc.scale(wc)), c.subtract(sc.scale(wc)), 8, 0, 4, coreA, coreA, coreA, coreA);
               glow.quad(a.add(sa.scale(wa)), a.add(sa.scale(wa + glowW)), c.add(sc.scale(wc + glowW)), c.add(sc.scale(wc)), 255, 18, 32, glowA, 0, 0, glowA);
               glow.quad(
                  a.subtract(sa.scale(wa)),
                  a.subtract(sa.scale(wa + glowW)),
                  c.subtract(sc.scale(wc + glowW)),
                  c.subtract(sc.scale(wc)),
                  255,
                  18,
                  32,
                  glowA,
                  0,
                  0,
                  glowA
               );
            }
         }
      }
   }

   private static void annulus(
      BlackFlashRenderer.QuadSink sink, Vec3 off, Vec3 o, Vec3 bu, Vec3 bv, float rIn, float rOut, int r, int g, int b, int aIn, int aOut
   ) {
      Vec3 base = o.add(off);

      for (int i = 0; i < 32; i++) {
         double t0 = (Math.PI * 2) * i / 32.0;
         double t1 = (Math.PI * 2) * (i + 1) / 32.0;
         Vec3 d0 = bu.scale(Math.cos(t0)).add(bv.scale(Math.sin(t0)));
         Vec3 d1 = bu.scale(Math.cos(t1)).add(bv.scale(Math.sin(t1)));
         sink.quad(base.add(d0.scale(rIn)), base.add(d0.scale(rOut)), base.add(d1.scale(rOut)), base.add(d1.scale(rIn)), r, g, b, aIn, aOut, aOut, aIn);
      }
   }

   private static Vec3 safeNormalize(Vec3 v, Vec3 fallback) {
      double len = v.length();
      return !(len < 1.0E-6) && Double.isFinite(len) ? v.scale(1.0 / len) : fallback;
   }

   private static float easeOut(float x) {
      float c = clamp01(x);
      return 1.0F - (1.0F - c) * (1.0F - c) * (1.0F - c);
   }

   private static float clamp01(float x) {
      return x < 0.0F ? 0.0F : (x > 1.0F ? 1.0F : x);
   }

   private BlackFlashRenderer() {
   }

   static {
      float end = 0.0F;

      for (int w = 0; w < WAVE_DELAY_TICKS.length; w++) {
         end = Math.max(end, WAVE_DELAY_TICKS[w] + WAVE_LIFE_TICKS[w]);
      }

      LIGHTNING_END_TICKS = end;
      TOTAL_LIFE_TICKS = Math.max(Math.max(LIGHTNING_END_TICKS, 11.0F), Math.max(10.0F, 6.0F)) + 1.0F;
      CORE_LAYER = BlackFlashLayers.CORE;
      GLOW_LAYER = BlackFlashLayers.GLOW;
      CORE = new BlackFlashRenderer.QuadSink();
      GLOW = new BlackFlashRenderer.QuadSink();
      warnedOnce = false;
      BURSTS = new ArrayList<>();
   }

   private record Bolt(
      float delay, float life, float fly, Vec3 dir, float length, Vec3 jagA, Vec3 jagB, long jagSeed, boolean fork, float forkAt, Vec3 forkDir, float forkLen
   ) {
   }

   private static final class Burst {
      final Vec3 center;
      final double groundY;
      final Vec3 axis;
      final Vec3 discU;
      final Vec3 discV;
      final long seed;
      final int startTick;
      final List<BlackFlashRenderer.Bolt> bolts = new ArrayList<>();
      final int variant;

      Burst(Vec3 center, double groundY, Vec3 axis, long seed, int startTick, int variant) {
         this.variant = variant;
         boolean sparks = variant == 1;
         this.center = center;
         this.groundY = groundY;
         this.axis = axis;
         this.discU = new Vec3(0.0, 1.0, 0.0);
         this.discV = new Vec3(-axis.z, 0.0, axis.x);
         this.seed = seed;
         this.startTick = startTick;

         int[] delays = switch (variant) {
            case 1 -> BlackFlashRenderer.SPARK_DELAY_TICKS;
            case 2 -> BlackFlashRenderer.RING_DELAY_TICKS;
            case 3 -> BlackFlashRenderer.PILLAR_DELAY_TICKS;
            default -> BlackFlashRenderer.WAVE_DELAY_TICKS;
         };

         for (int w = 0; w < delays.length; w++) {
            Random r = new Random(seed * 31L + w * 7919L);

            int count = switch (variant) {
               case 1 -> BlackFlashRenderer.SPARK_BOLTS[w];
               case 2 -> BlackFlashRenderer.RING_BOLTS[w];
               case 3 -> BlackFlashRenderer.PILLAR_BOLTS[w];
               case 4 -> Math.round(BlackFlashRenderer.WAVE_BOLTS[w] * 1.5F);
               default -> BlackFlashRenderer.WAVE_BOLTS[w];
            };
            float spin = r.nextFloat() * (float) (Math.PI * 2);

            for (int i = 0; i < count; i++) {
               double theta = spin + (Math.PI * 2) * i / count + (r.nextFloat() - 0.5) * ((Math.PI * 2) / count) * 0.7;
               Vec3 inDisc = this.discU.scale(Math.cos(theta)).add(this.discV.scale(Math.sin(theta)));
               float tilt = (r.nextFloat() * 2.0F - 1.0F) * 0.3F;
               Vec3 dir = BlackFlashRenderer.safeNormalize(inDisc.add(axis.scale(tilt)), this.discU);
               boolean fullWaves = variant == 0 || variant == 4;
               boolean scatter = fullWaves && BlackFlashRenderer.WAVE_SCATTER[w];
               if (scatter) {
                  dir = BlackFlashRenderer.randomScatterDir(r, this.discU);
               }

               if (sparks) {
                  dir = BlackFlashRenderer.randomScatterDir(r, this.discU);
               }

               if (variant == 3) {
                  Vec3 vert = new Vec3(0.0, r.nextBoolean() ? 1.0 : -0.6, 0.0);
                  dir = BlackFlashRenderer.safeNormalize(
                     vert.add(this.discV.scale((r.nextFloat() * 2.0F - 1.0F) * 0.35F)).add(axis.scale((r.nextFloat() * 2.0F - 1.0F) * 0.35F)), this.discU
                  );
               }
               float len = switch (variant) {
                  case 1 -> 0.3F + r.nextFloat() * 0.59999996F;
                  case 2 -> 1.6F + r.nextFloat() * 1.4F;
                  case 3 -> 2.0F + r.nextFloat() * 2.0F;
                  case 4 -> (BlackFlashRenderer.WAVE_MIN_LEN[w] + r.nextFloat() * (BlackFlashRenderer.WAVE_MAX_LEN[w] - BlackFlashRenderer.WAVE_MIN_LEN[w]))
                     * 1.5F;
                  default -> BlackFlashRenderer.WAVE_MIN_LEN[w] + r.nextFloat() * (BlackFlashRenderer.WAVE_MAX_LEN[w] - BlackFlashRenderer.WAVE_MIN_LEN[w]);
               };
               Vec3 jagA = BlackFlashRenderer.safeNormalize(dir.cross(axis), this.discV);
               Vec3 jagB = BlackFlashRenderer.safeNormalize(dir.cross(jagA), axis);
               boolean fork = r.nextFloat() < 0.55F;
               float forkAt = 0.35F + r.nextFloat() * 0.3F;
               double fa = Math.toRadians(25.0F + r.nextFloat() * 20.0F) * (r.nextBoolean() ? 1 : -1);
               Vec3 forkDir = BlackFlashRenderer.safeNormalize(dir.scale(Math.cos(fa)).add(jagA.scale(Math.sin(fa))), dir);
               float forkLen = len * (0.3F + r.nextFloat() * 0.25F);

               float life = switch (variant) {
                  case 1 -> 4.0F;
                  case 2, 3 -> 5.0F;
                  default -> BlackFlashRenderer.WAVE_LIFE_TICKS[w];
               };
               this.bolts
                  .add(new BlackFlashRenderer.Bolt(delays[w], life, scatter ? 0.18F : 0.0F, dir, len, jagA, jagB, r.nextLong(), fork, forkAt, forkDir, forkLen));
            }
         }
      }
   }

   private static final class QuadSink {
      private float[] xyz = new float[12288];
      private int[] rgba = new int[4096];
      private int n;

      void reset() {
         this.n = 0;
      }

      boolean isEmpty() {
         return this.n == 0;
      }

      void quad(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int r, int g, int b, int a0, int a1, int a2, int a3) {
         if (finite(p0) && finite(p1) && finite(p2) && finite(p3)) {
            this.ensure(this.n + 4);
            this.put(p0, r, g, b, a0);
            this.put(p1, r, g, b, a1);
            this.put(p2, r, g, b, a2);
            this.put(p3, r, g, b, a3);
         }
      }

      private void put(Vec3 p, int r, int g, int b, int a) {
         int i = this.n * 3;
         this.xyz[i] = (float)p.x;
         this.xyz[i + 1] = (float)p.y;
         this.xyz[i + 2] = (float)p.z;
         int ca = Math.max(0, Math.min(255, a));
         this.rgba[this.n] = ca << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
         this.n++;
      }

      private void ensure(int verts) {
         if (verts > this.rgba.length) {
            int cap = Math.max(verts, this.rgba.length * 2);
            this.xyz = Arrays.copyOf(this.xyz, cap * 3);
            this.rgba = Arrays.copyOf(this.rgba, cap);
         }
      }

      void emit(VertexConsumer buf, Pose e) {
         int count = this.n - this.n % 4;

         for (int v = 0; v < count; v++) {
            int c = this.rgba[v];
            buf.addVertex(e, this.xyz[v * 3], this.xyz[v * 3 + 1], this.xyz[v * 3 + 2]).setColor(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, c >>> 24 & 0xFF);
         }
      }

      private static boolean finite(Vec3 p) {
         return Double.isFinite(p.x) && Double.isFinite(p.y) && Double.isFinite(p.z);
      }
   }
}
