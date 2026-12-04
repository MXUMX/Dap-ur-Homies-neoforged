package com.cooptest.platform;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

public final class GuiSubmission {
    public static ScreenRectangle scissor(GuiGraphicsExtractor context) { return context.peekScissorStack(); }
    public static void element(GuiGraphicsExtractor context, GuiElementRenderState state) { context.submitGuiElementRenderState(state); }
    public static void picture(GuiGraphicsExtractor context, PictureInPictureRenderState state) { context.submitPictureInPictureRenderState(state); }
    private GuiSubmission() {}
}
