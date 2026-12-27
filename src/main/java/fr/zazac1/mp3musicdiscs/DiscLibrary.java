package fr.zazac1.mp3musicdiscs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.ModList;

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
                FMLPaths.CONFIGDIR.get().resolve("mp3musicdiscs.json");
        static final Path AUDIO_DIRECTORY =
                FMLPaths.CONFIGDIR.get().resolve("mp3musicdiscs").resolve("audio");
    }

    private static DiscLibraryConfig config;
    private static boolean readable = true;

    public interface RemoteView {
        boolean editing();

        boolean connected();

        DiscLibraryConfig config();

        List<DiscDefinition> discs();

        boolean save();

        void restore(DiscLibraryConfig value);
    }

    private static RemoteView remote;

    public static void remoteView(RemoteView value) {
        remote = value;
    }

    public static boolean remoteEditing() {
        return remote != null && remote.editing();
    }

    private DiscLibrary() {}

    public static synchronized DiscLibraryConfig config() {
        if (remoteEditing()) return remote.config();
        if (config == null) config = load();
        return config;
    }

    /** Runtime access always uses the running world, never the editor's selected target. */
    public static List<DiscDefinition> get() {
        String id = WorldDiscAssignments.activeWorldId();
        return fr.zazac1.mp3musicdiscs.Java8.isBlank(id)
                ? remote != null && remote.connected() ? remote.discs() : fr.zazac1.mp3musicdiscs.Java8.list()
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
        if (remoteEditing()) return remote.save();
        config();
        if (!readable) return false;
        long previousRevision = config.revision;
        try {
            config.revision++;
            DiscStorage.save(Storage.FILE, config);
            MusicServerNetwork.librarySaved();
            return true;
        } catch (IOException | RuntimeException error) {
            config.revision = previousRevision;
            Mp3MusicDiscsMod.LOGGER.error("Could not save music disc library", error);
            return false;
        }
    }

    /** A failed disk write must also undo a multi-world GUI operation in memory. */
    public static synchronized boolean change(
            java.util.function.Consumer<DiscLibraryConfig> action) {
        var snapshot = GSON.toJsonTree(config());
        try {
            action.accept(config());
            if (save()) return true;
        } catch (RuntimeException error) {
            if (remoteEditing()) remote.restore(DiscLibraryConfig.read(snapshot));
            else config = DiscLibraryConfig.read(snapshot);
            throw error;
        }
        if (remoteEditing()) remote.restore(DiscLibraryConfig.read(snapshot));
        else config = DiscLibraryConfig.read(snapshot);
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
        // Preserve the historical flat-list migration before touching the active file.
        try {
            if (Files.isRegularFile(Storage.FILE)
                    && Files.size(Storage.FILE) <= DiscStorage.MAX_BYTES
                    && new com.google.gson.JsonParser().parse(fr.zazac1.mp3musicdiscs.Java8.readString(Storage.FILE))
                            .isJsonArray()) {
                Path backup = Storage.FILE.resolveSibling("mp3musicdiscs.pre-worlds.json");
                if (!Files.exists(backup)) Files.copy(Storage.FILE, backup);
            }
        } catch (Exception ignored) {
        }
        var loaded = DiscStorage.load(Storage.FILE);
        readable = loaded.writable();
        return loaded.config();
    }

    public static synchronized boolean importIfCurrent(DiscLibraryConfig imported, long revision, boolean confirmedReplace) {
        return !remoteEditing() && config().revision == revision && (readable || confirmedReplace)
                && importConfiguration(imported);
    }

    /** Only a confirmed, validated full backup may unblock an unreadable local configuration. */
    public static synchronized boolean importConfiguration(DiscLibraryConfig imported) {
        if (remoteEditing()) return false;
        var replacement = DiscShare.copy(imported);
        replacement.revision = config().revision + 1;
        try {
            DiscStorage.importValidated(Storage.FILE, replacement);
            config = replacement;
            readable = true;
            MusicServerNetwork.librarySaved();
            return true;
        } catch (IOException | RuntimeException error) {
            Mp3MusicDiscsMod.LOGGER.error("Could not restore music disc backup", error);
            return false;
        }
    }

    public static synchronized int recoverMissing() {
        if (remoteEditing()) return 0;
        final int[] added = {0};
        return change(value -> added[0] = DiscStorage.recover(Storage.FILE, value)) ? added[0] : -1;
    }

    public static DiscDefinition normalize(DiscDefinition disc) {
        if (disc.id == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(disc.id)) disc.id = java.util.UUID.randomUUID().toString();
        if (disc.library_source_id == null) disc.library_source_id = "";
        if (disc.name == null) disc.name = "Untitled Disc";
        if (disc.description == null) disc.description = "";
        if (disc.source_mp3 == null) disc.source_mp3 = "";
        if (disc.audio_ogg == null) disc.audio_ogg = "";
        if (disc.audio_status == null) disc.audio_status = "not_converted";
        if (disc.audio_error == null) disc.audio_error = "";
        if (disc.audio_hash == null) disc.audio_hash = "";
        if (disc.appearance == null) disc.appearance = new DiscDefinition.Appearance();
        if (disc.appearance.pattern == null) disc.appearance.pattern = "rings";
        DiscPixels.normalize(disc.appearance);
        if (disc.loot == null) disc.loot = new ArrayList<>();
        else disc.loot = new ArrayList<>(disc.loot);
        disc.loot.removeIf(java.util.Objects::isNull);
        disc.loot.forEach(placement -> {
            if (placement.table == null) placement.table = "";
        });
        return disc;
    }
}
