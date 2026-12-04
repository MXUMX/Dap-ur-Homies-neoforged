package com.cooptest.platform;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@FunctionalInterface
public interface HudRenderCallback {
   Event<HudRenderCallback> EVENT = new Event<>();

   void onHudRender(GuiGraphicsExtractor var1, DeltaTracker var2);
}
