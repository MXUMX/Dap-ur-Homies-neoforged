package com.cooptest.client;

import com.cooptest.client.render.GuiEffects;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class ImpactFrameOverlay {
    private static final Identifier[] FRAMES = {
        Identifier.fromNamespaceAndPath("testcoop", "textures/impact/frame1.png"),
        Identifier.fromNamespaceAndPath("testcoop", "textures/impact/frame2.png")
    };
    private static final Random RANDOM = new Random();
    private static int currentFrame;
    private static int lastFlipFrame = -1;

    public static void render(GuiGraphicsExtractor context) {
        if (!CoopClientSettings.get().impactFramesEnabled || !CoopImpactHandler.playing) return;
        int frame = (int)((System.currentTimeMillis() - CoopImpactHandler.getStartMs()) / 33);
        if (frame != lastFlipFrame) {
            lastFlipFrame = frame;
            currentFrame = RANDOM.nextInt(FRAMES.length);
        }
        context.blit(CoopImpactHandler.whiteFrame ? GuiEffects.MULTIPLY : GuiEffects.ADD,
                FRAMES[currentFrame], 0, 0, 0, 0, context.guiWidth(), context.guiHeight(), 1, 1, 1, 1);
    }
    private ImpactFrameOverlay() {}
}
