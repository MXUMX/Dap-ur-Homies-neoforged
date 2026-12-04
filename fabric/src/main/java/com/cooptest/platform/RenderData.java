package com.cooptest.platform;

import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.context.ContextKey;

public final class RenderData {
    private static final Map<ContextKey<?>, RenderStateDataKey<?>> keys = java.util.Collections.synchronizedMap(new IdentityHashMap<>());
    @SuppressWarnings("unchecked")
    private static <T> RenderStateDataKey<T> key(ContextKey<T> key) {
        return (RenderStateDataKey<T>)keys.computeIfAbsent(key, ignored -> RenderStateDataKey.create(key::toString));
    }
    public static <T> T get(EntityRenderState state, ContextKey<T> key) { return ((FabricRenderState)state).getData(key(key)); }
    public static <T> void set(EntityRenderState state, ContextKey<T> key, T value) { ((FabricRenderState)state).setData(key(key), value); }
    private RenderData() {}
}
