package com.cooptest.platform;

import com.cooptest.client.ShaderpackImpactFrames;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;

public final class PictureInPictureRegistration {
    public static void register() {
        PictureInPictureRendererRegistry.register(context -> ShaderpackImpactFrames.createRenderer(context.bufferSource()));
    }
    private PictureInPictureRegistration() {}
}
