package com.cooptest.client;

import com.cooptest.HuddleHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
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
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;


@Environment(EnvType.CLIENT)
public class HuddleClientHandler {
   private static final int BAR_WIDTH = 120;
   private static final int BAR_HEIGHT = 8;
   private static final int BAR_ABOVE_HOTBAR = 84;
   private static boolean fWasHeld = false;
   private static boolean shiftWasHeld = false;
   private static boolean gWasHeld = false;
   private static long breakUntil = 0L;
   private static long breakLen = 1L;
   private static boolean breakSent = false;
   private static boolean gLock = false;
   private static boolean gHoldSent = false;
   private static int holdingCount = 0;
   private static int holdingOf = 0;
   private static final Set<UUID> holders = new HashSet<>();
   private static boolean suppressSneak = false;
   private static boolean barActive = false;
   private static float barFill = 0.0F;
   private static int barPlayers = 0;
   private static boolean yawLocked = false;
   private static float lockedYaw = 0.0F;
   private static boolean serverYawPinned = false;

   public static float breakLeft() {
      long now = System.currentTimeMillis();
      return now >= breakUntil ? 0.0F : (float)(breakUntil - now) / (float)breakLen;
   }

   public static boolean breakSent() {
      return breakSent;
   }

   public static boolean blocksG() {
      return gLock || breakLeft() > 0.0F;
   }

   public static float barFill() {
      return barFill;
   }

   public static boolean isCameraPinned() {
      return yawLocked;
   }

   public static void register() {
      ClientPlayNetworking.registerGlobalReceiver(HuddleHandler.HuddleEndPayload.ID, (payload, ctx) -> ctx.client().execute(HuddleClientHandler::clearLocal));
      ClientPlayNetworking.registerGlobalReceiver(HuddleHandler.HuddleBarPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         barFill = payload.fill();
         barPlayers = payload.players();
         barActive = payload.active();
         if (!payload.active()) {
            yawLocked = false;
            serverYawPinned = false;
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(HuddleHandler.HuddleYawPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         Minecraft client = ctx.client();
         if (!Float.isFinite(payload.yaw()) || client.player == null || !CoopAnimationHandler.isInHuddleAnim(client.player.getUUID())) {
            return;
         }
         lockedYaw = payload.yaw();
         yawLocked = true;
         serverYawPinned = true;
         client.player.setYRot(lockedYaw);
         client.player.setYHeadRot(lockedYaw);
         client.player.setYBodyRot(lockedYaw);
      }));
      ClientPlayNetworking.registerGlobalReceiver(HuddleHandler.HuddleHoldInfoPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         holdingCount = payload.holding();
         holdingOf = payload.players();
         holders.clear();
         holders.addAll(payload.holders());
      }));
      ClientPlayNetworking.registerGlobalReceiver(HuddleHandler.HuddleBreakPayload.ID, (payload, ctx) -> ctx.client().execute(() -> {
         long now = System.currentTimeMillis();
         breakLen = Math.max(1, payload.ms());
         breakUntil = payload.ms() > 0 ? now + payload.ms() : 0L;
         if (payload.ms() > 0) {
            breakSent = false;
            gLock = true;
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(
         HuddleHandler.HuddleShakePayload.ID,
         (payload, ctx) -> ctx.client().execute(() -> CoopCameraShakeHandler.shake(payload.amount(), payload.durationMs()))
      );
      ClientTickEvents.END_CLIENT_TICK
         .register(
            client -> {
               if (client.player == null) {
                  clearLocal();
               } else {
                  long win = client.getWindow().handle();
                  boolean inHuddle = CoopAnimationHandler.isInHuddleAnim(client.player.getUUID());
                  if (inHuddle || serverYawPinned) {
                     if (!yawLocked) {
                        lockedYaw = client.player.getYRot();
                        yawLocked = true;
                     }

                     client.player.setYRot(lockedYaw);
                     client.player.setYHeadRot(lockedYaw);
                     client.player.setYBodyRot(lockedYaw);
                  } else {
                     yawLocked = false;
                  }

                  boolean gHeld = com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_G);
                  boolean wantHold = inHuddle && !barActive && gHeld;
                  if (wantHold != gHoldSent) {
                     ClientPlayNetworking.send(new HuddleHandler.HuddleHoldOpenPayload(wantHold));
                     gHoldSent = wantHold;
                  }

                  if (inHuddle && barActive && gHeld && !gWasHeld) {
                     ClientPlayNetworking.send(new HuddleHandler.HuddleTapPayload());
                  }

                  if (gHeld && !gWasHeld && !breakSent && System.currentTimeMillis() < breakUntil) {
                     ClientPlayNetworking.send(new HuddleHandler.HuddleBreakPressPayload());
                     breakSent = true;
                  }

                  if (gLock && !gHeld && breakLeft() <= 0.0F) {
                     gLock = false;
                  }

                  gWasHeld = gHeld;
                  boolean shiftHeld = isBoundKeyDown(win, client.options.keyShift);
                  boolean gForCharge = isBoundKeyDown(win, ChargedDapClientHandler.getChargedDapKey());
                  suppressSneak = shiftHeld && (inHuddle || gForCharge);
                  PoseState pose = PoseNetworking.poseStates.getOrDefault(client.player.getUUID(), PoseState.NONE);
                  boolean poseBlocked = pose == PoseState.GRAB_READY
                     || pose == PoseState.GRAB_HOLDING
                     || pose == PoseState.GRABBED
                     || pose == PoseState.PUSH_IDLE
                     || pose == PoseState.PUSH_ACTION;
                  if (!inHuddle && poseBlocked) {
                     if (shiftWasHeld) {
                        ClientPlayNetworking.send(new HuddleHandler.HuddleShiftPayload(false));
                        shiftWasHeld = false;
                     }
                  } else if (shiftHeld != shiftWasHeld) {
                     ClientPlayNetworking.send(new HuddleHandler.HuddleShiftPayload(shiftHeld));
                     shiftWasHeld = shiftHeld;
                  }

                  boolean fHeld = com.cooptest.platform.ClientInputs.keyDown(com.mojang.blaze3d.platform.InputConstants.KEY_F);
                  if (fHeld != fWasHeld) {
                     ClientPlayNetworking.send(new HuddleHandler.HuddleFHoldPayload(fHeld));
                     fWasHeld = fHeld;
                  }
               }
            }
         );
      HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
         Minecraft client = Minecraft.getInstance();
         if (client.player != null) {
            if (CoopAnimationHandler.isInHuddleAnim(client.player.getUUID())) {
               HuddleHud.render(ctx, tickCounter.getGameTimeDeltaPartialTick(true), barActive, barFill, holders, holdingCount, holdingOf);
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> clearLocal());
      ClientPlayConnectionEvents.JOIN.register((h, s, c) -> clearLocal());
   }

   private static void clearLocal() {
      gLock = false;
      breakUntil = 0L;
      breakSent = false;
      gHoldSent = false;
      holdingCount = 0;
      holdingOf = 0;
      holders.clear();
      barActive = false;
      barFill = 0.0F;
      barPlayers = 0;
      yawLocked = false;
      serverYawPinned = false;
      fWasHeld = false;
      shiftWasHeld = false;
      gWasHeld = false;
      suppressSneak = false;
   }

   public static boolean isBarActive() {
      return barActive;
   }

   public static boolean isSuppressingSneak() {
      return suppressSneak;
   }

   private static boolean isBoundKeyDown(long win, KeyMapping kb) {
      if (kb == null) {
         return false;
      } else {
         Key key = KeyBindingHelper.getBoundKeyOf(kb);
         int code = key.getValue();
         if (code == InputConstants.UNKNOWN.getValue()) {
            return false;
         } else {
            return key.getType() == Type.MOUSE ? com.cooptest.platform.ClientInputs.mouseDown(code) : com.cooptest.platform.ClientInputs.keyDown(code);
         }
      }
   }
}
