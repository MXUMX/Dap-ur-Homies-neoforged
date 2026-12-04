package com.cooptest.highfive.client;

import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.highfive.ReadyHugHandler;
import com.cooptest.platform.ClientPlayConnectionEvents;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.UUID;
import net.minecraft.client.Minecraft;


public class ReadyHugClientHandler {
   private static boolean shiftWasHeld = false;
   private static boolean inHug = false;
   private static UUID partnerId = null;
   private static final int WATCHDOG_TICKS = 100;
   private static int ticksSinceSignal = 0;

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(ReadyHugHandler.HugSessionPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         ticksSinceSignal = 0;
         inHug = payload.active();
         partnerId = payload.active() ? payload.partner() : null;
         if (!payload.active()) {
            shiftWasHeld = false;
         }
      }));
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (client.player == null) {
            forceRelease();
         } else {
            if (inHug) {
               if (++ticksSinceSignal > 100) {
                  forceRelease();
               }
            } else {
               ticksSinceSignal = 0;
            }

            UUID id = client.player.getUUID();
            PoseState pose = PoseNetworking.poseStates.getOrDefault(id, PoseState.NONE);
            if (pose != PoseState.GRAB_READY && !inHug) {
               if (shiftWasHeld) {
                  ClientPlayNetworking.send(new ReadyHugHandler.HugShiftPayload(false, false));
                  shiftWasHeld = false;
               }
            } else {
               long win = client.getWindow().handle();
               boolean held = isCrouchKeyDown(client);
               boolean rightClick = com.cooptest.platform.ClientInputs.mouseDown(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
               if (held != shiftWasHeld) {
                  ClientPlayNetworking.send(new ReadyHugHandler.HugShiftPayload(held, rightClick));
                  shiftWasHeld = held;
               } else if (held && client.player.tickCount % 5 == 0) {
                  ClientPlayNetworking.send(new ReadyHugHandler.HugShiftPayload(true, rightClick));
               }
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> forceRelease());
      ClientPlayConnectionEvents.JOIN.register((h, s, c) -> forceRelease());
   }

   public static void forceRelease() {
      inHug = false;
      partnerId = null;
      shiftWasHeld = false;
      ticksSinceSignal = 0;
   }

   public static boolean isLocalPlayerInHug() {
      return inHug;
   }

   public static UUID getPartnerId() {
      return partnerId;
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
