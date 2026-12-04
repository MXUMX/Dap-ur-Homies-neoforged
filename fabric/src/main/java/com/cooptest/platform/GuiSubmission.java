package com.cooptest.platform;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

public final class GuiSubmission {
    public static ScreenRectangle scissor(GuiGraphicsExtractor context) { return context.scissorStack.peek(); }
    public static void element(GuiGraphicsExtractor context, GuiElementRenderState state) { context.guiRenderState.addGuiElement(state); }
    public static void picture(GuiGraphicsExtractor context, PictureInPictureRenderState state) { context.guiRenderState.addPicturesInPictureState(state); }
    private GuiSubmission() {}
}
