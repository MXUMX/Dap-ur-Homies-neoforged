package com.cooptest.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import java.util.function.Consumer;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class GuiEffects {
    public static final RenderPipeline MULTIPLY = pipeline("impact_multiply",
            new BlendFunction(SourceFactor.DST_COLOR, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO));
    public static final RenderPipeline ADD = pipeline("impact_add",
            new BlendFunction(SourceFactor.ONE, DestFactor.ONE, SourceFactor.ONE, DestFactor.ZERO));

    public static void register(Consumer<RenderPipeline> registrar) {
        registrar.accept(MULTIPLY);
        registrar.accept(ADD);
    }

    private static RenderPipeline pipeline(String name, BlendFunction blend) {
        return RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("coopmoves", "pipeline/" + name))
                .withColorTargetState(new ColorTargetState(blend)).build();
    }

    public static void line(GuiGraphicsExtractor context, float x1, float y1, float x2, float y2,
                            float width, int startColor, int endColor) {
        float dx = x2 - x1, dy = y2 - y1;
        float length = (float)Math.hypot(dx, dy);
        if (length < 0.001f) return;
        float nx = -dy / length * width / 2, ny = dx / length * width / 2;
        var pose = new Matrix3x2f(context.pose());
        int left = (int)Math.floor(Math.min(x1, x2) - width);
        int top = (int)Math.floor(Math.min(y1, y2) - width);
        int right = (int)Math.ceil(Math.max(x1, x2) + width);
        int bottom = (int)Math.ceil(Math.max(y1, y2) + width);
        var bounds = new ScreenRectangle(left, top, right - left, bottom - top).transformMaxBounds(pose);
        var scissor = com.cooptest.platform.GuiSubmission.scissor(context);
        if (scissor != null) bounds = scissor.intersection(bounds);
        if (bounds == null) return;
        com.cooptest.platform.GuiSubmission.element(context, new Line(pose, x1, y1, x2, y2, nx, ny,
                startColor, endColor, scissor, bounds));
    }

    private record Line(Matrix3x2fc pose, float x1, float y1, float x2, float y2, float nx, float ny,
                        int startColor, int endColor, ScreenRectangle scissorArea,
                        ScreenRectangle bounds) implements GuiElementRenderState {
        @Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
        @Override public void buildVertices(VertexConsumer output) {
            output.addVertexWith2DPose(pose, x1 - nx, y1 - ny).setColor(startColor);
            output.addVertexWith2DPose(pose, x1 + nx, y1 + ny).setColor(startColor);
            output.addVertexWith2DPose(pose, x2 + nx, y2 + ny).setColor(endColor);
            output.addVertexWith2DPose(pose, x2 - nx, y2 - ny).setColor(endColor);
        }
    }
    private GuiEffects() {}
}
