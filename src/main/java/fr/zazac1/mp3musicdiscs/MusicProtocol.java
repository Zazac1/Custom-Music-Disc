package fr.zazac1.mp3musicdiscs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Bounded, ordered transfers. No packet ever contains a server filesystem path. */
public final class MusicProtocol {
    // VarLong is byte-compatible with existing positive VarInt audio/catalogue sizes.
    // Share operations require explicit negotiation before sending a larger value.
    public static final int SHARE_VERSION = 2;
    public static final int CHUNK_BYTES = 24 * 1024,
            MAX_DOCUMENT = 4 * 1024 * 1024,
            MAX_AUDIO = 64 * 1024 * 1024;
    public static final Gson JSON = new Gson();

    public record Message(String json) implements CustomPacketPayload {
        public static final Type<Message> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(Mp3MusicDiscsMod.MOD_ID, "music_rpc"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Message> CODEC =
                StreamCodec.of(
                        (b, p) -> b.writeUtf(p.json, 8192), b -> new Message(b.readUtf(8192)));

        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Chunk(
            String kind,
            String transfer,
            String resource,
            String digest,
            long total,
            long offset,
            byte[] bytes)
            implements CustomPacketPayload {
        public static final Type<Chunk> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(Mp3MusicDiscsMod.MOD_ID, "music_chunk"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Chunk> CODEC =
                StreamCodec.of(
                        (b, p) -> {
                            if (p.bytes.length > CHUNK_BYTES)
                                throw new IllegalArgumentException("Chunk exceeds protocol limit");
                            b.writeUtf(p.kind, 16);
                            b.writeUtf(p.transfer, 36);
                            b.writeUtf(p.resource, 64);
                            b.writeUtf(p.digest, 64);
                            b.writeVarLong(p.total);
                            b.writeVarLong(p.offset);
                            b.writeByteArray(p.bytes);
                        },
                        b ->
                                new Chunk(
                                        b.readUtf(16),
                                        b.readUtf(36),
                                        b.readUtf(64),
                                        b.readUtf(64),
                                        b.readVarLong(),
                                        b.readVarLong(),
                                        b.readByteArray(CHUNK_BYTES)));

        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(Message.TYPE, Message.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Message.TYPE, Message.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Chunk.TYPE, Chunk.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Chunk.TYPE, Chunk.CODEC);
    }

    public static void checkDepth(String json) {
        int depth = 0;
        boolean quoted = false, escape = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (quoted) {
                if (escape) escape = false;
                else if (c == '\\') escape = true;
                else if (c == '"') quoted = false;
            } else if (c == '"') quoted = true;
            else if (c == '{' || c == '[') {
                if (++depth > 32) throw new IllegalArgumentException("JSON nesting limit");
            } else if (c == '}' || c == ']') depth--;
        }
    }

    public static JsonObject object(String json) {
        checkDepth(json);
        return JsonParser.parseString(json).getAsJsonObject();
    }

    public static Message message(String op, Object... values) {
        var json = new JsonObject();
        json.addProperty("op", op);
        for (int i = 0; i < values.length; i += 2)
            json.add(String.valueOf(values[i]), JSON.toJsonTree(values[i + 1]));
        return new Message(json.toString());
    }

    public static String text(JsonObject value, String key, int max) {
        String text = value.get(key).getAsString();
        if (text.length() > max) throw new IllegalArgumentException("Field too long: " + key);
        return text;
    }

    public static boolean hash(String value) {
        return value != null && value.matches("[0-9a-f]{64}");
    }

    public static boolean id(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{1,64}");
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static String hex(byte[] digest) {
        return HexFormat.of().formatHex(digest);
    }

    public static String digest(Path file) throws IOException {
        var hash = sha256();
        try (var input = Files.newInputStream(file)) {
            byte[] buffer = new byte[65536];
            for (int n; (n = input.read(buffer)) != -1; ) hash.update(buffer, 0, n);
        }
        return hex(hash.digest());
    }

    private static String digest(byte[] bytes) {
        return hex(sha256().digest(bytes));
    }

    public static final class Outbound implements AutoCloseable {
        public final String kind, transfer, resource, digest;
        public final long total;
        private final InputStream input;
        private long offset;
        private Path owned;

        public Outbound(String kind, String resource, String json) {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_DOCUMENT)
                throw new IllegalArgumentException("Document too large");
            this.kind = kind;
            this.resource = resource;
            this.transfer = UUID.randomUUID().toString();
            this.digest = digest(bytes);
            this.total = bytes.length;
            this.input = new ByteArrayInputStream(bytes);
        }

        public Outbound(String kind, String transfer, String resource, String digest, Path file)
                throws IOException {
            long size = Files.size(file);
            if (size < 1 || size > (kind.startsWith("share-") ? DiscShare.MAX_BUNDLE : MAX_AUDIO))
                throw new IOException("Audio file size is not supported");
            this.kind = kind;
            this.transfer = transfer;
            this.resource = resource;
            this.digest = digest;
            this.total = size;
            this.input = Files.newInputStream(file);
        }

        public Outbound(
                String kind,
                String transfer,
                String resource,
                String digest,
                Path file,
                boolean deleteOnClose)
                throws IOException {
            this(kind, transfer, resource, digest, file);
            if (deleteOnClose) owned = file;
        }

        public Chunk next() throws IOException {
            if (offset == total) return null;
            byte[] bytes = input.readNBytes((int) Math.min(CHUNK_BYTES, total - offset));
            if (bytes.length == 0) throw new EOFException("File changed during transfer");
            Chunk result = new Chunk(kind, transfer, resource, digest, total, offset, bytes);
            offset += bytes.length;
            return result;
        }

        public boolean started() {
            return offset > 0;
        }

        public boolean done() {
            return offset == total;
        }

        public void close() throws IOException {
            try {
                input.close();
            } finally {
                if (owned != null) Files.deleteIfExists(owned);
            }
        }
    }

    public static final class Incoming implements AutoCloseable {
        public final Chunk header;
        public final Path file;
        private final OutputStream output;
        private long received;
        private final MessageDigest checksum = sha256();
        private long last = System.nanoTime();

        public Incoming(Chunk first, Path folder, long limit) throws IOException {
            if (first.offset != 0 || first.total < 1 || first.total > limit || !hash(first.digest))
                throw new IOException("Invalid transfer header");
            UUID.fromString(first.transfer);
            Files.createDirectories(folder);
            DiscShare.space(folder, first.total);
            header = first;
            file = Files.createTempFile(folder, "transfer-", ".part");
            try {
                output = Files.newOutputStream(file);
            } catch (IOException failure) {
                Files.deleteIfExists(file);
                throw failure;
            }
        }

        public void accept(Chunk value) throws IOException {
            if (!header.kind.equals(value.kind)
                    || !header.transfer.equals(value.transfer)
                    || !header.resource.equals(value.resource)
                    || !header.digest.equals(value.digest)
                    || header.total != value.total
                    || value.offset != received
                    || value.bytes.length < 1
                    || value.bytes.length > CHUNK_BYTES
                    || received + value.bytes.length > header.total)
                throw new IOException("Out-of-order or inconsistent transfer");
            output.write(value.bytes);
            checksum.update(value.bytes);
            received += value.bytes.length;
            last = System.nanoTime();
        }

        public boolean done() {
            return received == header.total;
        }

        public boolean expired() {
            return System.nanoTime() - last > 30_000_000_000L;
        }

        public Path finish() throws IOException {
            output.close();
            if (!done() || !hex(checksum.digest()).equals(header.digest))
                throw new IOException("Transfer checksum mismatch");
            return file;
        }

        public void close() {
            try {
                output.close();
            } catch (IOException ignored) {
            }
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
            }
        }
    }

    private MusicProtocol() {}
}
