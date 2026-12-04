package com.cooptest.client;

import com.cooptest.client.render.EffectRenderTypes;
import com.cooptest.client.render.WorldGeometry;
import com.cooptest.platform.WorldRenderEvents;

final class HuddleFxDraw {
    static void register() {
        WorldRenderEvents.LAST.register(context -> {
            var camera = context.camera();
            var buffers = WorldGeometry.current();
            var output = buffers.getBuffer(EffectRenderTypes.DARK);
            HuddleFxClient.render(camera.position(), camera.yRot(), camera.xRot(),
                    (x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, color) -> {
                        output.addVertex((float)x1, (float)y1, (float)z1).setColor(color);
                        output.addVertex((float)x2, (float)y2, (float)z2).setColor(color);
                        output.addVertex((float)x3, (float)y3, (float)z3).setColor(color);
                        output.addVertex((float)x4, (float)y4, (float)z4).setColor(color);
                    });
            buffers.endBatch(EffectRenderTypes.DARK);
        });
    }
    private HuddleFxDraw() {}
}
