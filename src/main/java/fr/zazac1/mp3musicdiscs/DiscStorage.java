package fr.zazac1.mp3musicdiscs;

import com.google.gson.*;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Transactional configuration storage, with independent recovery and bounded history. */
public final class DiscStorage {
    static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int MAX_BYTES = 32 * 1024 * 1024;

    @com.github.bsideup.jabel.Desugar

    public record Loaded(DiscLibraryConfig config, boolean writable) {}

    static DiscLibraryConfig parse(String text) {
        if (text.length() > MAX_BYTES)
            throw new IllegalArgumentException("Configuration too large");
        MusicProtocol.checkDepth(text);
        JsonElement root = new JsonParser().parse(text);
        if (!root.isJsonArray()) {
            JsonObject object = root.getAsJsonObject();
            if (!object.has("schema_version")
                    || !object.has("global_library")
                    || !object.has("world_libraries"))
                throw new IllegalArgumentException("Missing library fields");
            if (!object.get("schema_version").isJsonPrimitive()
                    || !object.get("schema_version").getAsJsonPrimitive().isNumber()
                    || object.get("schema_version")
                                    .getAsBigDecimal()
                                    .compareTo(java.math.BigDecimal.ONE)
                            != 0
                    || !object.get("global_library").isJsonArray()
                    || !object.get("world_libraries").isJsonObject())
                throw new IllegalArgumentException("Unsupported library structure");
        }
        return DiscLibraryConfig.read(root);
    }

    static DiscLibraryConfig read(Path file) {
        try {
            return Files.isRegularFile(file) && Files.size(file) <= MAX_BYTES
                    ? parse(fr.zazac1.mp3musicdiscs.Java8.readString(file))
                    : null;
        } catch (Exception invalid) {
            return null;
        }
    }

    static boolean future(Path file) {
        try {
            return Files.size(file) <= MAX_BYTES
                    && new JsonParser().parse(fr.zazac1.mp3musicdiscs.Java8.readString(file))
                                    .getAsJsonObject()
                                    .get("schema_version")
                                    .getAsBigDecimal()
                                    .compareTo(java.math.BigDecimal.ONE)
                            > 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    static Path sibling(Path file, String suffix) {
        return file.resolveSibling(file.getFileName() + suffix);
    }

    static Path history(Path file) {
        return file.getParent().resolve("mp3musicdiscs-backups");
    }

    static List<Path> candidates(Path file) {
        List<Path> values = new ArrayList<>();
        for (String suffix :
                fr.zazac1.mp3musicdiscs.Java8.list(".last-known-good", ".previous", ".bak", ".tmp", ".pre-worlds.json"))
            values.add(sibling(file, suffix));
        // The original migration backup used this filename.
        values.add(file.resolveSibling("mp3musicdiscs.pre-worlds.json"));
        if (Files.isDirectory(history(file)))
            try (var files = Files.list(history(file))) {
                files.filter(p ->
                                p.getFileName().toString().matches("library-[0-9a-f-]{36}\\.json"))
                        .forEach(values::add);
            } catch (IOException ignored) {
            }
        return values;
    }

    static int count(DiscLibraryConfig value) {
        return value.global_library.size()
                + value.world_libraries.values().stream().mapToInt(List::size).sum();
    }

    public static Loaded load(Path file) {
        if (future(file)) return new Loaded(new DiscLibraryConfig(), false);
        DiscLibraryConfig current = read(file);
        if (current != null) return new Loaded(current, true);
        Path best = null;
        int score = -1;
        long newest = Long.MIN_VALUE;
        for (Path candidate : candidates(file)) {
            var value = read(candidate);
            if (value == null) continue;
            try {
                int size = count(value);
                long time = Files.getLastModifiedTime(candidate).toMillis();
                if (size > score || size == score && time > newest) {
                    best = candidate;
                    score = size;
                    newest = time;
                }
            } catch (IOException ignored) {
            }
        }
        if (best != null) {
            var recovered = read(best);
            try {
                if (Files.exists(file))
                    Files.copy(file, sibling(file, ".unreadable-" + UUID.randomUUID()));
                write(file, JSON.toJson(recovered));
                return new Loaded(recovered, true);
            } catch (IOException error) {
                return new Loaded(recovered, false);
            }
        }
        return new Loaded(new DiscLibraryConfig(), !Files.exists(file));
    }

    public static void move(Path source, Path destination) throws IOException {
        // Windows scanners can briefly deny rename even after our own stream is closed.
        // Retry only access denial, keeping the previous destination intact on failure.
        for (int attempt = 0; ; attempt++) {
            try {
                try {
                    Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (AccessDeniedException denied) {
                if (attempt == 4) throw denied;
                try {
                    Thread.sleep(10L << attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    var failure = new IOException("Interrupted while retrying configuration rename", denied);
                    failure.addSuppressed(interrupted);
                    throw failure;
                }
            }
        }
    }

    static void write(Path file, String text) throws IOException {
        Path temporary = sibling(file, ".tmp");
        Files.createDirectories(file.toAbsolutePath().getParent());
        try {
            fr.zazac1.mp3musicdiscs.Java8.writeString(temporary, text, StandardCharsets.UTF_8);
            try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            if (Files.size(temporary) > MAX_BYTES || read(temporary) == null)
                throw new IOException("Configuration verification failed");
            move(temporary, file);
        } finally {
            if (Files.isRegularFile(temporary)) Files.deleteIfExists(temporary);
        }
    }

    public static synchronized void save(Path file, DiscLibraryConfig value) throws IOException {
        String text = JSON.toJson(value);
        parse(text);
        if (future(file)) throw new IOException("Newer configuration preserved");
        var active = read(file);
        if (Files.exists(file) && active == null)
            throw new IOException("Unreadable configuration preserved");
        if (active != null) {
            Files.createDirectories(history(file));
            Files.copy(file, history(file).resolve("library-" + UUID.randomUUID() + ".json"));
            Files.copy(file, sibling(file, ".previous"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(file, sibling(file, ".bak"), StandardCopyOption.REPLACE_EXISTING);
        }
        write(file, text);
        // Recovery maintenance cannot turn a committed save into a reported failure.
        try {
            Path mirror = sibling(file, ".last-known-good");
            var old = read(mirror);
            if (old == null || count(old) <= count(value)) write(mirror, text);
            List<Path> backups =
                    candidates(file).stream()
                            .filter(p -> p.getParent().equals(history(file)))
                            .sorted(
                                    Comparator.comparingLong(p -> {
                                        try {
                                            return -Files.getLastModifiedTime(p).toMillis();
                                        } catch (IOException e) {
                                            return 0;
                                        }
                                    }))
                            .collect(java.util.stream.Collectors.toList());
            for (int i = 20; i < backups.size(); i++) Files.deleteIfExists(backups.get(i));
        } catch (IOException error) {
            Mp3MusicDiscsMod.LOGGER.warn("Recovery mirror maintenance failed", error);
        }
    }

    /**
     * Explicit, confirmed import can repair an unreadable primary; automatic saves remain blocked.
     */
    public static synchronized void importValidated(Path file, DiscLibraryConfig value)
            throws IOException {
        DiscShare.validateLibraries(value);
        if (future(file)) throw new IOException("Newer configuration preserved");
        if (!Files.exists(file) || read(file) != null) {
            save(file, value);
            return;
        }
        String text = JSON.toJson(value);
        parse(text);
        Files.copy(file, sibling(file, ".unreadable-" + UUID.randomUUID()));
        write(file, text);
        try {
            write(sibling(file, ".last-known-good"), text);
        } catch (IOException error) {
            Mp3MusicDiscsMod.LOGGER.warn("Recovery mirror maintenance failed", error);
        }
    }

    /** Merge missing IDs only; existing edits and deliberate replacements are retained. */
    public static int recover(Path file, DiscLibraryConfig target) {
        int added = 0;
        for (Path candidate : candidates(file)) {
            var backup = read(candidate);
            if (backup == null) continue;
            added += merge(target.global_library, backup.global_library);
            for (var entry : backup.world_libraries.entrySet())
                added +=
                        merge(
                                target.library(
                                        entry.getKey(), backup.world_names.get(entry.getKey())),
                                entry.getValue());
        }
        return added;
    }

    private static int merge(List<DiscDefinition> target, List<DiscDefinition> source) {
        int added = 0;
        Set<String> ids = new HashSet<>();
        target.forEach(d -> ids.add(d.id));
        for (var disc : source)
            if (ids.add(disc.id)) {
                target.add(JSON.fromJson(JSON.toJson(disc), DiscDefinition.class));
                added++;
            }
        return added;
    }

    private DiscStorage() {}
}
