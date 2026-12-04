package com.cooptest.client;

import com.cooptest.ChargedDapHandler;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.EnvType;
import com.cooptest.platform.Environment;
import com.cooptest.platform.HudRenderCallback;
import com.cooptest.platform.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;


@Environment(EnvType.CLIENT)
public class FireComboClientHandler {
   private static final int PROMPT_COLOR = -42466;
   private static final int PROMPT_DONE_COLOR = -10027162;
   private static final float PROMPT_SCALE = 1.0F;
   private static final int PROMPT_ABOVE_HOTBAR = 62;
   private static final net.minecraft.client.KeyMapping.Category MOD_KEY_CATEGORY = com.cooptest.platform.KeyBindingHelper.CATEGORY;
   private static long armedUntil = 0L;
   private static long promptFrom = 0L;
   private static boolean sentThisWindow = false;
   private static boolean wasPressed = false;

   public static boolean isArmed() {
      return System.currentTimeMillis() < armedUntil;
   }

   private static boolean promptVisible() {
      long now = System.currentTimeMillis();
      return now >= promptFrom && now < armedUntil;
   }

   public static void onWindow(boolean open, int armedMs, int promptDelayMs) {
      if (open) {
         long now = System.currentTimeMillis();
         armedUntil = now + armedMs;
         promptFrom = now + promptDelayMs;
         sentThisWindow = false;
         wasPressed = isDapKeyDown(Minecraft.getInstance());
      } else {
         armedUntil = 0L;
         promptFrom = 0L;
      }
   }

   public static void register() {
      ClientTickEvents.START_CLIENT_TICK.register(client -> {
         if (client.player != null && client.options != null) {
            if (CoopAnimationHandler.isFireDapLocked(client.player.getUUID())) {
               for (KeyMapping kb : client.options.keyMappings) {
                  if (com.cooptest.platform.KeyBindingHelper.CATEGORY.equals(kb.getCategory()) || kb == client.options.keyAttack || kb == client.options.keyUse) {
                     while (kb.consumeClick()) {
                     }

                     kb.setDown(false);
                  }
               }
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player == null) {
            armedUntil = 0L;
            promptFrom = 0L;
         } else {
            boolean pressed = isDapKeyDown(client);
            if (pressed && !wasPressed && isArmed()) {
               ClientPlayNetworking.send(new ChargedDapHandler.FireDapJPressPayload());
               sentThisWindow = true;
            }

            wasPressed = pressed;
         }
      });
      HudRenderCallback.EVENT.register((ctx, tickDelta) -> {
         if (promptVisible()) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
               int cx = client.getWindow().getGuiScaledWidth() / 2;
               int cy = client.getWindow().getGuiScaledHeight() - 62;
               org.joml.Matrix3x2fStack matrices = ctx.pose();
               matrices.pushMatrix();
               matrices.translate(cx, cy);
               matrices.scale(1.0F, 1.0F);
               String label = dapKeyLabel();
               int w = client.font.width(label);
               ctx.text(client.font, label, -w / 2, 0, sentThisWindow ? -10027162 : -42466, true);
               matrices.popMatrix();
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
         armedUntil = 0L;
         promptFrom = 0L;
         ChargedDapClientHandler.clearFireDapState();
      });
   }

   private static Key dapKey() {
      KeyMapping kb = ChargedDapClientHandler.getChargedDapKey();
      return kb == null ? com.cooptest.platform.ClientInputs.KEYBOARD.getOrCreate(InputConstants.KEY_G) : KeyBindingHelper.getBoundKeyOf(kb);
   }

   private static boolean isDapKeyDown(Minecraft client) {
      if (client != null && client.getWindow() != null) {
         Key key = dapKey();
         int code = key.getValue();
         if (code == InputConstants.UNKNOWN.getValue()) {
            return false;
         }

         long win = client.getWindow().handle();
         return key.getType() == Type.MOUSE ? com.cooptest.platform.ClientInputs.mouseDown(code) : com.cooptest.platform.ClientInputs.keyDown(code);
      } else {
         return false;
      }
   }

   private static String dapKeyLabel() {
      Key key = dapKey();
      if (key.getValue() == InputConstants.UNKNOWN.getValue()) {
         return "?";
      }

      String s = key.getDisplayName().getString();
      return s.isEmpty() ? "?" : s.toUpperCase();
   }
}
