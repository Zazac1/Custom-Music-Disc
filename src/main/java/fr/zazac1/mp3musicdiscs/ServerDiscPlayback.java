package fr.zazac1.mp3musicdiscs;

import net.minecraft.util.math.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.tileentity.JukeboxTileEntity;

import java.util.*;

/** Mirrors actual jukebox state, including hoppers, destruction, duration and late listeners. */
public final class ServerDiscPlayback {
    @com.github.bsideup.jabel.Desugar
    private record Key(ServerWorld level, BlockPos pos) {}

    private static final class Playing {
        final String disc, hash;
        final double duration;
        final long start;
        long nativeTicks;
        final Set<UUID> listeners = new HashSet<>();

        Playing(DiscDefinition d, long now, long elapsed) {
            disc = d.id;
            hash = d.audio_hash;
            duration = d.duration_seconds;
            start = now - elapsed;
            nativeTicks = elapsed;
        }
    }

    private static final Map<Key, Playing> PLAYING = new HashMap<>();

    public static void changed(ServerWorld level, BlockPos pos, JukeboxTileEntity box) {
        stop(new Key(level, pos.immutable()));
        observe(level, pos, box);
    }

    public static void observe(ServerWorld level, BlockPos pos, JukeboxTileEntity box) {
        Key key = new Key(level, pos.immutable());
        String id = DiscStacks.id(box.getRecord());
        if (fr.zazac1.mp3musicdiscs.Java8.isBlank(id) || !((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$isPlaying()) {
            stop(key);
            return;
        }
        var disc = DiscLibrary.get().stream().filter(d -> d.id.equals(id)).findFirst().orElse(null);
        if (disc == null
                || !disc.isPlayable()
                || !MusicProtocol.hash(disc.audio_hash)
                || disc.duration_seconds <= 0) return;
        long elapsed = elapsed(box);
        Playing existing = PLAYING.get(key);
        if (existing != null
                && (!existing.hash.equals(disc.audio_hash)
                        || !existing.disc.equals(id)
                        || elapsed < existing.nativeTicks)) {
            stop(key);
            existing = null;
        }
        if (existing == null) PLAYING.put(key, new Playing(disc, level.getGameTime(), elapsed));
        else existing.nativeTicks = elapsed;
    }

    private static long elapsed(JukeboxTileEntity box) {
        var access=(fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box;
        return Math.max(0,access.custommusicdisc$ticks()-access.custommusicdisc$start());
    }
    public static void tick(MinecraftServer server) {
        for (var entry : new ArrayList<>(PLAYING.entrySet())) {
            Key key = entry.getKey();
            Playing playing = entry.getValue();
            if (!key.level.hasChunkAt(key.pos)
                    || !(key.level.getBlockEntity(key.pos) instanceof JukeboxTileEntity box)
                    || !DiscStacks.id(box.getRecord()).equals(playing.disc)
                    || !((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$isPlaying()) {
                stop(key);
                continue;
            }
            long elapsed = key.level.getGameTime() - playing.start;
            if (elapsed >= Math.ceil(playing.duration * 20) + 2) {
                ((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$setPlaying(false);
                key.level.levelEvent(1010,key.pos,0);
                stop(key);
                continue;
            }
            if (key.level.getGameTime() % 10 != 0) continue;
            for (var player : server.getPlayerList().getPlayers()) {
                boolean near =
                        player.level == key.level
                                && player.distanceToSqr(
                                                key.pos.getX() + 0.5,
                                                key.pos.getY() + 0.5,
                                                key.pos.getZ() + 0.5)
                                        <= 80 * 80;
                if (near
                        && MusicServerNetwork.supported(player)
                        && playing.listeners.add(player.getUUID()))
                    MusicServerNetwork.send(
                            player,
                            MusicProtocol.message(
                                    "play",
                                    "dimension",
                                    key.level.dimension().location().toString(),
                                    "x",
                                    key.pos.getX(),
                                    "y",
                                    key.pos.getY(),
                                    "z",
                                    key.pos.getZ(),
                                    "hash",
                                    playing.hash,
                                    "start",
                                    playing.start,
                                    "duration",
                                    playing.duration));
                else if (!near && playing.listeners.remove(player.getUUID()))
                    MusicServerNetwork.send(
                            player,
                            MusicProtocol.message(
                                    "stop",
                                    "dimension",
                                    key.level.dimension().location().toString(),
                                    "x",
                                    key.pos.getX(),
                                    "y",
                                    key.pos.getY(),
                                    "z",
                                    key.pos.getZ()));
            }
            playing.listeners.retainAll(
                    server.getPlayerList().getPlayers().stream().map(p -> p.getUUID()).collect(java.util.stream.Collectors.toList()));
        }
    }

    private static void stop(Key key) {
        Playing playing = PLAYING.remove(key);
        if (playing == null) return;
        var server = key.level.getServer();
        for (var player : server.getPlayerList().getPlayers())
            if (playing.listeners.contains(player.getUUID()))
                MusicServerNetwork.send(
                        player,
                        MusicProtocol.message(
                                "stop",
                                "dimension",
                                key.level.dimension().location().toString(),
                                "x",
                                key.pos.getX(),
                                "y",
                                key.pos.getY(),
                                "z",
                                key.pos.getZ()));
    }

    public static void disconnected(UUID id) {
        PLAYING.values().forEach(p -> p.listeners.remove(id));
    }

    public static void clear() {
        PLAYING.clear();
    }

    private ServerDiscPlayback() {}
}
