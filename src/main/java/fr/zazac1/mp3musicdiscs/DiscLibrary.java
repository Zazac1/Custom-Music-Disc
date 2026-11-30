package fr.zazac1.mp3musicdiscs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** One readable config file is managed exclusively by the GUI. */
public final class DiscLibrary {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Storage {
        static final Path FILE =
                FabricLoader.getInstance().getConfigDir().resolve("mp3musicdiscs.json");
        static final Path AUDIO_DIRECTORY =
                FabricLoader.getInstance().getConfigDir().resolve("mp3musicdiscs").resolve("audio");
    }

    private static DiscLibraryConfig config;
    private static boolean readable = true;

    private DiscLibrary() {}

    public static synchronized DiscLibraryConfig config() {
        if (config == null) config = load();
        return config;
    }

    /** Runtime access always uses the running world, never the editor's selected target. */
    public static List<DiscDefinition> get() {
        String id = WorldDiscAssignments.activeWorldId();
        return id.isBlank()
                ? List.of()
                : config().library(id, WorldDiscAssignments.activeWorldName());
    }

    /**
     * Existing stacks can still resolve their cached audio after a template is copied to a save.
     */
    public static DiscDefinition find(String id) {
        DiscDefinition active =
                get().stream().filter(disc -> disc.id.equals(id)).findFirst().orElse(null);
        if (active != null) return active;
        return java.util.stream.Stream.concat(
                        config().global_library.stream(),
                        config().world_libraries.values().stream().flatMap(List::stream))
                .filter(disc -> disc.id.equals(id))
                .findFirst()
                .orElse(null);
    }

    public static synchronized boolean save() {
        config();
        if (!readable) return false;
        try {
            Files.createDirectories(Storage.FILE.getParent());
            Path temporary = Storage.FILE.resolveSibling("mp3musicdiscs.json.tmp");
            Files.writeString(temporary, GSON.toJson(config));
            try {
                Files.move(
                        temporary,
                        Storage.FILE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(
                        temporary, Storage.FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException error) {
            Mp3MusicDiscsMod.LOGGER.error("Could not save music disc library", error);
            return false;
        }
    }

    /** A failed disk write must also undo a multi-world GUI operation in memory. */
    public static synchronized boolean change(
            java.util.function.Consumer<DiscLibraryConfig> action) {
        var snapshot = GSON.toJsonTree(config());
        try {
            action.accept(config);
            if (save()) return true;
        } catch (RuntimeException error) {
            config = DiscLibraryConfig.read(snapshot);
            throw error;
        }
        config = DiscLibraryConfig.read(snapshot);
        return false;
    }

    public static synchronized void audioCompleted(DiscDefinition source) {
        config().updateAudioResult(source);
        save();
    }

    public static Path audioDirectory() {
        try {
            Files.createDirectories(Storage.AUDIO_DIRECTORY);
        } catch (IOException error) {
            Mp3MusicDiscsMod.LOGGER.error("Could not create music disc audio cache", error);
        }
        return Storage.AUDIO_DIRECTORY;
    }

    private static DiscLibraryConfig load() {
        if (!Files.exists(Storage.FILE)) return new DiscLibraryConfig();
        try {
            com.google.gson.JsonElement json =
                    com.google.gson.JsonParser.parseString(Files.readString(Storage.FILE));
            // Preserve the original legacy file before the first schema upgrade.
            if (json.isJsonArray()) {
                Path backup = Storage.FILE.resolveSibling("mp3musicdiscs.pre-worlds.json");
                if (!Files.exists(backup)) Files.copy(Storage.FILE, backup);
            }
            return DiscLibraryConfig.read(json);
        } catch (Exception error) {
            readable = false;
            Mp3MusicDiscsMod.LOGGER.error(
                    "Could not read music disc library; preserving the original file", error);
            return new DiscLibraryConfig();
        }
    }

    public static DiscDefinition normalize(DiscDefinition disc) {
        if (disc.id == null || disc.id.isBlank()) disc.id = java.util.UUID.randomUUID().toString();
        if (disc.library_source_id == null) disc.library_source_id = "";
        if (disc.name == null) disc.name = "Untitled Disc";
        if (disc.description == null) disc.description = "";
        if (disc.source_mp3 == null) disc.source_mp3 = "";
        if (disc.audio_ogg == null) disc.audio_ogg = "";
        if (disc.audio_status == null) disc.audio_status = "not_converted";
        if (disc.audio_error == null) disc.audio_error = "";
        if (disc.appearance == null) disc.appearance = new DiscDefinition.Appearance();
        if (disc.appearance.pattern == null) disc.appearance.pattern = "rings";
        DiscPixels.normalize(disc.appearance);
        if (disc.loot == null) disc.loot = new ArrayList<>();
        return disc;
    }
}
