package com.cooptest.gametest.mixin;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundRemoveEntitiesPacket.class)
public interface AuditRemovedEntitiesAccessor {
    @Accessor("entityIds")
    IntList coopmovesAudit$entityIds();
}
