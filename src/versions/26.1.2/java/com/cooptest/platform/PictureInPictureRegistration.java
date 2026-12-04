package com.cooptest.platform;

import com.cooptest.client.ShaderpackImpactFrames;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

public final class PictureInPictureRegistration {
    public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(ShaderpackImpactFrames.Frame.class, ShaderpackImpactFrames::createRenderer);
    }
    private PictureInPictureRegistration() {}
}
