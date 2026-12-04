package com.cooptest.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderType;

/** Copies effect vertices during extraction; submission never reads live players or effect maps. */
public final class WorldGeometry {
    private static final ThreadLocal<WorldGeometry> ACTIVE = new ThreadLocal<>();
    private final Map<RenderType, Capture> pending = new LinkedHashMap<>();
    private final List<Batch> batches = new ArrayList<>();

    public static WorldGeometry current() {
        WorldGeometry geometry = ACTIVE.get();
        if (geometry == null) throw new IllegalStateException("Effect geometry outside level extraction");
        return geometry;
    }

    public static List<Batch> extract(Runnable effects) {
        WorldGeometry previous = ACTIVE.get();
        WorldGeometry geometry = new WorldGeometry();
        ACTIVE.set(geometry);
        try {
            effects.run();
            geometry.endBatch();
            return List.copyOf(geometry.batches);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public VertexConsumer getBuffer(RenderType type) {
        return pending.computeIfAbsent(type, ignored -> new Capture());
    }

    public void endBatch(RenderType type) {
        Capture capture = pending.remove(type);
        if (capture != null) {
            List<Vertex> vertices = capture.finish();
            if (!vertices.isEmpty()) batches.add(new Batch(type, vertices));
        }
    }

    public void endBatch() {
        for (RenderType type : List.copyOf(pending.keySet())) endBatch(type);
    }

    public record Batch(RenderType type, List<Vertex> vertices) {
        public Batch { vertices = List.copyOf(vertices); }

        public void submit(PoseStack.Pose pose, VertexConsumer output) {
            for (Vertex vertex : vertices) vertex.submit(pose, output);
        }
    }

    public record Vertex(float x, float y, float z, int color, float u, float v,
                         int overlayU, int overlayV, int lightU, int lightV,
                         float normalX, float normalY, float normalZ, float lineWidth, int attributes, float u3, float v3) {
        void submit(PoseStack.Pose pose, VertexConsumer output) {
            output.addVertex(pose, x, y, z).setColor(color);
            if ((attributes & 1) != 0) output.setUv(u, v);
            if ((attributes & 2) != 0) output.setUv1(overlayU, overlayV);
            if ((attributes & 4) != 0) output.setUv2(lightU, lightV);
            if ((attributes & 8) != 0) output.setNormal(pose, normalX, normalY, normalZ);
            if ((attributes & 16) != 0) output.setLineWidth(lineWidth);
            if ((attributes & 32) != 0) output.setUv3(u3, v3);
        }
    }

    private static final class Capture implements VertexConsumer {
        private final List<Vertex> vertices = new ArrayList<>();
        private boolean building;
        private float x, y, z, u, v, nx, ny, nz, width, u3, v3;
        private int color, overlayU, overlayV, lightU, lightV, attributes;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            flush();
            building = true;
            this.x = x;
            this.y = y;
            this.z = z;
            color = 0xFFFFFFFF;
            attributes = 0;
            return this;
        }

        private void flush() {
            if (!building) return;
            vertices.add(new Vertex(x, y, z, color, u, v, overlayU, overlayV, lightU, lightV,
                    nx, ny, nz, width, attributes, u3, v3));
            building = false;
        }

        List<Vertex> finish() {
            flush();
            return List.copyOf(vertices);
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor((a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255);
        }
        @Override public VertexConsumer setColor(int argb) { color = argb; return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            this.u = u; this.v = v; attributes |= 1; return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) {
            overlayU = u; overlayV = v; attributes |= 2; return this;
        }
        @Override public VertexConsumer setUv2(int u, int v) {
            lightU = u; lightV = v; attributes |= 4; return this;
        }
        @Override public VertexConsumer setNormal(float x, float y, float z) {
            nx = x; ny = y; nz = z; attributes |= 8; return this;
        }
        @Override public VertexConsumer setLineWidth(float width) {
            this.width = width; attributes |= 16; return this;
        }
        @Override public VertexConsumer setUv3(float u, float v) {
            u3 = u; v3 = v; attributes |= 32; return this;
        }
    }
}
