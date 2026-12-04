package com.cooptest.highfive.client;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.highfive.ReadyPushHandler;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.UUID;
import net.minecraft.client.Minecraft;


public class ReadyPushClientHandler {
   private static boolean lastShift = false;
   private static boolean lastRight = false;
   private static int refreshTicks = 0;

   public static void register() {
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player != null) {
            UUID id = client.player.getUUID();
            PoseState pose = PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE);
            boolean relevant = pose == PoseState.GRAB_READY || pose == PoseState.PUSH_IDLE;
            if (!relevant) {
               if (lastShift || lastRight) {
                  ClientPlayNetworking.send(new ReadyPushHandler.PushInputPayload(false, false));
                  lastShift = false;
                  lastRight = false;
               }
            } else {
               long win = client.getWindow().handle();
               boolean shift = isCrouchKeyDown(client);
               boolean right = com.cooptest.platform.ClientInputs.mouseDown(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
               boolean changed = shift != lastShift || right != lastRight;
               if (changed || shift && ++refreshTicks >= 5) {
                  if (!changed) {
                     refreshTicks = 0;
                  }

                  ClientPlayNetworking.send(new ReadyPushHandler.PushInputPayload(shift, right));
                  lastShift = shift;
                  lastRight = right;
               }
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> reset());
      ClientPlayConnectionEvents.JOIN.register((h, s, c) -> reset());
   }

   private static void reset() {
      lastShift = false;
      lastRight = false;
      refreshTicks = 0;
   }

   private static boolean isCrouchKeyDown(Minecraft client) {
      if (client != null && client.getWindow() != null && client.options != null) {
         Key key = KeyBindingHelper.getBoundKeyOf(client.options.keyShift);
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
}
