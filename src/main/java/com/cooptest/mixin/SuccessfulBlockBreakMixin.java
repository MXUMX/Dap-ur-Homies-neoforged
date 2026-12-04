package com.cooptest.mixin;

import com.cooptest.platform.PlayerBlockBreakEvents;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerPlayerGameMode.class)
public abstract class SuccessfulBlockBreakMixin {
    @Shadow protected ServerLevel level;
    @Shadow @Final protected ServerPlayer player;

    @WrapMethod(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z")
    private boolean coop$afterSuccessfulBreak(BlockPos pos, Operation<Boolean> original) {
        var world = level;
        var state = world.getBlockState(pos);
        var entity = world.getBlockEntity(pos);
        boolean result = original.call(pos);
        // Both loaders reach this point after their cancellation hooks and the actual removal.
        if (result && !state.isAir() && world.getBlockState(pos) != state) {
            for (var listener : PlayerBlockBreakEvents.AFTER.listeners()) listener.afterBlockBreak(world, player, pos, state, entity);
        }
        return result;
    }
}
