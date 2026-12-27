package fr.zazac1.mp3musicdiscs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One deterministic calculation for the preview and commit, including server-side imports. */
public final class ShareImport {
    public enum Mode { MERGE, KEEP_BOTH, REPLACE }

    @com.github.bsideup.jabel.Desugar
    public record Preview(DiscLibraryConfig result, int added, int duplicates, List<String> conflicts) {}

    private final Mode mode;
    private final List<String> conflicts = new ArrayList<>();
    private final Map<String, String> remapped = new HashMap<>();
    private int added, duplicates;

    private ShareImport(Mode mode) {
        this.mode = Objects.requireNonNull(mode);
    }

    /** A null world means local libraries. Remote shares always target just the active world. */
    public static Preview plan(DiscLibraryConfig current, DiscLibraryConfig source,
            boolean includeGlobal, String world, Mode mode) throws IOException {
        var next = DiscShare.copy(current);
        var input = DiscShare.copy(source);
        var merge = new ShareImport(mode);
        if (world != null) {
            var selected = DiscShare.serverLibrary(input, world);
            for (var disc : selected) {
                disc.all_worlds = false;
                disc.library_source_id = "";
                disc.automatic_copy = false;
            }
            merge.apply(world, next.library(world, null), selected, true);
        } else {
            if (includeGlobal) merge.apply("global", next.global_library, input.global_library, false);
            for (var entry : input.world_libraries.entrySet()) {
                String id = entry.getKey();
                if (fr.zazac1.mp3musicdiscs.Java8.isBlank(id) || "global".equals(id)) throw new IOException("Invalid world ID");
                for (var disc : entry.getValue())
                    disc.library_source_id = merge.remapped.getOrDefault(disc.library_source_id, disc.library_source_id);
                String title = next.world_names.getOrDefault(id, input.world_names.get(id));
                merge.apply(id, next.library(id, title), entry.getValue(), false);
            }
        }
        DiscShare.validateLibraries(next);
        return new Preview(next, merge.added, merge.duplicates, fr.zazac1.mp3musicdiscs.Java8.listCopy(merge.conflicts));
    }

    private void apply(String library, List<DiscDefinition> local, List<DiscDefinition> incoming, boolean remote) {
        Map<String, DiscDefinition> existing = new HashMap<>();
        for (var disc : local) existing.put(disc.id, disc);
        if (mode == Mode.REPLACE) local.clear();
        Set<String> reserved = new HashSet<>();
        for (var disc : incoming) reserved.add(disc.id);
        for (var disc : incoming) {
            String original = disc.id;
            var prior = existing.get(original);
            if (prior != null) {
                if (mode != Mode.REPLACE) repairMissing(prior, disc);
                String key = content(disc, remote);
                if (key.equals(content(prior, remote))) {
                    duplicates++;
                    if (mode != Mode.REPLACE) continue;
                } else {
                    // Stable copy IDs make repeated imports idempotent even after relocation.
                    String prefix = library + "/" + original + "/" + key + "/";
                    String copy;
                    int attempt = 0;
                    do {
                        copy = UUID.nameUUIDFromBytes((prefix + attempt++).getBytes(StandardCharsets.UTF_8)).toString();
                    } while (reserved.contains(copy) || existing.containsKey(copy)
                            && !content(existing.get(copy), remote).equals(key));
                    if (mode != Mode.REPLACE && existing.containsKey(copy)) {
                        if ("global".equals(library)) remapped.put(original, copy);
                        repairMissing(existing.get(copy), disc);
                        duplicates++;
                        continue;
                    }
                    conflicts.add(library + " / " + original);
                    if (mode == Mode.MERGE) continue;
                    if (mode == Mode.KEEP_BOTH) {
                        if ("global".equals(library)) remapped.put(original, copy);
                        disc.id = copy;
                    }
                }
            }
            local.add(disc);
            existing.put(disc.id, disc);
            added++;
        }
    }

    /** A copied instance can have the correct IDs and hashes but point to the author's computer. */
    private static void repairMissing(DiscDefinition local, DiscDefinition installed) {
        if (!MusicProtocol.hash(installed.audio_hash) || !installed.audio_hash.equals(local.audio_hash)
                || !java.nio.file.Paths.get(installed.source_mp3).isAbsolute()) return;
        try {
            if (local.isPlayable() && java.nio.file.Files.isRegularFile(java.nio.file.Paths.get(local.source_mp3))) return;
        } catch (java.nio.file.InvalidPathException ignored) {
            // Paths from a different operating system can be invalid here.
        }
        local.source_mp3 = installed.source_mp3;
        local.audio_ogg = "";
        local.audio_status = installed.audio_status;
        local.audio_size = installed.audio_size;
        local.duration_seconds = installed.duration_seconds;
        local.audio_error = "";
    }

    private static String content(DiscDefinition disc, boolean remote) {
        var json = MusicProtocol.JSON.toJsonTree(disc).getAsJsonObject();
        for (String field : new String[]{"id", "source_mp3", "audio_ogg", "audio_status", "audio_error",
                "audio_size", "duration_seconds"}) json.remove(field);
        if (remote) {
            json.remove("automatic_copy");
            json.remove("all_worlds");
            json.remove("library_source_id");
        }
        return json.toString();
    }
}
