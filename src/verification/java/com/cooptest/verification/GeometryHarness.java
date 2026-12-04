package com.cooptest.verification;

import com.cooptest.client.render.EffectRenderTypes;
import com.cooptest.client.render.WorldGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;

public final class GeometryHarness {
    public static void main(String[] arguments) {
        var core = EffectRenderTypes.CORE;
        var glow = EffectRenderTypes.GLOW;
        var frame = WorldGeometry.extract(() -> {
            var geometry = WorldGeometry.current();
            var vertices = geometry.getBuffer(core);
            var pose = new PoseStack();
            pose.translate(2, 3, 4);
            vertices.addVertex(pose.last(), 1, 1, 1).setColor(10, 20, 30, 40);
            vertices.addVertex(5, 6, 7).setColor(0xFF112233).setUv(.2f, .3f)
                    .setUv1(1, 2).setUv2(3, 4).setNormal(0, 1, 0).setLineWidth(2);
            geometry.endBatch(core);
            geometry.getBuffer(glow).addVertex(8, 9, 10).setColor(0xFF000000);
        });
        check(frame.size() == 2, "Both effect layers must be retained");
        check(frame.get(0).vertices().size() == 2, "Final vertex must flush without a following vertex");
        var first = frame.get(0).vertices().getFirst();
        check(first.x() == 3 && first.y() == 4 && first.z() == 5, "Source pose must be copied at extraction");
        check(first.color() == 0x280A141E, "RGBA channels must pack correctly");
        var second = frame.get(0).vertices().get(1);
        check(second.attributes() == 31 && second.u() == .2f && second.overlayV() == 2
                && second.lightV() == 4 && second.normalY() == 1 && second.lineWidth() == 2,
                "Vertex attributes lost during extraction");
        var output = new Capture();
        frame.get(0).submit(new PoseStack().last(), output);
        check(output.positions.size() == 2 && output.colors.equals(List.of(0x280A141E, 0xFF112233)),
                "Submission must replay every extracted vertex and color");
        check(output.attributes == 31, "Submission must replay optional vertex attributes");
        try {
            var uv3 = VertexConsumer.class.getMethod("setUv3", float.class, float.class);
            var extra = WorldGeometry.extract(() -> {
                var vertex = WorldGeometry.current().getBuffer(core).addVertex(1, 2, 3);
                try { uv3.invoke(vertex, .4f, .6f); }
                catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
            });
            var extraOutput = new Capture();
            extra.getFirst().submit(new PoseStack().last(), extraOutput);
            check(extraOutput.uv3U == .4f && extraOutput.uv3V == .6f && (extraOutput.attributes & 32) != 0,
                    "26.3 UV3 coordinates must survive extraction and submission");
        } catch (NoSuchMethodException olderMinecraft) {}
        try {
            frame.get(0).vertices().clear();
            throw new AssertionError("Extracted vertex list must be immutable");
        } catch (UnsupportedOperationException expected) {}
        var anotherFrame = WorldGeometry.extract(() -> WorldGeometry.current().getBuffer(core)
                .addVertex(0, 0, 0).setColor(0));
        check(frame.get(0).vertices().getFirst().color() == 0x280A141E
                && anotherFrame.getFirst().vertices().getFirst().color() == 0, "Frames must not share mutable vertices");
        try {
            WorldGeometry.extract(() -> { throw new IllegalArgumentException("capture failed"); });
        } catch (IllegalArgumentException expected) {}
        try {
            WorldGeometry.current();
            throw new AssertionError("Failed extraction leaked its active frame");
        } catch (IllegalStateException expected) {}
        System.out.println("Geometry extraction/submission checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Capture implements VertexConsumer {
        final List<float[]> positions = new ArrayList<>();
        final List<Integer> colors = new ArrayList<>();
        int attributes;
        float uv3U, uv3V;
        @Override public VertexConsumer addVertex(float x, float y, float z) { positions.add(new float[]{x,y,z}); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(a << 24 | r << 16 | g << 8 | b); }
        @Override public VertexConsumer setColor(int color) { colors.add(color); return this; }
        @Override public VertexConsumer setUv(float u, float v) { attributes |= 1; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { attributes |= 2; return this; }
        @Override public VertexConsumer setUv2(int u, int v) { attributes |= 4; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { attributes |= 8; return this; }
        @Override public VertexConsumer setLineWidth(float width) { attributes |= 16; return this; }
        public VertexConsumer setUv3(float u, float v) { uv3U = u; uv3V = v; attributes |= 32; return this; }
    }
}
