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
    public static final int MAX_BUNDLE = 256 * 1024 * 1024;

    public record Prepared(DiscLibraryConfig config, Map<String, byte[]> audio) {
        public int count() {
            return discs(config).size();
        }

        /** Content-addressed immutable audio keeps older configuration backups playable. */
        public DiscLibraryConfig install(Path folder) throws IOException {
            Files.createDirectories(folder);
            for (var entry : audio.entrySet()) {
                Path file = folder.resolve(entry.getKey() + ".mp3");
                if (!Files.isRegularFile(file)
                        || !MusicProtocol.digest(file).equals(entry.getKey())) {
                    Path temporary = Files.createTempFile(folder, "share-", ".part");
                    try {
                        Files.write(temporary, entry.getValue());
                        DiscStorage.move(temporary, file);
                    } finally {
                        Files.deleteIfExists(temporary);
                    }
                }
            }
            var copy = DiscStorage.parse(DiscStorage.JSON.toJson(config));
            for (var disc : discs(copy)) {
                if (audio.containsKey(disc.audio_hash)) {
                    disc.source_mp3 =
                            folder.resolve(disc.audio_hash + ".mp3").toAbsolutePath().toString();
                    disc.audio_status = "mp3_fallback";
                } else {
                    disc.source_mp3 = "";
                    disc.audio_status = "not_converted";
                    disc.audio_hash = "";
                    disc.audio_size = 0;
                    disc.duration_seconds = 0;
                }
                disc.audio_ogg = "";
                disc.audio_error = "";
            }
            return copy;
        }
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
        var copy = copy(source);
        Map<String, Path> audio = new LinkedHashMap<>();
        Map<Path, AudioConversion.AudioInfo> inspected = new HashMap<>();
        long bytes = 0;
        for (var disc : discs(copy)) {
            if (!disc.source_mp3.isBlank()) {
                Path file = Path.of(disc.source_mp3);
                if (!Files.isRegularFile(file))
                    throw new IOException("Missing audio: " + disc.name);
                var info = inspected.get(file);
                if (info == null) {
                    info = AudioConversion.inspect(file);
                    inspected.put(file, info);
                }
                disc.audio_hash = info.hash();
                disc.audio_size = info.size();
                disc.duration_seconds = info.seconds();
                if (audio.putIfAbsent(info.hash(), file) == null) bytes += info.size();
                if (bytes > MAX_BUNDLE - DiscStorage.MAX_BYTES)
                    throw new IOException("Share archive exceeds 256 MiB");
                disc.source_mp3 = "audio/" + info.hash() + ".mp3";
            }
            disc.audio_ogg = "";
            disc.audio_error = "";
        }
        var root = new JsonObject();
        root.addProperty("format", "custommusicdisc-share");
        root.addProperty("share_file_version", 1);
        root.addProperty(
                "saved_with_mod_version",
                FabricLoader.getInstance()
                        .getModContainer("mp3musicdiscs")
                        .map(c -> c.getMetadata().getVersion().getFriendlyString())
                        .orElse("development"));
        root.addProperty("saved_with_minecraft_version", FabricLoader.getInstance()
                .getModContainer("minecraft").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown"));
        root.add("config", DiscStorage.JSON.toJsonTree(copy));
        byte[] manifest =
                DiscStorage.JSON.toJson(root).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (manifest.length > DiscStorage.MAX_BYTES)
            throw new IOException("Configuration too large");
        Files.createDirectories(destination.toAbsolutePath().getParent());
        Path temp =
                Files.createTempFile(
                        destination.toAbsolutePath().getParent(), "cmd-share-", ".part");
        try {
            try (var zip = new ZipOutputStream(Files.newOutputStream(temp))) {
                zip.putNextEntry(new ZipEntry("config.json"));
                zip.write(manifest);
                zip.closeEntry();
                for (var entry : audio.entrySet()) {
                    zip.putNextEntry(new ZipEntry("audio/" + entry.getKey() + ".mp3"));
                    Files.copy(entry.getValue(), zip);
                    zip.closeEntry();
                }
            }
            if (Files.size(temp) > MAX_BUNDLE) throw new IOException("Archive too large");
            DiscStorage.move(temp, destination);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static Prepared read(Path file) throws IOException {
        if (Files.size(file) > MAX_BUNDLE) throw new IOException("Archive too large");
        Map<String, byte[]> contents = new LinkedHashMap<>();
        long total = 0;
        try (var zip = new ZipInputStream(Files.newInputStream(file))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                String name = entry.getName();
                if (!name.equals("config.json") && !name.matches("audio/[0-9a-f]{64}\\.mp3"))
                    throw new IOException("Unexpected archive entry");
                if (contents.containsKey(name) || contents.size() >= 1025)
                    throw new IOException("Duplicate or excessive archive entries");
                int limit =
                        name.equals("config.json")
                                ? DiscStorage.MAX_BYTES
                                : MusicProtocol.MAX_AUDIO;
                byte[] bytes = zip.readNBytes(limit + 1);
                total += bytes.length;
                if (bytes.length > limit || total > MAX_BUNDLE)
                    throw new IOException("Expanded archive too large");
                contents.put(name, bytes);
            }
        }
        if (!contents.containsKey("config.json")) throw new IOException("Missing configuration");
        try {
            var root =
                    MusicProtocol.object(
                            new String(
                                    contents.remove("config.json"),
                                    java.nio.charset.StandardCharsets.UTF_8));
            if (!"custommusicdisc-share".equals(root.get("format").getAsString())
                    || root.get("share_file_version")
                                    .getAsBigDecimal()
                                    .compareTo(java.math.BigDecimal.ONE)
                            != 0) throw new IOException("Unsupported share format");
            var configJson = root.getAsJsonObject("config");
            List<com.google.gson.JsonArray> rawLibraries = new ArrayList<>();
            rawLibraries.add(configJson.getAsJsonArray("global_library"));
            for (var entry : configJson.getAsJsonObject("world_libraries").entrySet())
                rawLibraries.add(entry.getValue().getAsJsonArray());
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
            Map<String, byte[]> audio = new HashMap<>();
            Map<String, AudioConversion.AudioInfo> inspected = new HashMap<>();
            for (var entry : contents.entrySet()) {
                String hash = entry.getKey().substring(6, 70);
                Path temporary = Files.createTempFile("cmd-audio-validation-", ".mp3");
                try {
                    Files.write(temporary, entry.getValue());
                    var info = AudioConversion.inspect(temporary);
                    inspected.put(hash, info);
                    if (!info.hash().equals(hash)) throw new IOException("Audio checksum mismatch");
                } finally {
                    Files.deleteIfExists(temporary);
                }
                audio.put(hash, entry.getValue());
            }
            for (var disc : discs(config))
                if (!disc.source_mp3.isBlank()
                        && (!disc.source_mp3.equals("audio/" + disc.audio_hash + ".mp3")
                                || !audio.containsKey(disc.audio_hash)))
                    throw new IOException("Missing bundled audio");
            for (var disc : discs(config)) {
                var info = inspected.get(disc.audio_hash);
                if (info != null) {
                    disc.audio_size = info.size();
                    disc.duration_seconds = info.seconds();
                }
            }
            return new Prepared(config, Map.copyOf(audio));
        } catch (RuntimeException invalid) {
            throw new IOException("Invalid share configuration", invalid);
        }
    }

    public static void validate(DiscLibraryConfig config) throws IOException {
        if (discs(config).size() > 1024 || config.world_libraries.size() > 256)
            throw new IOException("Too many libraries or discs");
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
