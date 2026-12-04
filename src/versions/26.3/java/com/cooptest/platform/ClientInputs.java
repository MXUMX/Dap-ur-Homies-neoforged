package com.cooptest.platform;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLMouse;

public final class ClientInputs {
    public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYBOARD;
    public static boolean keyDown(int key) { return key > 0 && InputConstants.isKeyDown(key); }
    public static boolean mouseDown(int button) {
        return button > 0 && button <= 32 && (SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer)null,
                (java.nio.FloatBuffer)null) & (1 << (button - 1))) != 0;
    }
    public static boolean down(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.MOUSE ? mouseDown(key.getValue()) : keyDown(key.getValue());
    }
    private ClientInputs() {}
}
