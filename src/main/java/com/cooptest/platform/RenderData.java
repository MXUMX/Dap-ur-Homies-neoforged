package com.cooptest.platform;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.context.ContextKey;

public final class RenderData {
    public static <T> T get(EntityRenderState state, ContextKey<T> key) { return state.getRenderData(key); }
    public static <T> void set(EntityRenderState state, ContextKey<T> key, T value) { state.setRenderData(key, value); }
    private RenderData() {}
}
