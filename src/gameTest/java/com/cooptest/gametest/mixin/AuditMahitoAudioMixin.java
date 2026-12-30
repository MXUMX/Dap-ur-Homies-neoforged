package com.cooptest.gametest.mixin;

import com.cooptest.gametest.MahitoInputAudit;
import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundBufferLibrary.class)
abstract class AuditMahitoAudioMixin {
    @Inject(method = "getCompleteBuffer", at = @At("RETURN"))
    private void decoded(Identifier resource, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> callback) {
        if (com.cooptest.gametest.PactInputAudit.enabled() && resource.getNamespace().equals("testcoop") && resource.getPath().equals("sounds/true_friendship.ogg")) {
            callback.getReturnValue().whenComplete((buffer, failure) -> com.cooptest.gametest.PactInputAudit.audio(resource, buffer != null && failure == null, failure));
        }
        if (MahitoInputAudit.enabled() && resource.getNamespace().equals("testcoop") && resource.getPath().equals("sounds/mahito.ogg")) {
            callback.getReturnValue().whenComplete((buffer, failure) -> MahitoInputAudit.audioLoaded(resource, buffer != null && failure == null, failure));
        }
    }
}
