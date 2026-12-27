package fr.zazac1.mp3musicdiscs;

import java.nio.file.Path;
import java.util.List;

@com.github.bsideup.jabel.Desugar

public record MusicCatalog(
        String worldId,
        String worldName,
        long revision,
        boolean canManage,
        List<Entry> discs,
        List<String> lootTables) {
    public boolean fitsProtocol() {
        return discs.size() <= 1024 && lootTables.size() <= 20000 && MusicProtocol.JSON
                        .toJson(this)
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8)
                        .length
                <= MusicProtocol.MAX_DOCUMENT;
    }

    @com.github.bsideup.jabel.Desugar

    public record Entry(
            String id,
            String name,
            String description,
            DiscDefinition.Appearance appearance,
            List<DiscDefinition.LootPlacement> loot,
            String audioHash,
            long audioSize,
            double duration,
            String status) {
        public static Entry of(DiscDefinition d) {
            return new Entry(
                    d.id,
                    d.name,
                    d.description,
                    d.appearance,
                    d.loot,
                    d.audio_hash,
                    d.audio_size,
                    d.duration_seconds,
                    d.audio_status);
        }

        public DiscDefinition view(Path cache) {
            var d = new DiscDefinition();
            d.id = id;
            d.name = name;
            d.description = description;
            d.appearance = appearance;
            d.loot = loot;
            d.audio_hash = audioHash;
            d.audio_size = audioSize;
            d.duration_seconds = duration;
            d.audio_status = status;
            d.source_mp3 =
                    MusicProtocol.hash(audioHash)
                            ? VorbisReader.cached(cache, audioHash).toString()
                            : "";
            return DiscLibrary.normalize(d);
        }
    }
}
