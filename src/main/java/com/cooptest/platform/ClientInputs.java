package com.cooptest.platform;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class ClientInputs {
    public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYSYM;
    public static boolean keyDown(int key) { return key >= 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key); }
    public static boolean mouseDown(int button) { return button >= 0 && GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(), button) == GLFW.GLFW_PRESS; }
    public static boolean down(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.MOUSE ? mouseDown(key.getValue()) : keyDown(key.getValue());
    }
    private ClientInputs() {}
}
