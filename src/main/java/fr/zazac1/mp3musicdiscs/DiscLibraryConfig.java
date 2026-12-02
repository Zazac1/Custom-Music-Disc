package fr.zazac1.mp3musicdiscs;

import com.google.gson.Gson;
import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A reusable template library and independent save-specific disc collections. */
public final class DiscLibraryConfig {
    private static final Gson JSON = new Gson();
    public int schema_version = 1;
    public long revision;
    public List<DiscDefinition> global_library = new ArrayList<>();
    public Map<String, List<DiscDefinition>> world_libraries = new LinkedHashMap<>();
    public Map<String, String> world_names = new LinkedHashMap<>();
    public String default_editor_target_id = "global";
    public String default_editor_target_name = "";
    public boolean legacy_recovery_pending;

    public static DiscLibraryConfig read(JsonElement json) {
        DiscLibraryConfig result;
        if (json.isJsonArray()) {
            result = new DiscLibraryConfig();
            for (JsonElement entry : json.getAsJsonArray())
                if (!entry.isJsonNull())
                    result.global_library.add(JSON.fromJson(entry, DiscDefinition.class));
            result.legacy_recovery_pending = !result.global_library.isEmpty();
        } else {
            result = JSON.fromJson(json, DiscLibraryConfig.class);
        }
        if (result == null) throw new IllegalArgumentException("Missing disc library");
        if (result.schema_version != 1)
            throw new IllegalArgumentException("Unsupported disc library schema");
        if (result.global_library == null) result.global_library = new ArrayList<>();
        if (result.world_libraries == null) result.world_libraries = new LinkedHashMap<>();
        if (result.world_names == null) result.world_names = new LinkedHashMap<>();
        if (result.default_editor_target_id == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(result.default_editor_target_id))
            result.default_editor_target_id = "global";
        normalize(result.global_library);
        result.world_libraries.replaceAll(
                (id, values) -> values == null ? new ArrayList<>() : values);
        result.world_libraries.values().forEach(DiscLibraryConfig::normalize);
        return result;
    }

    private static void normalize(List<DiscDefinition> values) {
        values.removeIf(java.util.Objects::isNull);
        values.forEach(DiscLibrary::normalize);
    }

    public List<DiscDefinition> library(String targetId, String name) {
        if (targetId == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(targetId) || targetId.equals("global"))
            return global_library;
        if (name != null && !fr.zazac1.mp3musicdiscs.Java8.isBlank(name)) world_names.put(targetId, name);
        return world_libraries.computeIfAbsent(targetId, key -> new ArrayList<>());
    }

    /** Existing stacks retain their IDs in the first opened world after migration. */
    public void recoverLegacy(String worldId, String name) {
        if (!legacy_recovery_pending || worldId == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(worldId)) return;
        List<DiscDefinition> world = library(worldId, name);
        for (DiscDefinition source : global_library) {
            if (world.stream().noneMatch(disc -> disc.id.equals(source.id))) {
                DiscDefinition copy = copy(source);
                copy.all_worlds = false;
                copy.library_source_id = source.id;
                world.add(copy);
            }
        }
        legacy_recovery_pending = false;
    }

    public int importable(String worldId) {
        List<DiscDefinition> world = library(worldId, null);
        return (int)
                global_library.stream().filter(source -> !containsSource(world, source)).count();
    }

    public int importLibrary(String worldId, String name) {
        if (worldId == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(worldId) || worldId.equals("global")) return 0;
        List<DiscDefinition> world = library(worldId, name);
        int added = 0;
        for (DiscDefinition source : global_library) {
            if (containsSource(world, source)) continue;
            DiscDefinition copy = worldCopy(source);
            world.add(copy);
            added++;
        }
        return added;
    }

    /** Automatic templates are added once; later world edits stay independent. */
    public boolean synchronizeAutomatic(String worldId, String name) {
        if (worldId == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(worldId) || worldId.equals("global")) return false;
        List<DiscDefinition> world = library(worldId, name);
        boolean changed =
                world.removeIf(disc ->
                        disc.automatic_copy
                                && global_library.stream()
                                        .noneMatch(source ->
                                                source.all_worlds
                                                        && source.id.equals(
                                                                disc.library_source_id)));
        for (DiscDefinition source : global_library) {
            if (!source.all_worlds || containsSource(world, source)) continue;
            DiscDefinition copy = worldCopy(source);
            copy.automatic_copy = true;
            world.add(copy);
            changed = true;
        }
        return changed;
    }

    public void synchronizeKnownWorlds() {
        for (String id : new ArrayList<>(world_libraries.keySet()))
            synchronizeAutomatic(id, world_names.get(id));
    }

    public DiscDefinition exportToLibrary(DiscDefinition disc) {
        DiscDefinition copy = copy(disc);
        copy.id = UUID.randomUUID().toString();
        copy.library_source_id = "";
        copy.automatic_copy = false;
        copy.all_worlds = false;
        global_library.add(copy);
        return copy;
    }

    /** Copies share cached files, including a conversion that finishes after an import. */
    public void updateAudioResult(DiscDefinition source) {
        if (source.source_mp3 == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(source.source_mp3)) return;
        java.util.stream.Stream.concat(
                        global_library.stream(),
                        world_libraries.values().stream().flatMap(List::stream))
                .filter(disc -> source.source_mp3.equals(disc.source_mp3))
                .forEach(disc -> {
                    disc.audio_ogg = source.audio_ogg;
                    disc.audio_status = source.audio_status;
                    disc.audio_error = source.audio_error;
                    disc.audio_hash = source.audio_hash;
                    disc.audio_size = source.audio_size;
                    disc.duration_seconds = source.duration_seconds;
                });
    }

    private static boolean containsSource(List<DiscDefinition> world, DiscDefinition source) {
        return world.stream()
                .anyMatch(disc ->
                        source.id.equals(disc.library_source_id) || source.id.equals(disc.id));
    }

    private static DiscDefinition worldCopy(DiscDefinition source) {
        DiscDefinition copy = copy(source);
        copy.id = UUID.randomUUID().toString();
        copy.all_worlds = false;
        copy.automatic_copy = false;
        copy.library_source_id = source.id;
        return copy;
    }

    private static DiscDefinition copy(DiscDefinition disc) {
        return JSON.fromJson(JSON.toJson(disc), DiscDefinition.class);
    }
}
