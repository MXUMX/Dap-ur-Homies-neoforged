package com.cooptest.blackflash;

import com.cooptest.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class BlackFlashRewards {
   private static final int ADD_TICKS = 1200;
   private static final int MAX_TICKS = 12000;
   private static final int STRENGTH_AMP = 0;
   private static final int REGEN_AMP = 0;
   private static final int ABSORPTION_AMP = 1;
   private static final int ABSORPTION_TICKS = 2400;

   public static void grant(ServerPlayer p) {
      if (p != null && !p.isRemoved() && p.isAlive()) {
         stack(p, ModEffects.TODO, 1200, 0);
         stack(p, MobEffects.STRENGTH, 1200, 0);
         stack(p, MobEffects.REGENERATION, 1200, 0);
         p.setHealth(p.getMaxHealth());
         p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 1, false, true));
         ServerLevel w = (ServerLevel)p.level();
         w.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.9, p.getZ(), 5, 0.4, 0.2, 0.4, 0.0);
         w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.5F);
      }
   }

   private static void stack(ServerPlayer p, Holder<MobEffect> effect, int addTicks, int amp) {
      MobEffectInstance cur = p.getEffect(effect);
      int left = cur != null && !cur.isInfiniteDuration() ? cur.getDuration() : 0;
      int level = cur == null ? amp : Math.max(amp, cur.getAmplifier());
      if (cur == null || !cur.isInfiniteDuration()) {
         int total = Math.min(12000, left + addTicks);
         p.removeEffect(effect);
         p.addEffect(new MobEffectInstance(effect, total, level, false, true, true));
      }
   }

   private BlackFlashRewards() {
   }
}
