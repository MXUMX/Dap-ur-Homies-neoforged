package com.cooptest.client;

import com.cooptest.GrabInputHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.platform.WorldRenderContext;
import com.cooptest.platform.WorldRenderEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class TrajectoryRenderer {
   private static final int TRAJECTORY_POINTS = 30;
   private static final float TIME_STEP = 0.1F;
   private static final float GRAVITY = 0.08F;
   private static final float DRAG = 0.02F;
   private static final float DOT_SIZE = 0.08F;
   private static final float MIN_POWER_MULT = 1.5F;
   private static final float MAX_POWER_MULT = 3.5F;

   public static void register() {
      WorldRenderEvents.AFTER_TRANSLUCENT.register(TrajectoryRenderer::render);
   }

   private static void render(WorldRenderContext context) {
      Minecraft client = Minecraft.getInstance();
      if (client.player != null && client.level != null) {
         PoseState pose = PoseNetworking.poseStates.getOrDefault(client.player.getUUID(), PoseState.NONE);
         if (pose == PoseState.GRAB_HOLDING) {
            float chargeProgress = GrabInputHandler.getThrowChargeProgress();
            if (!(chargeProgress <= 0.0F)) {
               float power = 1.5F + 2.0F * chargeProgress;
               Vec3 lookVec = client.player.getViewVector(context.tickCounter().getGameTimeDeltaPartialTick(true));
               Vec3 startPos = client.player.getEyePosition().add(0.0, 0.5, 0.0);
               Vec3 velocity = lookVec.scale(power);
               Vec3[] points = new Vec3[30];
               Vec3 pos = startPos;
               Vec3 vel = velocity;

               for (int i = 0; i < 30; i++) {
                  points[i] = pos;
                  Vec3 var12 = vel.add(0.0, -0.08F, 0.0);
                  vel = var12.scale(0.9800000004470348);
                  pos = pos.add(vel);
                  if (pos.y < client.player.getY() - 10.0) {
                     break;
                  }
               }

               renderTrajectoryDots(context, points, chargeProgress);
            }
         }
      }
   }

   private static void renderTrajectoryDots(WorldRenderContext context, Vec3[] points, float charge) {
      Minecraft client = Minecraft.getInstance();
      Camera camera = context.camera();
      Vec3 camPos = camera.position();
      PoseStack matrices = context.matrixStack();
      matrices.pushPose();
      matrices.translate(-camPos.x, -camPos.y, -camPos.z);
      var buffer = com.cooptest.client.render.WorldGeometry.current().getBuffer(com.cooptest.client.render.EffectRenderTypes.CORE);
      Matrix4f matrix = matrices.last().pose();
      int r = (int)(charge * 255.0F);
      int g = (int)((1.0F - charge) * 255.0F);
      int b = 50;
      int alpha = 200;

      for (int i = 0; i < points.length && points[i] != null; i++) {
         Vec3 point = points[i];
         float fadeAlpha = alpha * (1.0F - (float)i / points.length);
         float size = 0.08F * (1.0F - (float)i / points.length * 0.5F);
         float x = (float)point.x;
         float y = (float)point.y;
         float z = (float)point.z;
         buffer.addVertex(matrix, x - size, y - size, z + size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x + size, y - size, z + size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x + size, y + size, z + size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x - size, y + size, z + size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x + size, y - size, z - size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x - size, y - size, z - size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x - size, y + size, z - size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x + size, y + size, z - size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x - size, y + size, z - size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x - size, y + size, z + size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x + size, y + size, z + size).setColor(r, g, b, (int)fadeAlpha);
         buffer.addVertex(matrix, x + size, y + size, z - size).setColor(r, g, b, (int)fadeAlpha);
      }

      com.cooptest.client.render.WorldGeometry.current().endBatch(com.cooptest.client.render.EffectRenderTypes.CORE);
      matrices.popPose();
   }
}
