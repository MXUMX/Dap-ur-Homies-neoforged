package com.cooptest.platform;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class ClientAccess {
    public static Screen screen(Minecraft client) { return client.gui.screen(); }
    public static void setScreen(Minecraft client, Screen screen) { client.gui.setScreen(screen); }
    public static boolean hudHidden(Minecraft client) { return client.gui.hud.isHidden(); }
    public static Camera camera(Minecraft client) { return client.gameRenderer.mainCamera(); }
    public static RenderTarget target(Minecraft client) { return client.gameRenderer.mainRenderTarget(); }
    private ClientAccess() {}
}
