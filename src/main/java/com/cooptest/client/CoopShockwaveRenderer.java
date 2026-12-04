package com.cooptest.client;

import com.cooptest.client.render.EffectRenderTypes;
import com.cooptest.client.render.WorldGeometry;
import com.cooptest.platform.WorldRenderContext;
import net.minecraft.world.phys.Vec3;

public final class CoopShockwaveRenderer {
    private static Vec3 center;
    private static long startMs;

    public static void start(Vec3 position) {
        center = position;
        startMs = System.currentTimeMillis();
    }

    public static void render(WorldRenderContext context) {
        if (center == null) return;
        float progress = (System.currentTimeMillis() - startMs) / 450.0f;
        if (progress >= 1) { center = null; return; }
        float alpha = (1 - progress) * (1 - progress);
        Vec3 origin = center.subtract(context.camera().position());
        var geometry = WorldGeometry.current();
        var output = geometry.getBuffer(EffectRenderTypes.OVERLAY);
        // Thin ribbons replace the removed debug-line-strip pipeline.
        for (int ring = 0; ring < 3; ring++) {
            float radius = ((progress + ring * 0.15f) % 1) * 2.5f;
            int color = (int)(255 * alpha * (1 - ring * 0.25f)) << 24 | 0xFFFFFF;
            for (int segment = 0; segment < 48; segment++) {
                double a = Math.PI * 2 * segment / 48;
                double b = Math.PI * 2 * (segment + 1) / 48;
                float inner = Math.max(0, radius - 0.012f), outer = radius + 0.012f;
                output.addVertex((float)(origin.x + Math.cos(a) * inner), (float)origin.y,
                        (float)(origin.z + Math.sin(a) * inner)).setColor(color);
                output.addVertex((float)(origin.x + Math.cos(a) * outer), (float)origin.y,
                        (float)(origin.z + Math.sin(a) * outer)).setColor(color);
                output.addVertex((float)(origin.x + Math.cos(b) * outer), (float)origin.y,
                        (float)(origin.z + Math.sin(b) * outer)).setColor(color);
                output.addVertex((float)(origin.x + Math.cos(b) * inner), (float)origin.y,
                        (float)(origin.z + Math.sin(b) * inner)).setColor(color);
            }
        }
        geometry.endBatch(EffectRenderTypes.OVERLAY);
    }
    private CoopShockwaveRenderer() {}
}
