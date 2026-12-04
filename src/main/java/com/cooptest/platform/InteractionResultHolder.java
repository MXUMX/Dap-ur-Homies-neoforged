package com.cooptest.platform;

import net.minecraft.world.InteractionResult;

public record InteractionResultHolder<T>(InteractionResult result, T value) {
    public static <T> InteractionResultHolder<T> pass(T value) {
        return new InteractionResultHolder<>(InteractionResult.PASS, value);
    }

    public static <T> InteractionResultHolder<T> fail(T value) {
        return new InteractionResultHolder<>(InteractionResult.FAIL, value);
    }

    public InteractionResult getResult() {
        return result;
    }
}
