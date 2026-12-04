package com.cooptest.platform;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;

public final class NoiseSampler {
    private final PerlinNoise noise = new PerlinNoise(RandomSource.create());
    public double noise(double x, double y, double z) { return noise.get(x, y, z); }
}
