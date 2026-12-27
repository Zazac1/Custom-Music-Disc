package fr.zazac1.mp3musicdiscs;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JSON-serializable, player-authored disc data. Servers synchronize public metadata and audio by
 * hash.
 */
public final class DiscDefinition {
    public String id = UUID.randomUUID().toString();
    public String name = "Untitled Disc";
    public String description = "A custom music disc";
    /** Legacy JSON key for the original MP3 or Vorbis file. */
    public String source_mp3 = "";

    /** Optional cached Ogg Vorbis file; native playback also supports the bundled MP3 decoder. */
    public String audio_ogg = "";

    public String audio_status = "not_converted";
    public String audio_error = "";
    public String audio_hash = "";
    public long audio_size;
    public double duration_seconds;
    public Appearance appearance = new Appearance();
    public List<LootPlacement> loot = new ArrayList<>();
    public boolean all_worlds;
    public String library_source_id = "";
    public boolean automatic_copy;

    public boolean isPlayable() {
        return source_mp3 != null
                && !fr.zazac1.mp3musicdiscs.Java8.isBlank(source_mp3)
                && ("ready".equals(audio_status) || "mp3_fallback".equals(audio_status));
    }

    public static final class Appearance {
        /** Opaque ARGB or zero for transparency; null means the original Minecraft disc. */
        public int[] pixels;

        public int disc_color = 0xFF42505B;
        public int label_color = 0xFFE7D2A0;
        public int zone_color = 0xFF65B8B0;
        public String pattern = "rings";
        public boolean overlay = true;
    }

    public static final class LootPlacement {
        public String table = "";
        public boolean enabled = true;
        public int weight = 1;
        /** Percent rolled after weighted selection. Missing values use the same default. */
        public int chance_percent = 10;

        public boolean validChance() {
            return chance_percent >= 0 && chance_percent <= 100;
        }

        public int min_count = 1;
        public int max_count = 1;
    }
}
