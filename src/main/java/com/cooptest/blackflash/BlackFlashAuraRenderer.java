package com.cooptest.blackflash;

import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.WorldRenderContext;
import com.cooptest.platform.WorldRenderEvents;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.cooptest.client.render.WorldGeometry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class BlackFlashAuraRenderer {
   private static final int STREAKS = 18;
   private static final float STREAK_START_R = 0.3F;
   private static final float STREAK_MIN_LEN = 1.4F;
   private static final float STREAK_MAX_LEN = 3.4F;
   private static final float STREAK_BASE_W = 0.015F;
   private static final float STREAK_TIP_W = 0.11F;
   private static final float FAN_LEFT_MIN = 105.0F;
   private static final float FAN_LEFT_MAX = 165.0F;
   private static final float FAN_RIGHT_MIN = 15.0F;
   private static final float FAN_RIGHT_MAX = 75.0F;
   private static final int FLICKER_TICKS = 2;
   private static final int STARS = 24;
   private static final float STAR_MIN_R = 0.35F;
   private static final float STAR_MAX_R = 2.3F;
   private static final float STAR_DRIFT = 0.05F;
   private static final float STAR_MIN_SIZE = 0.035F;
   private static final float STAR_MAX_SIZE = 0.11F;
   private static final int TRAIL_POINTS = 14;
   private static final float TRAIL_WIDTH = 0.55F;
   private static final float TRAIL_HEIGHT = 0.95F;
   private static final int TRAIL_ALPHA = 150;
   private static final int TRAIL_SPARKLES = 2;
   private static final int FP_STREAKS = 22;
   private static final float FP_MIN_RADIUS = 1.1F;
   private static final float FP_MAX_RADIUS = 2.4F;
   private static final float FP_NEAR = 0.6F;
   private static final float FP_FAR = 9.0F;
   private static final float FP_SPEED = 0.9F;
   private static final float FP_WIDTH = 0.025F;
   private static final float SHED_STARS_PER_TICK = 3.0F;
   private static final int SHED_STAR_LIFE_MIN = 14;
   private static final int SHED_STAR_LIFE_MAX = 26;
   private static final int SHED_STREAK_EVERY = 2;
   private static final int SHED_STREAK_LIFE = 8;
   private static final int MAX_SHED = 500;
   private static final int AFTER_EVERY = 3;
   private static final double AFTER_BEHIND = 1.1;
   private static final double AFTER_MIN_GAP = 0.9;
   private static final float AFTER_MIN_SPEED = 0.45F;
   private static final int AFTER_LIFE = 9;
   private static final int AFTER_ALPHA = 130;
   private static final int[] AFTER_COLOR = new int[]{18, 6, 28};
   private static final int[] AFTER_RIM = new int[]{255, 40, 70};
   private static final int AFTER_RIM_ALPHA = 55;
   private static final float AFTER_LEAN_DEG = 10.0F;
   private static final float ARM_OUT_DEG = 40.0F;
   private static final float ARM_BACK = 0.45F;
   private static final double ANCHOR_UP = 1.15;
   private static final double ANCHOR_BACK = 0.35;
   private static final double PLANE_PUSH_BACK = 0.3;
   private static final int[][] WARM = new int[][]{{255, 70, 25}, {255, 135, 35}, {255, 200, 80}, {255, 40, 60}};
   private static final int[][] COOL = new int[][]{{90, 225, 255}, {150, 200, 255}, {120, 255, 235}};
   private static final int[][] STAR_COLORS = new int[][]{{255, 255, 255}, {120, 230, 255}, {255, 120, 210}, {255, 210, 90}, {190, 130, 255}, {130, 255, 170}};
   private static final RenderType GLOW_LAYER = BlackFlashLayers.GLOW;
   private static final RenderType DARK_LAYER = BlackFlashLayers.DARK;
   private static final BlackFlashAuraRenderer.Sink GLOW = new BlackFlashAuraRenderer.Sink();
   private static final BlackFlashAuraRenderer.Sink DARK = new BlackFlashAuraRenderer.Sink();
   private static boolean warnedOnce = false;
   private static final Map<UUID, BlackFlashAuraRenderer.Aura> AURAS = new HashMap<>();
   private static int clientTicks = 0;
   private static final List<BlackFlashAuraRenderer.Shed> SHED = new ArrayList<>();
   private static final Random SHED_RNG = new Random();
   private static final List<BlackFlashAuraRenderer.Ghost> GHOSTS = new ArrayList<>();

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(
         BlackFlashTodo.SlideAuraPayload.ID,
         (payload, context) -> context.client()
            .execute(
               () -> {
                  if (payload.active()) {
                     AURAS.put(
                        payload.player(),
                        new BlackFlashAuraRenderer.Aura(
                           System.currentTimeMillis(),
                           payload.durationMs(),
                           payload.fadePower(),
                           payload.player().getLeastSignificantBits() ^ System.nanoTime(),
                           payload.aura(),
                           payload.firstPerson(),
                           payload.afterimages()
                        )
                     );
                  } else {
                     AURAS.remove(payload.player());
                  }
               }
            )
      );
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         clientTicks++;
         if (!AURAS.isEmpty() && client.level != null) {
            long now = System.currentTimeMillis();
            Iterator<Entry<UUID, BlackFlashAuraRenderer.Aura>> it = AURAS.entrySet().iterator();

            while (it.hasNext()) {
               Entry<UUID, BlackFlashAuraRenderer.Aura> e = it.next();
               BlackFlashAuraRenderer.Aura a = e.getValue();
               Player p = client.level.getPlayerByUUID(e.getKey());
               if (p != null && !(a.strength(now) <= 0.0F)) {
                  a.trail.addFirst(p.position().add(0.0, 0.95F, 0.0));

                  while (a.trail.size() > 14) {
                     a.trail.removeLast();
                  }

                  if (a.aura) {
                     shed(a, p, a.strength(now));
                  }

                  float sNow = a.strength(now);
                  if (a.afterimages && sNow >= 0.45F && clientTicks % 3 == 0 && GHOSTS.size() < 64) {
                     Vec3 fwd = travelDir(a, p);
                     Vec3 spot = p.position().subtract(fwd.scale(1.1));
                     if (a.lastGhost == null || spot.distanceTo(a.lastGhost) >= 0.9) {
                        float vis = (sNow - 0.45F) / 0.55F;
                        GHOSTS.add(new BlackFlashAuraRenderer.Ghost(spot, fwd, clientTicks, Math.max(0.15F, Math.min(1.0F, vis))));
                        a.lastGhost = spot;
                     }
                  }
               } else {
                  it.remove();
               }
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         SHED.removeIf(sh -> clientTicks - sh.born() > sh.life());
         GHOSTS.removeIf(g -> clientTicks - g.born() > 9);
      });
      WorldRenderEvents.LAST.register(BlackFlashAuraRenderer::render);
      ClientPlayConnectionEvents.DISCONNECT.register((h, client) -> client.execute(() -> {
         AURAS.clear();
         SHED.clear();
         GHOSTS.clear();
      }));
   }

   private static void render(WorldRenderContext context) {
      if (!AURAS.isEmpty() || !SHED.isEmpty() || !GHOSTS.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            GLOW.reset();
            DARK.reset();

            try {
               float td = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
               long now = System.currentTimeMillis();
               float age = clientTicks + td;
               Vec3 cam = BlackFlashLayers.cameraPos(context);

               for (Entry<UUID, BlackFlashAuraRenderer.Aura> e : AURAS.entrySet()) {
                  BlackFlashAuraRenderer.Aura a = e.getValue();
                  Player p = mc.level.getPlayerByUUID(e.getKey());
                  if (p != null) {
                     float s = a.strength(now);
                     if (!(s <= 0.0F)) {
                        boolean me = mc.player != null && p == mc.player;
                        boolean firstPersonView = me && mc.options.getCameraType().isFirstPerson();
                        Vec3 pos = p.getPosition(td);
                        Vec3 fwd = travelDir(a, p);
                        if (a.aura) {
                           if (firstPersonView) {
                              if (a.firstPerson) {
                                 buildTunnel(a, mc.player.getViewVector(td), cam, age, s);
                              }
                           } else {
                              Vec3 anchor = pos.add(0.0, 1.15, 0.0).subtract(fwd.scale(0.35));
                              Vec3 toCam = safeNorm(cam.subtract(anchor), fwd);
                              Vec3 center = anchor.subtract(toCam.scale(0.3));
                              Vec3 right = safeNorm(new Vec3(0.0, 1.0, 0.0).cross(toCam), new Vec3(1.0, 0.0, 0.0));
                              Vec3 up = toCam.cross(right);
                              buildStreaks(a, center, right, up, toCam, cam, age, s);
                              buildStars(a, center, right, up, cam, age, s);
                              buildTrail(a, pos, cam, age, s);
                           }
                        }
                     }
                  }
               }

               buildShed(cam, age);
               buildGhosts(cam, age);
            } catch (Throwable t) {
               if (!warnedOnce) {
                  warnedOnce = true;
                  System.err.println("[COOP] Todo aura render error — aura dropped instead of crashing: " + t);
                  t.printStackTrace();
               }

               AURAS.clear();
               SHED.clear();
               GHOSTS.clear();
               return;
            }

            Pose entry = BlackFlashLayers.entry(context);
            WorldGeometry buffers = BlackFlashLayers.buffers();
            if (!DARK.isEmpty()) {
               DARK.emit(buffers.getBuffer(DARK_LAYER), entry);
            }

            if (!GLOW.isEmpty()) {
               GLOW.emit(buffers.getBuffer(GLOW_LAYER), entry);
            }

            buffers.endBatch(DARK_LAYER);
            buffers.endBatch(GLOW_LAYER);
         }
      }
   }

   private static Vec3 travelDir(BlackFlashAuraRenderer.Aura a, Player p) {
      if (a.trail.size() >= 3) {
         Iterator<Vec3> it = a.trail.iterator();
         Vec3 newest = it.next();
         it.next();
         Vec3 older = it.next();
         Vec3 d = new Vec3(newest.x - older.x, 0.0, newest.z - older.z);
         if (d.lengthSqr() > 1.0E-4) {
            return d.normalize();
         }
      }

      double yaw = Math.toRadians(p.getYRot());
      return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
   }

   private static void buildStreaks(BlackFlashAuraRenderer.Aura a, Vec3 c, Vec3 right, Vec3 up, Vec3 toCam, Vec3 cam, float age, float s) {
      int bucket = (int)(age / 2.0F);

      for (int i = 0; i < 18; i++) {
         Random r = new Random(a.seed * 31L + i * 977L);
         boolean left = i % 2 == 0;
         float deg = left ? lerp(105.0F, 165.0F, r.nextFloat()) : lerp(15.0F, 75.0F, r.nextFloat());
         float baseLen = lerp(1.4F, 3.4F, r.nextFloat());
         float vertical = 1.0F - Math.abs(90.0F - deg) / 75.0F;
         int[] col = vertical > 0.55F ? COOL[r.nextInt(COOL.length)] : WARM[r.nextInt(WARM.length)];
         Random f = new Random(a.seed ^ i * 7919L ^ bucket * -7046029254386353131L);
         float len = baseLen * lerp(0.55F, 1.15F, f.nextFloat()) * (0.4F + 0.6F * s);
         int alpha = (int)(255.0F * s * lerp(0.45F, 1.0F, f.nextFloat()));
         double rad = Math.toRadians(deg);
         Vec3 dir = right.scale(Math.cos(rad)).add(up.scale(Math.sin(rad)));
         Vec3 side = safeNorm(dir.cross(toCam), up);
         Vec3 p0 = c.add(dir.scale(0.3F));
         Vec3 p1 = c.add(dir.scale(0.3F + len));
         Vec3 q0 = p0.subtract(cam);
         Vec3 q1 = p1.subtract(cam);
         float w0 = 0.015F;
         float w1 = 0.11F * (0.5F + 0.5F * s);
         GLOW.quad(
            q0.subtract(side.scale(w0)),
            q0.add(side.scale(w0)),
            q1.add(side.scale(w1)),
            q1.subtract(side.scale(w1)),
            col[0],
            col[1],
            col[2],
            alpha,
            alpha,
            0,
            0
         );
         GLOW.quad(
            q0.subtract(side.scale(w0 * 3.0F)),
            q0.add(side.scale(w0 * 3.0F)),
            q1.add(side.scale(w1 * 2.2)),
            q1.subtract(side.scale(w1 * 2.2)),
            col[0],
            col[1],
            col[2],
            alpha / 3,
            alpha / 3,
            0,
            0
         );
      }
   }

   private static void buildStars(BlackFlashAuraRenderer.Aura a, Vec3 c, Vec3 right, Vec3 up, Vec3 cam, float age, float s) {
      float span = 1.9499999F;

      for (int i = 0; i < 24; i++) {
         Random r = new Random(a.seed * 131L + i * 7741L);
         double ang = r.nextDouble() * Math.PI * 2.0;
         float rad = 0.35F + (r.nextFloat() * span + age * 0.05F * lerp(0.6F, 1.4F, r.nextFloat())) % span;
         float size = lerp(0.035F, 0.11F, r.nextFloat());
         float tw = 0.5F + 0.5F * (float)Math.sin(age * lerp(0.4F, 1.1F, r.nextFloat()) + r.nextFloat() * 6.28F);
         int[] col = STAR_COLORS[r.nextInt(STAR_COLORS.length)];
         int alpha = (int)(255.0F * s * tw);
         Vec3 p = c.add(right.scale(Math.cos(ang) * rad)).add(up.scale(Math.sin(ang) * rad)).subtract(cam);
         star(p, right, up, size, col, alpha);
      }
   }

   private static void star(Vec3 p, Vec3 right, Vec3 up, float size, int[] col, int alpha) {
      double thin = size * 0.18;
      GLOW.quad(
         p.subtract(right.scale(size)).subtract(up.scale(thin)),
         p.add(right.scale(size)).subtract(up.scale(thin)),
         p.add(right.scale(size)).add(up.scale(thin)),
         p.subtract(right.scale(size)).add(up.scale(thin)),
         col[0],
         col[1],
         col[2],
         alpha,
         alpha,
         alpha,
         alpha
      );
      GLOW.quad(
         p.subtract(up.scale(size)).subtract(right.scale(thin)),
         p.add(up.scale(size)).subtract(right.scale(thin)),
         p.add(up.scale(size)).add(right.scale(thin)),
         p.subtract(up.scale(size)).add(right.scale(thin)),
         col[0],
         col[1],
         col[2],
         alpha,
         alpha,
         alpha,
         alpha
      );
      double core = size * 0.35;
      GLOW.quad(
         p.subtract(right.scale(core)), p.add(up.scale(core)), p.add(right.scale(core)), p.subtract(up.scale(core)), 255, 255, 255, alpha, alpha, alpha, alpha
      );
   }

   private static void buildTrail(BlackFlashAuraRenderer.Aura a, Vec3 pos, Vec3 cam, float age, float s) {
      if (a.trail.size() >= 2) {
         List<Vec3> pts = new ArrayList<>(a.trail.size() + 1);
         pts.add(pos.add(0.0, 0.95F, 0.0));
         Iterator<Vec3> it = a.trail.iterator();
         it.next();

         while (it.hasNext()) {
            pts.add(it.next());
         }

         int n = pts.size();
         if (n >= 2) {
            Vec3[] side = new Vec3[n];

            for (int i = 0; i < n; i++) {
               Vec3 tan = pts.get(Math.min(i + 1, n - 1)).subtract(pts.get(Math.max(i - 1, 0)));
               side[i] = safeNorm(tan.cross(cam.subtract(pts.get(i))), new Vec3(0.0, 1.0, 0.0));
            }

            for (int i = 0; i < n - 1; i++) {
               float f0 = (float)i / (n - 1);
               float f1 = (float)(i + 1) / (n - 1);
               double w0 = 0.55F * (1.0F - f0) * 0.5;
               double w1 = 0.55F * (1.0F - f1) * 0.5;
               int a0 = (int)(150.0F * s * (1.0F - f0));
               int a1 = (int)(150.0F * s * (1.0F - f1));
               Vec3 q0 = pts.get(i).subtract(cam);
               Vec3 q1 = pts.get(i + 1).subtract(cam);
               DARK.quad(
                  q0.subtract(side[i].scale(w0)),
                  q0.add(side[i].scale(w0)),
                  q1.add(side[i + 1].scale(w1)),
                  q1.subtract(side[i + 1].scale(w1)),
                  10,
                  4,
                  18,
                  a0,
                  a0,
                  a1,
                  a1
               );

               for (int k = 0; k < 2; k++) {
                  Random r = new Random(a.seed ^ (clientTicks - i) * 25214903917L ^ k * 131L);
                  Vec3 sp = q0.add(side[i].scale((r.nextDouble() * 2.0 - 1.0) * w0)).add(0.0, (r.nextDouble() * 2.0 - 1.0) * 0.25, 0.0);
                  int[] col = STAR_COLORS[r.nextInt(STAR_COLORS.length)];
                  Vec3 view = safeNorm(sp.scale(-1.0), new Vec3(0.0, 0.0, 1.0));
                  Vec3 rr = safeNorm(new Vec3(0.0, 1.0, 0.0).cross(view), new Vec3(1.0, 0.0, 0.0));
                  star(sp, rr, view.cross(rr), 0.05F, col, (int)(230.0F * s * (1.0F - f0)));
               }
            }
         }
      }
   }

   private static void buildTunnel(BlackFlashAuraRenderer.Aura a, Vec3 look, Vec3 cam, float age, float s) {
      Vec3 fwd = safeNorm(look, new Vec3(0.0, 0.0, 1.0));
      Vec3 right = safeNorm(fwd.cross(new Vec3(0.0, 1.0, 0.0)), new Vec3(1.0, 0.0, 0.0));
      Vec3 up = right.cross(fwd);
      float span = 8.4F;

      for (int i = 0; i < 22; i++) {
         Random r = new Random(a.seed * 17L + i * 6151L);
         double ang = r.nextDouble() * Math.PI * 2.0;
         float rad = lerp(1.1F, 2.4F, r.nextFloat());
         float len = lerp(1.2F, 3.0F, r.nextFloat()) * (0.5F + 0.5F * s);
         float z = 9.0F - (r.nextFloat() * span + age * 0.9F * lerp(0.7F, 1.3F, r.nextFloat())) % span;
         float vertical = (float)Math.abs(Math.sin(ang));
         int[] col = vertical > 0.6F ? COOL[r.nextInt(COOL.length)] : WARM[r.nextInt(WARM.length)];
         int alpha = (int)(200.0F * s);
         Vec3 off = right.scale(Math.cos(ang) * rad).add(up.scale(Math.sin(ang) * rad));
         Vec3 p0 = off.add(fwd.scale(z));
         Vec3 p1 = off.add(fwd.scale(z + len));
         Vec3 side = safeNorm(fwd.cross(p0.scale(-1.0)), up);
         GLOW.quad(
            p0.subtract(side.scale(0.025F)),
            p0.add(side.scale(0.025F)),
            p1.add(side.scale(0.007500000111758709)),
            p1.subtract(side.scale(0.007500000111758709)),
            col[0],
            col[1],
            col[2],
            alpha,
            alpha,
            0,
            0
         );
      }
   }

   private static void shed(BlackFlashAuraRenderer.Aura a, Player p, float s) {
      if (!(s <= 0.0F) && SHED.size() < 500) {
         Vec3 fwd = travelDir(a, p);
         Vec3 right = safeNorm(fwd.cross(new Vec3(0.0, 1.0, 0.0)), new Vec3(1.0, 0.0, 0.0));
         Vec3 up = new Vec3(0.0, 1.0, 0.0);
         Vec3 anchor = p.position().add(0.0, 1.15, 0.0).subtract(fwd.scale(0.55));
         float want = 3.0F * s;
         int count = (int)want + (SHED_RNG.nextFloat() < want - (int)want ? 1 : 0);

         for (int i = 0; i < count; i++) {
            Vec3 pos = anchor.add(right.scale((SHED_RNG.nextDouble() * 2.0 - 1.0) * 1.3))
               .add(up.scale((SHED_RNG.nextDouble() * 2.0 - 1.0) * 1.0))
               .subtract(fwd.scale(SHED_RNG.nextDouble() * 0.5));
            Vec3 drift = new Vec3((SHED_RNG.nextDouble() - 0.5) * 0.02, SHED_RNG.nextDouble() * 0.015, (SHED_RNG.nextDouble() - 0.5) * 0.02);
            int life = 14 + SHED_RNG.nextInt(13);
            SHED.add(
               new BlackFlashAuraRenderer.Shed(
                  pos, null, drift, STAR_COLORS[SHED_RNG.nextInt(STAR_COLORS.length)], lerp(0.035F, 0.11F, SHED_RNG.nextFloat()), clientTicks, life
               )
            );
         }

         if (clientTicks % 2 == 0) {
            boolean left = SHED_RNG.nextBoolean();
            double deg = left ? lerp(105.0F, 165.0F, SHED_RNG.nextFloat()) : lerp(15.0F, 75.0F, SHED_RNG.nextFloat());
            double rad = Math.toRadians(deg);
            Vec3 dir = right.scale(Math.cos(rad)).add(up.scale(Math.sin(rad)));
            float len = lerp(1.4F, 3.4F, SHED_RNG.nextFloat()) * s;
            Vec3 a0 = anchor.add(dir.scale(0.3F));
            float vertical = 1.0F - (float)Math.abs(90.0 - deg) / 75.0F;
            int[] col = vertical > 0.55F ? COOL[SHED_RNG.nextInt(COOL.length)] : WARM[SHED_RNG.nextInt(WARM.length)];
            SHED.add(new BlackFlashAuraRenderer.Shed(a0, a0.add(dir.scale(len)), Vec3.ZERO, col, 0.11F, clientTicks, 8));
         }
      }
   }

   private static void buildShed(Vec3 cam, float age) {
      for (BlackFlashAuraRenderer.Shed sh : SHED) {
         float t = (age - sh.born()) / sh.life();
         if (!(t < 0.0F) && !(t >= 1.0F)) {
            float fade = (1.0F - t) * (1.0F - t);
            Vec3 drift = sh.drift().scale(age - sh.born());
            if (sh.b() == null) {
               Vec3 p = sh.a().add(drift).subtract(cam);
               Vec3 view = safeNorm(p.scale(-1.0), new Vec3(0.0, 0.0, 1.0));
               Vec3 rr = safeNorm(new Vec3(0.0, 1.0, 0.0).cross(view), new Vec3(1.0, 0.0, 0.0));
               float tw = 0.6F + 0.4F * (float)Math.sin(age * 0.9F + sh.born());
               star(p, rr, view.cross(rr), sh.size() * (0.6F + 0.4F * (1.0F - t)), sh.col(), (int)(255.0F * fade * tw));
            } else {
               Vec3 q0 = sh.a().subtract(cam);
               Vec3 q1 = sh.b().subtract(cam);
               Vec3 side = safeNorm(q1.subtract(q0).cross(q0.scale(-1.0)), new Vec3(0.0, 1.0, 0.0));
               double w0 = 0.015F;
               double w1 = sh.size() * (1.0F - t);
               int al = (int)(200.0F * fade);
               GLOW.quad(
                  q0.subtract(side.scale(w0)),
                  q0.add(side.scale(w0)),
                  q1.add(side.scale(w1)),
                  q1.subtract(side.scale(w1)),
                  sh.col()[0],
                  sh.col()[1],
                  sh.col()[2],
                  al,
                  al,
                  0,
                  0
               );
            }
         }
      }
   }

   private static void buildGhosts(Vec3 cam, float age) {
      for (BlackFlashAuraRenderer.Ghost g : GHOSTS) {
         float t = (age - g.born()) / 9.0F;
         if (!(t < 0.0F) && !(t >= 1.0F)) {
            float fade = (1.0F - t) * g.strength();
            int body = (int)(130.0F * fade);
            int rim = (int)(55.0F * fade);
            Vec3 f = g.fwd();
            Vec3 u = new Vec3(0.0, 1.0, 0.0);
            Vec3 r = safeNorm(f.cross(u), new Vec3(1.0, 0.0, 0.0));
            double lean = Math.toRadians(10.0);
            Vec3 up2 = u.scale(Math.cos(lean)).add(f.scale(Math.sin(lean)));
            Vec3 fw2 = f.scale(Math.cos(lean)).subtract(u.scale(Math.sin(lean)));
            Vec3 feet = g.feet().subtract(cam);
            if (!(feet.add(0.0, 1.0, 0.0).length() < 1.3)) {
               double PX = 0.0625;

               for (int side = -1; side <= 1; side += 2) {
                  Vec3 c = feet.add(r.scale(side * 2 * 0.0625)).add(up2.scale(0.375));
                  ghostBox(c, r, up2, fw2, 0.125, 0.375, 0.125, body, rim);
               }

               ghostBox(feet.add(up2.scale(1.125)), r, up2, fw2, 0.25, 0.375, 0.125, body, rim);
               ghostBox(feet.add(up2.scale(1.75)), r, up2, fw2, 0.25, 0.25, 0.25, body, rim);
               double out = Math.toRadians(40.0);

               for (int side = -1; side <= 1; side += 2) {
                  Vec3 shoulder = feet.add(up2.scale(1.375)).add(r.scale(side * 5 * 0.0625));
                  Vec3 down = r.scale(side * Math.sin(out)).subtract(up2.scale(Math.cos(out))).subtract(fw2.scale(0.45F));
                  Vec3 along = safeNorm(down, up2.scale(-1.0));
                  Vec3 across = safeNorm(along.cross(fw2), r);
                  Vec3 depth = across.cross(along);
                  Vec3 c = shoulder.add(along.scale(0.375));
                  ghostBox(c, across, along, depth, 0.125, 0.375, 0.125, body, rim);
               }
            }
         }
      }
   }

   private static void ghostBox(Vec3 c, Vec3 ax, Vec3 ay, Vec3 az, double hx, double hy, double hz, int bodyAlpha, int rimAlpha) {
      box(DARK, c, ax, ay, az, hx, hy, hz, AFTER_COLOR, bodyAlpha);
      double g = 1.15;
      box(GLOW, c, ax, ay, az, hx * g, hy * 1.06, hz * g, AFTER_RIM, rimAlpha);
   }

   private static void box(BlackFlashAuraRenderer.Sink sink, Vec3 c, Vec3 ax, Vec3 ay, Vec3 az, double hx, double hy, double hz, int[] col, int alpha) {
      if (alpha > 0) {
         Vec3 x = ax.scale(hx);
         Vec3 y = ay.scale(hy);
         Vec3 z = az.scale(hz);
         Vec3[] k = new Vec3[8];

         for (int i = 0; i < 8; i++) {
            k[i] = c.add(x.scale((i & 1) == 0 ? -1.0 : 1.0)).add(y.scale((i & 2) == 0 ? -1.0 : 1.0)).add(z.scale((i & 4) == 0 ? -1.0 : 1.0));
         }

         int[][] faces = new int[][]{{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};

         for (int[] fc : faces) {
            sink.quad(k[fc[0]], k[fc[1]], k[fc[2]], k[fc[3]], col[0], col[1], col[2], alpha, alpha, alpha, alpha);
         }
      }
   }

   private static Vec3 safeNorm(Vec3 v, Vec3 fallback) {
      double l = v.length();
      return !(l < 1.0E-6) && Double.isFinite(l) ? v.scale(1.0 / l) : fallback;
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private BlackFlashAuraRenderer() {
   }

   private static final class Aura {
      final long startMs;
      final long durationMs;
      final float fadePower;
      final long seed;
      final boolean aura;
      final boolean firstPerson;
      final boolean afterimages;
      final ArrayDeque<Vec3> trail = new ArrayDeque<>();
      Vec3 lastGhost = null;

      Aura(long startMs, long durationMs, float fadePower, long seed, boolean aura, boolean firstPerson, boolean afterimages) {
         this.startMs = startMs;
         this.durationMs = durationMs;
         this.fadePower = fadePower;
         this.seed = seed;
         this.aura = aura;
         this.firstPerson = firstPerson;
         this.afterimages = afterimages;
      }

      float strength(long now) {
         float f = (float)(now - this.startMs) / (float)Math.max(1L, this.durationMs);
         return f >= 1.0F ? 0.0F : (float)Math.pow(1.0F - f, Math.max(0.2F, this.fadePower * 0.6F));
      }
   }

   private record Ghost(Vec3 feet, Vec3 fwd, int born, float strength) {
   }

   private record Shed(Vec3 a, Vec3 b, Vec3 drift, int[] col, float size, int born, int life) {
   }

   private static final class Sink {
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
         if (ok(p0) && ok(p1) && ok(p2) && ok(p3)) {
            if (this.n + 4 > this.rgba.length) {
               int cap = this.rgba.length * 2;
               this.xyz = Arrays.copyOf(this.xyz, cap * 3);
               this.rgba = Arrays.copyOf(this.rgba, cap);
            }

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
         this.rgba[this.n++] = Math.max(0, Math.min(255, a)) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
      }

      void emit(VertexConsumer buf, Pose e) {
         int count = this.n - this.n % 4;

         for (int v = 0; v < count; v++) {
            int c = this.rgba[v];
            buf.addVertex(e, this.xyz[v * 3], this.xyz[v * 3 + 1], this.xyz[v * 3 + 2]).setColor(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, c >>> 24 & 0xFF);
         }
      }

      private static boolean ok(Vec3 p) {
         return Double.isFinite(p.x) && Double.isFinite(p.y) && Double.isFinite(p.z);
      }
   }
}
