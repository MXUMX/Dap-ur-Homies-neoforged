package com.cooptest.mixin;

import com.cooptest.MahitoCraftingHandler;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CraftingMenu.class)
public abstract class CraftingScreenMixin extends AbstractCraftingMenu {
    @Shadow @Final private Player player;

    protected CraftingScreenMixin(MenuType<?> type, int id, int width, int height) {
        super(type, id, width, height);
    }

    @Inject(method = "slotsChanged(Lnet/minecraft/world/Container;)V", at = @At("TAIL"))
    private void customRecipeResult(Container changed, CallbackInfo ci) {
        if (!MahitoCraftingHandler.isValidMahitoRecipe(craftSlots)) return;
        var result = MahitoCraftingHandler.createResult();
        resultSlots.setItem(0, result);
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            setRemoteSlot(0, result);
            serverPlayer.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(
                    containerId, incrementStateId(), 0, result));
        }
    }
}
