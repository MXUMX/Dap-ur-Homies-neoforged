package com.cooptest.platform;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Husk;

public final class MinecraftTypes {
    public static final EntityType<ArmorStand> ARMOR_STAND = EntityTypes.ARMOR_STAND;
    public static final EntityType<LightningBolt> LIGHTNING_BOLT = EntityTypes.LIGHTNING_BOLT;
    public static final EntityType<Cow> COW = EntityTypes.COW;
    public static final EntityType<Cod> COD = EntityTypes.COD;
    public static final EntityType<Husk> HUSK = EntityTypes.HUSK;
    private MinecraftTypes() {}
}
