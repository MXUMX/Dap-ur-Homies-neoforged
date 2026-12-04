package com.cooptest.platform;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public final class ServerLivingEntityEvents {
   public static final Event<ServerLivingEntityEvents.AllowDamage> ALLOW_DAMAGE = new Event<>();
   public static final Event<ServerLivingEntityEvents.AllowDeath> ALLOW_DEATH = new Event<>();
   public static final Event<ServerLivingEntityEvents.AfterDeath> AFTER_DEATH = new Event<>();

   private ServerLivingEntityEvents() {
   }

   @FunctionalInterface
   public interface AfterDeath {
      void afterDeath(LivingEntity var1, DamageSource var2);
   }

   @FunctionalInterface
   public interface AllowDamage {
      boolean allowDamage(LivingEntity var1, DamageSource var2, float var3);
   }

   @FunctionalInterface
   public interface AllowDeath {
      boolean allowDeath(LivingEntity var1, DamageSource var2, float var3);
   }
}
