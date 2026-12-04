package com.cooptest.platform;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public interface SimpleSynchronousResourceReloadListener extends ResourceManagerReloadListener {
   Identifier getFabricId();
}
