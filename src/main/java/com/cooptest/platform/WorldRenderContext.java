package com.cooptest.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;

public interface WorldRenderContext {
   Camera camera();

   PoseStack matrixStack();

   DeltaTracker tickCounter();
}
