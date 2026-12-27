package fr.zazac1.mp3musicdiscs;

import com.google.gson.*;

import net.fabricmc.loader.api.FabricLoader;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Portable, self-describing configuration and audio. Untrusted archive paths are never extracted.
 */
public final class DiscShare {
    public static final long MAX_BUNDLE = 1024L * 1024L *
            Math.max(1L, Math.min(65536L, Long.getLong("custommusicdisc.shareMiB", 2048L)));

    public static final class Progress {
        private final long limit;
        public volatile long done, total;

        public Progress() { this(MAX_BUNDLE); }

        public Progress(long limit) {
            if (limit < 1) throw new IllegalArgumentException("Invalid share limit");
            this.limit = Math.min(MAX_BUNDLE, limit);
        }

        void checkSize(long size) throws LimitException {
            if (size < 0 || size > limit) throw new LimitException(size, limit);
        }

        public volatile boolean cancelled;
        public volatile boolean committing;

        public synchronized void cancel() {
            if (!committing) cancelled = true;
        }

        public synchronized void commit() throws InterruptedIOException {
            check();
            committing = true;
        }

        public void check() throws InterruptedIOException {
            if (cancelled || Thread.currentThread().isInterrupted())
                throw new InterruptedIOException("Share cancelled");
        }
    }

    static void space(Path folder, long bytes) throws IOException {
        if (Files.getFileStore(folder).getUsableSpace() < bytes)
            throw new IOException("Not enough disk space. Required bytes: " + bytes);
    }

    public static final class LimitException extends IOException {
        LimitException(long size, long limit) {
            super("Share size " + size + " bytes exceeds " + limit / 1048576 + " MiB");
        }
    }

    static void checkSize(long size) throws IOException {
        new Progress().checkSize(size);
    }

    private static void transfer(InputStream input, OutputStream output, long size, Progress progress)
            throws IOException {
        byte[] buffer = new byte[65536];
        long count = 0;
        for (int n; (n = input.read(buffer)) != -1;) {
            progress.check();
            count += n;
            if (count > size) throw new IOException("Entry exceeds declared size");
            output.write(buffer, 0, n);
            progress.done += n;
        }
        if (count != size) throw new EOFException("Incomplete archive entry");
    }

    private static void clean(Path folder) throws IOException {
        try (var files = Files.newDirectoryStream(folder)) {
            for (Path file : files) Files.deleteIfExists(file);
        }
        Files.deleteIfExists(folder);
    }

    public record Prepared(DiscLibraryConfig config, Map<String, Path> audio, Path staging,
            boolean includeGlobal, String digest) implements AutoCloseable {
        public int count() {
            return discs(config).size();
        }

        public void close() throws IOException {
            if (Files.exists(staging)) clean(staging);
        }

        public DiscLibraryConfig install(Path folder) throws IOException {
            return install(folder, new Progress());
        }

        /** Immutable, content-addressed audio keeps configuration backups playable. */
        public DiscLibraryConfig install(Path folder, Progress progress) throws IOException {
            try (Prepared ignored = this) {
                Files.createDirectories(folder);
                progress.done = 0;
                long bytes = 0;
                for (Path path : audio.values()) bytes += Files.size(path);
                progress.total = bytes;
                for (var entry : audio.entrySet()) {
                    progress.check();
                    Path source = entry.getValue();
                    Path file = folder.resolve(source.getFileName());
                    long size = Files.size(source);
                    if (Files.isRegularFile(file) && MusicProtocol.digest(file).equals(entry.getKey())) {
                        progress.done += size;
                        continue;
                    }
                    space(folder, size);
                    Path temporary = Files.createTempFile(folder, "share-", ".part");
                    try {
                        try (var in = Files.newInputStream(source); var out = Files.newOutputStream(temporary)) {
                            transfer(in, out, size, progress);
                        }
                        if (!MusicProtocol.digest(temporary).equals(entry.getKey()))
                            throw new IOException("Audio checksum mismatch");
                        progress.check();
                        DiscStorage.move(temporary, file);
                    } finally {
                        Files.deleteIfExists(temporary);
                    }
                }
                var copy = DiscShare.copy(config);
                for (var disc : discs(copy)) {
                    Path source = audio.get(disc.audio_hash);
                    if (source != null) {
                        disc.source_mp3 = folder.resolve(source.getFileName()).toAbsolutePath().toString();
                        disc.audio_status = disc.source_mp3.endsWith(".ogg") ? "ready" : "mp3_fallback";
                    } else clearAudio(disc);
                    disc.audio_ogg = "";
                    disc.audio_error = "";
                }
                progress.check();
                return copy;
            }
        }
    }

    private static void clearAudio(DiscDefinition disc) {
        disc.source_mp3 = "";
        disc.audio_status = "not_converted";
        disc.audio_hash = "";
        disc.audio_size = 0;
        disc.duration_seconds = 0;
    }

    static List<DiscDefinition> discs(DiscLibraryConfig config) {
        var all = new ArrayList<>(config.global_library);
        config.world_libraries.values().forEach(all::addAll);
        return all;
    }

    public static DiscLibraryConfig copy(DiscLibraryConfig value) {
        return DiscStorage.parse(DiscStorage.JSON.toJson(value));
    }

    public static final class AmbiguousLibraryException extends IOException {
        public AmbiguousLibraryException() {
            super(
                    "This archive contains several worlds without a Global Library or a matching"
                            + " server world.");
        }
    }

    public static List<DiscDefinition> serverLibrary(DiscLibraryConfig config, String world)
            throws AmbiguousLibraryException {
        if (!config.global_library.isEmpty() || config.world_libraries.isEmpty())
            return config.global_library;
        if (config.world_libraries.containsKey(world)) return config.world_libraries.get(world);
        if (config.world_libraries.size() == 1)
            return config.world_libraries.values().iterator().next();
        throw new AmbiguousLibraryException();
    }

    public static DiscLibraryConfig oneLibrary(List<DiscDefinition> discs) {
        var c = new DiscLibraryConfig();
        c.global_library.addAll(discs);
        return copy(c);
    }

    public static void exportTo(DiscLibraryConfig source, Path destination) throws IOException {
        exportTo(source, destination, true, new Progress());
    }

    /** One key per selected library. An empty set denotes an explicitly empty library. */
    public static DiscLibraryConfig selection(DiscLibraryConfig source, Map<String, Set<String>> ids) {
        var result = new DiscLibraryConfig();
        for (var entry : ids.entrySet()) {
            String id = entry.getKey();
            var values = "global".equals(id) ? source.global_library : source.world_libraries.get(id);
            if (values == null) throw new IllegalArgumentException("Unknown library");
            var target = result.library(id, source.world_names.get(id));
            for (var disc : values) if (entry.getValue().contains(disc.id)) target.add(disc);
            if (target.size() != entry.getValue().size()) throw new IllegalArgumentException("Unknown disc");
        }
        return copy(result);
    }

    public static long estimate(DiscLibraryConfig source) {
        Set<String> seen = new HashSet<>();
        long size = 0;
        for (var disc : discs(source)) {
            if (seen.add(MusicProtocol.hash(disc.audio_hash) ? disc.audio_hash : disc.source_mp3))
                size += Math.min(MusicProtocol.MAX_AUDIO, Math.max(0, disc.audio_size));
        }
        return size;
    }

    public static void exportTo(DiscLibraryConfig source, Path destination,
            boolean includeGlobal, Progress progress) throws IOException {
        var copy = copy(source);
        if (!includeGlobal && !copy.global_library.isEmpty()) throw new IOException("Unexpected Global library");
        validate(copy);
        var all = discs(copy);
        progress.done = 0;
        progress.total = all.size();
        Map<String, Path> audio = new LinkedHashMap<>();
        Map<Path, AudioConversion.AudioInfo> inspected = new HashMap<>();
        long bytes = 0;
        for (var disc : all) {
            progress.check();
            if (!disc.source_mp3.isBlank()) {
                Path file = Path.of(disc.source_mp3);
                if (!Files.isRegularFile(file)) throw new IOException("Missing audio: " + disc.name);
                var info = inspected.get(file);
                if (info == null) {
                    info = AudioConversion.inspect(file);
                    inspected.put(file, info);
                }
                disc.audio_hash = info.hash();
                disc.audio_size = info.size();
                disc.duration_seconds = info.seconds();
                if (audio.putIfAbsent(info.hash(), file) == null) bytes += info.size();
                progress.checkSize(bytes);
                disc.source_mp3 = "audio/" + info.hash() + VorbisReader.extension(file);
            } else clearAudio(disc);
            disc.audio_ogg = "";
            disc.audio_error = "";
            progress.done++;
        }
        copy.default_editor_target_id = "global";
        copy.default_editor_target_name = "";
        copy.world_names.keySet().retainAll(copy.world_libraries.keySet());
        var root = new JsonObject();
        root.addProperty("includes_global", includeGlobal);
        root.addProperty("format", "custommusicdisc-share");
        root.addProperty("share_file_version", 1);
        root.addProperty(
                "saved_with_mod_version",
                FabricLoader.getInstance()
                        .getModContainer("mp3musicdiscs")
                        .map(c -> c.getMetadata().getVersion().getFriendlyString())
                        .orElse("development"));
        root.addProperty("saved_with_minecraft_version", "1.21.10");
        root.add("config", DiscStorage.JSON.toJsonTree(copy));
        byte[] manifest =
                DiscStorage.JSON.toJson(root).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (manifest.length > DiscStorage.MAX_BYTES)
            throw new IOException("Configuration exceeds 32 MiB");
        progress.checkSize(bytes + manifest.length);
        progress.done = 0;
        progress.total = bytes;
        Path folder = Files.createDirectories(destination.toAbsolutePath().getParent());
        space(folder, bytes + manifest.length);
        Path temp = Files.createTempFile(folder, "cmd-share-", ".part");
        try {
            try (var zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                zip.putNextEntry(new ZipEntry("config.json"));
                zip.write(manifest);
                zip.closeEntry();
                zip.setLevel(Deflater.BEST_SPEED);
                for (var entry : audio.entrySet()) {
                    Path path = entry.getValue();
                    zip.putNextEntry(new ZipEntry("audio/" + entry.getKey() + VorbisReader.extension(path)));
                    try (var stream = new java.security.DigestInputStream(
                            Files.newInputStream(path), MusicProtocol.sha256())) {
                        transfer(stream, zip, inspected.get(path).size(), progress);
                        if (!entry.getKey().equals(MusicProtocol.hex(stream.getMessageDigest().digest())))
                            throw new IOException("Audio changed while exporting");
                    }
                    zip.closeEntry();
                }
            }
            progress.checkSize(Files.size(temp));
            progress.commit();
            DiscStorage.move(temp, destination);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static Prepared read(Path file) throws IOException {
        return read(file, new Progress());
    }

    public static Prepared read(Path file, Progress progress) throws IOException {
        progress.check();
        progress.checkSize(Files.size(file));
        String digest = MusicProtocol.digest(file);
        Path folder = Files.createTempDirectory("cmd-share-");
        boolean keep = false;
        try {
            Prepared prepared = unpack(file, progress, folder, digest);
            if (!MusicProtocol.digest(file).equals(digest))
                throw new IOException("Archive changed during import");
            progress.check();
            keep = true;
            return prepared;
        } catch (RuntimeException invalid) {
            throw new IOException("Invalid share configuration", invalid);
        } finally {
            if (!keep) clean(folder);
        }
    }

    private static Prepared unpack(Path file, Progress progress, Path folder, String digest) throws IOException {
        Map<String, Path> audio = new HashMap<>();
        Map<String, AudioConversion.AudioInfo> inspected = new HashMap<>();
        Path manifest = folder.resolve("config.json");
        progress.done = 0;
        progress.total = 0;
        try (var zip = new ZipFile(file.toFile())) {
            if (zip.size() > 1025) throw new IOException("More than 1025 archive entries");
            Set<String> names = new HashSet<>();
            for (var entries = zip.entries(); entries.hasMoreElements();) {
                var entry = entries.nextElement();
                String name = entry.getName();
                boolean config = name.equals("config.json");
                if (!config && !name.matches("audio/[0-9a-f]{64}\\.(mp3|ogg)"))
                    throw new IOException("Unexpected archive entry");
                if (!names.add(name)) throw new IOException("Duplicate archive entry");
                long limit = config ? DiscStorage.MAX_BYTES : MusicProtocol.MAX_AUDIO;
                if (entry.getSize() < 1 || entry.getSize() > limit)
                    throw new IOException(config ? "Invalid configuration size (max 32 MiB)" : "Invalid track size (max 64 MiB)");
                progress.total += entry.getSize();
                progress.checkSize(progress.total);
            }
            if (!names.contains("config.json")) throw new IOException("Missing configuration");
            space(folder, progress.total);
            for (var entries = zip.entries(); entries.hasMoreElements();) {
                progress.check();
                var entry = entries.nextElement();
                String name = entry.getName();
                boolean config = name.equals("config.json");
                Path path = config ? manifest : folder.resolve(name.substring(6));
                try (var in = new CheckedInputStream(zip.getInputStream(entry), new CRC32());
                        var out = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW)) {
                    transfer(in, out, entry.getSize(), progress);
                    if (in.getChecksum().getValue() != entry.getCrc()) throw new IOException("Archive CRC mismatch");
                }
                if (!config) {
                    String hash = name.substring(6, 70);
                    var info = AudioConversion.inspect(path);
                    if (!name.endsWith(VorbisReader.extension(path)) || inspected.put(hash, info) != null)
                        throw new IOException("Invalid audio format or duplicate hash");
                    if (!info.hash().equals(hash)) throw new IOException("Audio checksum mismatch");
                    audio.put(hash, path);
                }
            }
        }
        var root = MusicProtocol.object(Files.readString(manifest));
        if (!"custommusicdisc-share".equals(root.get("format").getAsString())
                || root.get("share_file_version")
                                .getAsBigDecimal()
                                .compareTo(java.math.BigDecimal.ONE)
                        != 0) throw new IOException("Unsupported share format");
        var configJson = root.getAsJsonObject("config");
        List<com.google.gson.JsonArray> rawLibraries = new ArrayList<>();
        rawLibraries.add(configJson.getAsJsonArray("global_library"));
        for (var entry : configJson.getAsJsonObject("world_libraries").entrySet()) {
            if (entry.getKey().isBlank() || entry.getKey().equals("global"))
                throw new IOException("Invalid world ID");
            rawLibraries.add(entry.getValue().getAsJsonArray());
        }
        for (var library : rawLibraries)
            for (var raw : library) {
                var disc = raw.getAsJsonObject();
                if (!MusicProtocol.id(disc.get("id").getAsString()))
                    throw new IOException("Invalid disc ID");
                var appearance = disc.getAsJsonObject("appearance");
                if (appearance.has("pixels")
                        && !appearance.get("pixels").isJsonNull()
                        && appearance.getAsJsonArray("pixels").size() != 256)
                    throw new IOException("Invalid texture size");
            }
        var config = DiscStorage.parse(configJson.toString());
        validate(config);
        boolean global = !root.has("includes_global") ? !config.global_library.isEmpty()
                || config.world_libraries.isEmpty() : root.get("includes_global").getAsBoolean();
        if (!global && !config.global_library.isEmpty()) throw new IOException("Unexpected Global library");
        Set<String> used = new HashSet<>();
        for (var disc : discs(config)) {
            if (disc.source_mp3.isBlank()) {
                clearAudio(disc);
                continue;
            }
            Path path = audio.get(disc.audio_hash);
            if (path == null || !disc.source_mp3.equals("audio/" + path.getFileName()))
                throw new IOException("Missing bundled audio");
            used.add(disc.audio_hash);
            var info = inspected.get(disc.audio_hash);
            disc.audio_size = info.size();
            disc.duration_seconds = info.seconds();
        }
        if (used.size() != audio.size()) throw new IOException("Unreferenced audio");
        return new Prepared(config, Map.copyOf(audio), folder, global, digest);
    }

    public static void validate(DiscLibraryConfig config) throws IOException {
        if (discs(config).size() > 1024 || config.world_libraries.size() > 256)
            throw new IOException("Share limit: 1024 discs and 256 worlds");
        validateLibraries(config);
    }

    /** Archive quotas apply to the selected bundle, never the sum of unrelated local saves. */
    static void validateLibraries(DiscLibraryConfig config) throws IOException {
        var libraries = new ArrayList<>(config.world_libraries.values());
        libraries.add(config.global_library);
        for (var library : libraries) {
            Set<String> ids = new HashSet<>();
            for (var disc : library) {
                if (!MusicProtocol.id(disc.id)
                        || !ids.add(disc.id)
                        || disc.name.isBlank()
                        || disc.name.length() > 128
                        || disc.description.length() > 4096
                        || disc.loot.size() > 128) throw new IOException("Invalid disc metadata");
                if (disc.appearance.pixels != null && disc.appearance.pixels.length != 256)
                    throw new IOException("Invalid texture");
                for (var loot : disc.loot)
                    if (loot == null
                            || loot.table == null
                            || net.minecraft.resources.ResourceLocation.tryParse(loot.table) == null
                            || !loot.validChance()
                            || loot.weight < 1
                            || loot.weight > 10000
                            || loot.min_count < 1
                            || loot.max_count < loot.min_count
                            || loot.max_count > 64) throw new IOException("Invalid loot placement");
            }
        }
    }

    private DiscShare() {}
}
