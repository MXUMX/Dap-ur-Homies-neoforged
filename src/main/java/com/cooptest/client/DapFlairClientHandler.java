package com.cooptest.client;

import com.cooptest.DapFlair;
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
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;


@Environment(EnvType.CLIENT)
public class DapFlairClientHandler {
   private static final int PROMPT_COLOR = -24576;
   private static final float PROMPT_SCALE = 1.0F;
   private static final int PROMPT_ABOVE_HOTBAR = 62;
   private static long armedUntil = 0L;
   private static long promptFrom = 0L;
   private static boolean sentThisWindow = false;
   private static boolean wasPressed = false;

   public static boolean isArmed() {
      return System.currentTimeMillis() < armedUntil;
   }

   private static boolean armed() {
      return System.currentTimeMillis() < armedUntil;
   }

   private static boolean promptVisible() {
      long now = System.currentTimeMillis();
      return now >= promptFrom && now < armedUntil;
   }

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(DapFlair.FlairWindowPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         if (payload.open()) {
            long now = System.currentTimeMillis();
            armedUntil = now + payload.durationMs();
            promptFrom = now + payload.promptDelayMs();
            sentThisWindow = false;
         } else {
            armedUntil = 0L;
            promptFrom = 0L;
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(DapFlair.FlairSuccessPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         CoopCameraShakeHandler.shake(payload.shake(), payload.shakeMs());
         Minecraft c = ctx.client();
         if (c.player != null) {
            c.player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0F, 2.0F);
            c.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 1.4F);
         }

         armedUntil = 0L;
         promptFrom = 0L;
      }));
      ClientPlayNetworking.registerGlobalReceiver(
         DapFlair.FlairShakePayload.ID, (payload, ctx) -> ctx.client().execute(() -> CoopCameraShakeHandler.shake(payload.shake(), payload.shakeMs()))
      );
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player == null) {
            armedUntil = 0L;
            promptFrom = 0L;
         } else {
            boolean pressed = isDapKeyDown(client);
            if (pressed && !wasPressed && armed() && !QTEClientHandler.isActive()) {
               ClientPlayNetworking.send(new DapFlair.FlairPressPayload());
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
               ctx.pose().pushMatrix();
               ctx.pose().translate(cx, cy);
               ctx.pose().scale(1.0F, 1.0F);
               String label = dapKeyLabel();
               int w = client.font.width(label);
               ctx.text(client.font, label, -w / 2, 0, sentThisWindow ? -10027162 : -24576, true);
               ctx.pose().popMatrix();
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
         armedUntil = 0L;
         promptFrom = 0L;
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
