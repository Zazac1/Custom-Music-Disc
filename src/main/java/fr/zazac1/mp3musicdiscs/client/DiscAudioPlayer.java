package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.JsonObject;

import fr.zazac1.mp3musicdiscs.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.LocatableSound;
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.IAudioStream;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * One native, positional Records-channel sound per jukebox; supports seeking and concurrent boxes.
 */
public final class DiscAudioPlayer {
    @com.github.bsideup.jabel.Desugar
    private record Key(String dimension, BlockPos pos) {}

    private static final class Playing {
        final String hash;
        final long start;
        final double duration;
        RuntimeSound sound;
        long attempted;

        Playing(String hash, long start, double duration) {
            this.hash = hash;
            this.start = start;
            this.duration = duration;
        }
    }

    private static final Map<Key, Playing> PLAYING = new HashMap<>();

    public static void message(JsonObject value, boolean stop) {
        var client = Minecraft.getInstance();
        Key key =
                new Key(
                        value.get("dimension").getAsString(),
                        new BlockPos(
                                value.get("x").getAsInt(),
                                value.get("y").getAsInt(),
                                value.get("z").getAsInt()));
        remove(key);
        if (stop
                || client.level == null
                || !client.level.dimension().location().toString().equals(key.dimension)) return;
        String hash = MusicProtocol.text(value, "hash", 64);
        double duration = value.get("duration").getAsDouble();
        if (!MusicProtocol.hash(hash)
                || !Double.isFinite(duration)
                || duration <= 0
                || duration > 86400
                || PLAYING.size() >= 128) return;
        PLAYING.put(key, new Playing(hash, value.get("start").getAsLong(), duration));
    }

    public static void tick(Minecraft client) {
        if (client.level == null) {
            clear();
            return;
        }
        for (var entry : new ArrayList<>(PLAYING.entrySet())) {
            var key = entry.getKey();
            var value = entry.getValue();
            long now = client.level.getGameTime();
            double elapsed = (now - value.start) / 20.0;
            if (!client.level.dimension().location().toString().equals(key.dimension)
                    || elapsed > value.duration + 0.25) {
                remove(key);
                continue;
            }
            if (value.sound != null && client.getSoundManager().isActive(value.sound)) continue;
            if (now - value.attempted < 20) continue;
            value.attempted = now;
            Path path = ClientMusicNetwork.cached(value.hash);
            if (path == null) {
                ClientMusicNetwork.requestAudio(value.hash);
                continue;
            }
            value.sound = new RuntimeSound(key.pos, value.hash, Math.max(0, now - value.start));
            client.getSoundManager().play(value.sound);
        }
    }

    public static CompletableFuture<IAudioStream> stream(ResourceLocation id) {
        String prefix = "sounds/runtime/";
        if (!id.getNamespace().equals(Mp3MusicDiscsMod.MOD_ID)
                || !id.getPath().startsWith(prefix)
                || !id.getPath().endsWith(".ogg")) return null;
        try {
            String[] parts =
                    id.getPath().substring(prefix.length(), id.getPath().length() - 4).split("/");
            if (parts.length != 2 || !MusicProtocol.hash(parts[0])) return null;
            long ticks = Long.parseLong(parts[1]);
            if (ticks < 0 || ticks > 86400L * 20) return null;
            Path path = ClientMusicNetwork.verified(parts[0]);
            if (path == null)
                return fr.zazac1.mp3musicdiscs.Java8.failedFuture(
                        new java.io.IOException("Audio is not cached"));
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return new Mp3AudioStream(path, ticks / 20.0);
                } catch (Exception error) {
                    throw new CompletionException(error);
                }
            });
        } catch (Exception invalid) {
            return null;
        }
    }

    private static void remove(Key key) {
        var old = PLAYING.remove(key);
        if (old != null && old.sound != null)
            Minecraft.getInstance().getSoundManager().stop(old.sound);
    }

    public static void clear() {
        for (var key : new ArrayList<>(PLAYING.keySet())) remove(key);
    }

    public static int debugActiveCount() {
        return (int)
                PLAYING.values().stream()
                        .filter(p ->
                                p.sound != null
                                        && Minecraft.getInstance()
                                                .getSoundManager()
                                                .isActive(p.sound))
                        .count();
    }

    public static List<String> debugPositions() {
        return PLAYING.keySet().stream().map(k -> k.pos.toString()).collect(java.util.stream.Collectors.toList());
    }

    private static final class RuntimeSound extends LocatableSound {
        private final SoundEventAccessor soundEvent;
        RuntimeSound(BlockPos pos, String hash, long ticks) {
            super(
                    new ResourceLocation(
                            Mp3MusicDiscsMod.MOD_ID, "runtime/" + hash + "/" + ticks),
                    SoundCategory.RECORDS);
            x = pos.getX() + 0.5;
            y = pos.getY() + 0.5;
            z = pos.getZ() + 0.5;
            volume = 4;
            pitch = 1;
            attenuation = ISound.AttenuationType.LINEAR;
            sound =
                    new Sound(
                            location.toString(),
                            1.0F,
                            1.0F,
                            1,
                            Sound.Type.FILE,
                            true,
                            false,
                            16);
            soundEvent = new SoundEventAccessor(location, null);
            soundEvent.addSound(sound);
        }

        @Override
        public SoundEventAccessor resolve(SoundHandler manager) {
            return soundEvent;
        }

        public boolean canStartSilent() {
            return true;
        }
    }

    private DiscAudioPlayer() {}
}
