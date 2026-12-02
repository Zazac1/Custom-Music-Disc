package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.client.DiscAudioPlayer;

import net.minecraft.client.audio.IAudioStream;
import net.minecraft.client.audio.AudioStreamManager;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

@Mixin(value = AudioStreamManager.class)
public abstract class Mp3StreamMixin {
    @Inject(method = "getStream", at = @At("HEAD"), cancellable = true)
    private void custommusicdisc$stream(
            ResourceLocation id,
            boolean looping,
            CallbackInfoReturnable<CompletableFuture<IAudioStream>> ci) {
        var stream = DiscAudioPlayer.stream(id);
        if (stream != null) ci.setReturnValue(stream);
    }
}
