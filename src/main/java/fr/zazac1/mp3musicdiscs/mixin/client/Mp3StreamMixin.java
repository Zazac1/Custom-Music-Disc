package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.client.DiscAudioPlayer;

import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

@Mixin(value = SoundBufferLibrary.class, remap = false)
public abstract class Mp3StreamMixin {
    @Inject(remap = false, method = "getStream", at = @At("HEAD"), cancellable = true)
    private void custommusicdisc$stream(
            ResourceLocation id,
            boolean looping,
            CallbackInfoReturnable<CompletableFuture<AudioStream>> ci) {
        var stream = DiscAudioPlayer.stream(id);
        if (stream != null) ci.setReturnValue(stream);
    }
}
