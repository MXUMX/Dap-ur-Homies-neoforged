package com.cooptest.platform;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Husk;

public final class MinecraftTypes {
    public static final EntityType<ArmorStand> ARMOR_STAND = EntityType.ARMOR_STAND;
    public static final EntityType<LightningBolt> LIGHTNING_BOLT = EntityType.LIGHTNING_BOLT;
    public static final EntityType<Cow> COW = EntityType.COW;
    public static final EntityType<Cod> COD = EntityType.COD;
    public static final EntityType<Husk> HUSK = EntityType.HUSK;
    private MinecraftTypes() {}
}
