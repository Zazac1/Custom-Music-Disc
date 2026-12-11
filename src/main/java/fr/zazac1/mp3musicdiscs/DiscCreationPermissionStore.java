package fr.zazac1.mp3musicdiscs;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** World-local grants, separate from portable disc collections and automatic library recovery. */
public final class DiscCreationPermissionStore {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_CREATORS = 4096;
    private final Path file;
    private Map<UUID, String> creators;
    private boolean existed;

    private DiscCreationPermissionStore(Path file, Map<UUID, String> creators) {
        this.file = file;
        this.creators = creators;
        this.existed = Files.exists(file);
    }

    public static DiscCreationPermissionStore load(Path file) throws IOException {
        Map<UUID, String> values = new LinkedHashMap<UUID, String>();
        if (Files.exists(file)) {
            if (!Files.isRegularFile(file) || Files.size(file) > MAX_BYTES)
                throw new IOException("Invalid music disc permission file");
            values = parse(Files.readAllBytes(file));
        }
        return new DiscCreationPermissionStore(file, values);
    }

    private static Map<UUID, String> parse(byte[] bytes) throws IOException {
        try {
            String text = new String(bytes, StandardCharsets.UTF_8);
            MusicProtocol.checkDepth(text);
            JsonObject root = new JsonParser().parse(text).getAsJsonObject();
            if (!root.has("schema_version") || !root.get("schema_version").isJsonPrimitive()
                    || !root.get("schema_version").getAsJsonPrimitive().isNumber()
                    || root.get("schema_version").getAsBigDecimal().compareTo(java.math.BigDecimal.ONE) != 0
                    || !root.has("creators") || !root.get("creators").isJsonArray())
                throw new IOException("Unsupported music disc permission structure");
            JsonArray entries = root.getAsJsonArray("creators");
            if (entries.size() > MAX_CREATORS) throw new IOException("Too many music disc creators");
            Map<UUID, String> values = new LinkedHashMap<UUID, String>();
            for (JsonElement element : entries) {
                JsonObject entry = element.getAsJsonObject();
                if (!entry.has("uuid") || !entry.get("uuid").isJsonPrimitive()
                        || !entry.get("uuid").getAsJsonPrimitive().isString()
                        || !entry.has("name") || !entry.get("name").isJsonPrimitive()
                        || !entry.get("name").getAsJsonPrimitive().isString())
                    throw new IOException("Invalid music disc creator fields");
                String rawId = entry.get("uuid").getAsString();
                UUID id = UUID.fromString(rawId);
                String name = entry.get("name").getAsString();
                if (!id.toString().equals(rawId) || name.isEmpty() || name.length() > 64
                        || values.put(id, name) != null)
                    throw new IOException("Invalid music disc creator");
            }
            return values;
        } catch (RuntimeException invalid) {
            throw new IOException("Unreadable music disc permissions; existing file preserved", invalid);
        }
    }

    public synchronized boolean contains(UUID player) {
        return creators.containsKey(player);
    }

    public synchronized Map<UUID, String> entries() {
        return Collections.unmodifiableMap(new LinkedHashMap<UUID, String>(creators));
    }

    public synchronized boolean grant(UUID player, String name) throws IOException {
        if (player == null || name == null || name.isEmpty() || name.length() > 64)
            throw new IllegalArgumentException("Invalid music disc creator");
        if (name.equals(creators.get(player))) return false;
        Map<UUID, String> next = new LinkedHashMap<UUID, String>(creators);
        next.put(player, name);
        if (next.size() > MAX_CREATORS) throw new IOException("Too many music disc creators");
        commit(next);
        return true;
    }

    public synchronized boolean revoke(UUID player) throws IOException {
        if (!creators.containsKey(player)) return false;
        Map<UUID, String> next = new LinkedHashMap<UUID, String>(creators);
        next.remove(player);
        commit(next);
        return true;
    }

    private void commit(Map<UUID, String> next) throws IOException {
        if (Files.exists(file)) {
            if (!Files.isRegularFile(file) || Files.size(file) > MAX_BYTES
                    || !parse(Files.readAllBytes(file)).equals(creators))
                throw new IOException("Music disc permission file changed; reopen the world before editing it");
        } else if (existed) {
            throw new IOException("Music disc permission file disappeared; existing state preserved");
        }
        JsonObject document = new JsonObject();
        document.addProperty("schema_version", 1);
        JsonArray entries = new JsonArray();
        for (Map.Entry<UUID, String> value : next.entrySet()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("uuid", value.getKey().toString());
            entry.addProperty("name", value.getValue());
            entries.add(entry);
        }
        document.add("creators", entries);
        byte[] bytes = new GsonBuilder().setPrettyPrinting().create().toJson(document).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IOException("Music disc permission file too large");
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temporary = Files.createTempFile(file.toAbsolutePath().getParent(), "music-disc-permissions-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            if (!parse(Files.readAllBytes(temporary)).equals(next))
                throw new IOException("Music disc permission verification failed");
            if (Files.exists(file))
                Files.copy(file, file.resolveSibling(file.getFileName() + ".previous"), StandardCopyOption.REPLACE_EXISTING);
            DiscStorage.move(temporary, file);
            creators = next;
            existed = true;
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // Cleanup must not report a committed grant or revocation as a failed write.
            }
        }
    }
}
