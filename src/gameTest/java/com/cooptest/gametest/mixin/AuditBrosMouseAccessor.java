package com.cooptest.gametest.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface AuditBrosMouseAccessor {
    @Accessor("accumulatedDX") void coopmoves$setAccumulatedDX(double value);
    @Invoker("turnPlayer") void coopmoves$turnPlayer(double delta);
}
