package com.cooptest.platform;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

public final class NoiseSampler {
    private final ImprovedNoise noise = new ImprovedNoise(RandomSource.create());
    public double noise(double x, double y, double z) { return noise.noise(x, y, z); }
}
