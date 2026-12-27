package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.*;

import fr.zazac1.mp3musicdiscs.*;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.ModList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** A separate server mirror; local libraries and paths never become a server configuration. */
public final class ClientMusicNetwork implements DiscLibrary.RemoteView {
    private static final ClientMusicNetwork VIEW = new ClientMusicNetwork();
    private static final Path CACHE =
            net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("mp3musicdiscs/remote-audio");
    private static final Map<String, Path> AUDIO = new ConcurrentHashMap<>();
    private static final Map<String, Long> REQUESTED = new ConcurrentHashMap<>();
    private static final Map<String, MusicProtocol.Incoming> INCOMING = new HashMap<>();
    private static final Deque<MusicProtocol.Outbound> OUTGOING = new ArrayDeque<>();
    private static final ExecutorService FILES =
            Executors.newSingleThreadExecutor(r -> {
                var t = new Thread(r, "custommusicdisc-client-files");
                t.setDaemon(true);
                return t;
            });
    private static MusicCatalog catalog;
    private static DiscLibraryConfig mirror;
    private static List<DiscDefinition> runtime = fr.zazac1.mp3musicdiscs.Java8.list();
    private static String authoritative = "";
    private static boolean editing;
    private static long generation;
    static Pending pending;

    static final class Pending {
        final Screen origin;
        Screen next;
        RemoteOperationScreen screen;
        boolean success, answered, verifying;
        DiscShare.Progress share;
        String code = "", request = "", importId = "";
        Path exportDestination;
        long revision = Long.MAX_VALUE, progressAt = System.nanoTime();
        long sent, total;
        int recovered = -1;

        Pending(Screen origin) {
            this.origin = origin;
        }
    }

    public static void initialize() {
        DiscLibrary.remoteView(VIEW);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedInEvent event)-> {
            generation++;
            if(fr.zazac1.mp3musicdiscs.ForgeNetworking.clientCanSend(MusicProtocol.Message.TYPE))
                fr.zazac1.mp3musicdiscs.ForgeNetworking.send(MusicProtocol.message("hello"));
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent event)->reset());
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event)-> {if(event.phase==net.minecraftforge.event.TickEvent.Phase.END) tick(Minecraft.getInstance());});
    }

    public boolean connected() {
        var c = Minecraft.getInstance();
        return catalog != null && c.getConnection() != null && c.getSingleplayerServer() == null;
    }

    public boolean editing() {
        return connected() && editing;
    }

    public DiscLibraryConfig config() {
        return mirror;
    }

    public List<DiscDefinition> discs() {
        return runtime;
    }

    public void restore(DiscLibraryConfig value) {
        mirror = value;
    }

    public static boolean canOpenEditor() {
        return VIEW.connected() && catalog.canManage();
    }

    public static boolean remote() {
        return VIEW.editing();
    }

    public static void endEditing() {
        editing = false;
    }

    public static List<String> lootTables() {
        return catalog == null ? fr.zazac1.mp3musicdiscs.Java8.list() : catalog.lootTables();
    }

    public static MusicDiscsScreen editor(Screen parent) {
        if (catalog == null || !catalog.canManage()) return null;
        editing = true;
        mergeMirror(MusicProtocol.JSON.fromJson(authoritative, MusicCatalog.class));
        return MusicDiscsScreen.server(
                parent, new DiscTarget(catalog.worldId(), catalog.worldName()));
    }

    public boolean save() {
        if (!editing() || !catalog.canManage() || pending != null) return false;
        var data = new JsonObject();
        data.addProperty("world", catalog.worldId());
        data.addProperty("revision", mirror.revision);
        data.add(
                "discs",
                MusicProtocol.JSON.toJsonTree(
                        mirror.library(catalog.worldId(), catalog.worldName()).stream()
                                .map(MusicCatalog.Entry::of)
                                .collect(java.util.stream.Collectors.toList())));
        try {
            var transfer = new MusicProtocol.Outbound("save", catalog.worldId(), data.toString());
            pending = new Pending(Minecraft.getInstance().screen);
            pending.request = transfer.transfer;
            pending.total = transfer.total;
            OUTGOING.add(transfer);
            return true;
        } catch (Exception error) {
            return false;
        }
    }

    public static void importFile(Path file, Screen parent) {
        if (!VIEW.editing() || !catalog.canManage() || pending != null) return;
        Pending operation = new Pending(Minecraft.getInstance().screen);
        pending = operation;
        long connection = generation;
        long revision = mirror.revision;
        FILES.execute(() -> {
            try {
                long size = Files.size(file);
                if (size < 1 || size > MusicProtocol.MAX_AUDIO)
                    throw new java.io.IOException("Audio size limit");
                String hash = MusicProtocol.digest(file),
                        id = UUID.randomUUID().toString(),
                        request = UUID.randomUUID().toString();
                String filename = file.getFileName().toString().replaceFirst("(?i)\\.(?:mp3|ogg)$", "");
                String name = filename.substring(0, Math.min(128, filename.length()));
                var transfer = new MusicProtocol.Outbound("upload", request, id, hash, file);
                Minecraft.getInstance()
                        .execute(() -> {
                            if (generation != connection || pending != operation) {
                                try {
                                    transfer.close();
                                } catch (Exception ignored) {
                                }
                                return;
                            }
                            operation.request = request;
                            operation.importId = id;
                            operation.total = transfer.total;
                            operation.next = parent;
                            fr.zazac1.mp3musicdiscs.ForgeNetworking.send(
                                    MusicProtocol.message(
                                            "import",
                                            "request",
                                            request,
                                            "id",
                                            id,
                                            "hash",
                                            hash,
                                            "size",
                                            size,
                                            "name",
                                            name,
                                            "revision",
                                            revision));
                            OUTGOING.add(transfer);
                        });
            } catch (Exception error) {
                Minecraft.getInstance()
                        .execute(() -> {
                            if (pending == operation) {
                                operation.answered = true;
                                operation.code = "import_failed";
                            }
                        });
            }
        });
    }

    private static long shareLimit;

    static long shareLimit() {
        return Math.min(shareLimit, DiscShare.MAX_BUNDLE);
    }

    private static boolean startShare(Pending operation) {
        operation.share = new DiscShare.Progress();
        operation.request = UUID.randomUUID().toString();
        pending = operation;
        if (shareLimit <= 0) {
            operation.answered = true;
            operation.code = "share_version";
            return false;
        }
        return true;
    }

    public static void exportShare(Path destination) {
        exportShare(destination, null, mirror.revision);
    }

    static void exportShare(Path destination, Set<String> selected, long revision) {
        if (!VIEW.editing() || pending != null) return;
        var operation = new Pending(Minecraft.getInstance().screen);
        operation.next = operation.origin;
        operation.exportDestination = destination;
        if (!startShare(operation)) return;
        var bits = new StringBuilder();
        for (var disc : mirror.library(catalog.worldId(), null))
            bits.append(selected == null || selected.contains(disc.id) ? '1' : '0');
        fr.zazac1.mp3musicdiscs.ForgeNetworking.send(MusicProtocol.message("share-export", "request", operation.request,
                "version", MusicProtocol.SHARE_VERSION, "selection", bits.toString(), "revision", revision,
                "limit", DiscShare.MAX_BUNDLE));
    }

    public static void importShare(Path file, Screen next) {
        importShare(file, next, ShareImport.Mode.REPLACE, mirror.revision, null);
    }

    static void importShare(Path file, Screen next, ShareImport.Mode mode, long revision, String expected) {
        if (!VIEW.editing() || pending != null) return;
        var operation = new Pending(Minecraft.getInstance().screen);
        operation.next = next;
        if (!startShare(operation)) return;
        long connection = generation, limit = shareLimit();
        FILES.execute(() -> {
            try {
                if (Files.size(file) > limit) {
                    Minecraft.getInstance().execute(() -> fail(operation, "share_limit"));
                    return;
                }
                String hash = MusicProtocol.digest(file);
                if (expected != null && !expected.equals(hash)) throw new java.io.IOException("Archive changed");
                var transfer = new MusicProtocol.Outbound("share-import", operation.request, "share", hash, file);
                Minecraft.getInstance().execute(() -> {
                    if (generation != connection || pending != operation || operation.answered) {
                        try { transfer.close(); } catch (Exception ignored) {}
                        return;
                    }
                    operation.total = transfer.total;
                    fr.zazac1.mp3musicdiscs.ForgeNetworking.send(MusicProtocol.message("share-import", "request", operation.request,
                            "revision", revision, "version", MusicProtocol.SHARE_VERSION, "mode", mode.name(),
                            "size", transfer.total, "hash", hash));
                    OUTGOING.add(transfer);
                });
            } catch (Exception error) {
                Minecraft.getInstance().execute(() -> fail(operation, "import_failed"));
            }
        });
    }

    private static void fail(Pending operation, String code) {
        if (operation != pending) return;
        operation.answered = true;
        operation.success = false;
        operation.code = code;
        stopShare(operation);
    }

    private static void stopShare(Pending operation) {
        if (operation == null || operation.share == null) return;
        operation.share.cancelled = true;
        var incoming = INCOMING.remove(operation.request);
        if (incoming != null) incoming.close();
        OUTGOING.removeIf(value -> {
            if (!operation.request.equals(value.transfer)) return false;
            try { value.close(); } catch (Exception ignored) {}
            return true;
        });
    }

    static boolean canCancel(Pending operation) {
        return operation.share != null && !operation.answered && (operation.exportDestination != null
                || operation.total == 0 || operation.sent < operation.total);
    }

    static void cancel(Pending operation) {
        if (operation != pending || !canCancel(operation)) return;
        stopShare(operation);
        fr.zazac1.mp3musicdiscs.ForgeNetworking.send(MusicProtocol.message("share-cancel", "request", operation.request));
        back(operation);
    }

    private static void verifyExport(Pending operation, MusicProtocol.Incoming incoming) {
        operation.verifying = true;
        FILES.execute(() -> {
            try (var staged = incoming; var verified = DiscShare.read(incoming.finish(), operation.share)) {
                if (!verified.digest().equals(incoming.header.digest())) throw new java.io.IOException("Changed export");
                Path destination = operation.exportDestination;
                Path folder = Files.createDirectories(destination.toAbsolutePath().getParent());
                Path temporary = Files.createTempFile(folder, "cmd-export-", ".part");
                try {
                    Files.copy(incoming.file, temporary, StandardCopyOption.REPLACE_EXISTING);
                    operation.share.check();
                    Minecraft.getInstance().execute(() -> {
                        try {
                            if (pending != operation || operation.share.cancelled) return;
                            DiscStorage.move(temporary, destination);
                            operation.answered = operation.success = true;
                            operation.revision = catalog.revision();
                        } catch (Exception failure) {
                            fail(operation, "export_failed");
                        } finally {
                            try { Files.deleteIfExists(temporary); } catch (Exception ignored) {}
                        }
                    });
                } catch (Exception error) {
                    Files.deleteIfExists(temporary);
                    throw error;
                }
            } catch (Exception error) {
                Minecraft.getInstance().execute(() -> fail(operation, "export_failed"));
            }
        });
    }

    public static void recoverShare() {
        if (!VIEW.editing() || pending != null) return;
        var operation = new Pending(Minecraft.getInstance().screen);
        operation.next = operation.origin;
        operation.request = UUID.randomUUID().toString();
        pending = operation;
        fr.zazac1.mp3musicdiscs.ForgeNetworking.send(
                MusicProtocol.message(
                        "recover", "request", operation.request, "revision", mirror.revision));
    }

    public static void message(MusicProtocol.Message payload) {
        try {
            JsonObject value = MusicProtocol.object(payload.json());
            String op = MusicProtocol.text(value, "op", 24);
            switch (op) {
                case "share-caps" -> shareLimit = value.get("version").getAsInt() == MusicProtocol.SHARE_VERSION
                        ? value.get("limit").getAsLong() : 0;
                case "processing" -> {
                    if (pending != null
                            && pending.request.equals(MusicProtocol.text(value, "request", 36)))
                        pending.progressAt = System.nanoTime();
                }
                case "play" -> DiscAudioPlayer.message(value, false);
                case "stop" -> DiscAudioPlayer.message(value, true);
                case "audio_retry" -> REQUESTED.remove(MusicProtocol.text(value, "hash", 64));
                case "result" -> {
                    if (pending == null) return;
                    String request = MusicProtocol.text(value, "request", 36);
                    if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(request) && !request.equals(pending.request)) return;
                    if (value.has("added")) pending.recovered = value.get("added").getAsInt();
                    pending.answered = true;
                    pending.success = value.get("success").getAsBoolean();
                    pending.code = MusicProtocol.text(value, "code", 64);
                    pending.revision = value.get("revision").getAsLong();
                    if (!pending.success) stopShare(pending);
                    if (!pending.success && !fr.zazac1.mp3musicdiscs.Java8.isBlank(authoritative))
                        mergeMirror(MusicProtocol.JSON.fromJson(authoritative, MusicCatalog.class));
                }
            }
        } catch (Exception invalid) {
            Mp3MusicDiscsMod.LOGGER.warn("Ignored invalid music-server response");
        }
    }

    public static void chunk(MusicProtocol.Chunk chunk) {
        String key = chunk.transfer();
        try {
            boolean share =
                    chunk.kind().equals("share-export")
                            && pending != null
                            && chunk.transfer().equals(pending.request)
                            && pending.exportDestination != null && !pending.answered && !pending.verifying;
            boolean audio = chunk.kind().equals("audio"),
                    document =
                            chunk.kind().equals("catalog") || chunk.kind().equals("catalog-open");
            if (!audio && !document && !share) return;
            if (audio
                    && (!MusicProtocol.hash(chunk.resource())
                            || !chunk.resource().equals(chunk.digest())
                            || !REQUESTED.containsKey(chunk.resource()))) return;
            if (!INCOMING.containsKey(key)) {
                if (chunk.offset() != 0 || INCOMING.size() >= 8) return;
                INCOMING.put(
                        key,
                        new MusicProtocol.Incoming(
                                chunk,
                                CACHE.resolve(".incoming"),
                                share
                                        ? DiscShare.MAX_BUNDLE
                                        : audio
                                                ? MusicProtocol.MAX_AUDIO
                                                : MusicProtocol.MAX_DOCUMENT));
            }
            var transfer = INCOMING.get(key);
            transfer.accept(chunk);
            if (share && pending != null) {
                pending.progressAt = System.nanoTime();
                pending.sent = chunk.offset() + chunk.bytes().length;
                pending.total = chunk.total();
            }
            if (!transfer.done()) return;
            if (share) {
                INCOMING.remove(key);
                verifyExport(pending, transfer);
                return;
            }
            try {
                Path file = transfer.finish();
                if (audio) {
                    Files.createDirectories(CACHE);
                    Path target = CACHE.resolve(chunk.resource() + VorbisReader.extension(file));
                    DiscStorage.move(file, target);
                    AUDIO.put(chunk.resource(), target);
                    REQUESTED.remove(chunk.resource());
                } else
                    apply(
                            MusicProtocol.JSON.fromJson(
                                    MusicProtocol.object(fr.zazac1.mp3musicdiscs.Java8.readString(file)),
                                    MusicCatalog.class),
                            chunk.kind().equals("catalog-open"));
            } finally {
                transfer.close();
                INCOMING.remove(key);
            }
        } catch (Exception invalid) {
            var transfer = INCOMING.remove(key);
            if (transfer != null) transfer.close();
            if (chunk.kind().equals("audio")) REQUESTED.remove(chunk.resource());
            if (chunk.kind().equals("share-export")
                    && pending != null
                    && chunk.transfer().equals(pending.request)) {
                pending.answered = true;
                pending.success = false;
                pending.code = "export_failed";
            }
            Mp3MusicDiscsMod.LOGGER.warn("Rejected an invalid music transfer");
        }
    }

    private static void apply(MusicCatalog value, boolean open) {
        if (value == null
                || value.worldId() == null
                || value.worldName() == null
                || value.discs() == null
                || value.discs().size() > 1024
                || value.lootTables() == null
                || value.lootTables().size() > 20000) return;
        if (catalog != null && value.revision() < catalog.revision()) return;
        if (catalog != null && catalog.canManage() && !value.canManage()) {
            boolean closeEditor = editing || pending != null;
            generation++;
            stopShare(pending);
            pending = null;
            editing = false;
            for (var transfer : OUTGOING)
                try {
                    transfer.close();
                } catch (Exception ignored) {
                }
            OUTGOING.clear();
            var client = Minecraft.getInstance();
            if (closeEditor && (client.screen instanceof MusicScreen || client.screen instanceof ModalConfirmationScreen))
                client.setScreen(null);
        }
        catalog = value;
        authoritative = MusicProtocol.JSON.toJson(value);
        runtime = value.discs().stream().map(d -> d.view(CACHE)).collect(java.util.stream.Collectors.toList());
        if (!editing || pending != null) mergeMirror(value);
        if (open) {
            var client = Minecraft.getInstance();
            if (client.getSingleplayerServer() != null)
                client.setScreen(MusicDiscsScreen.fromPauseMenu(client.screen));
            else {
                var screen = editor(client.screen);
                if (screen != null) client.setScreen(screen);
            }
        }
    }

    private static void mergeMirror(MusicCatalog value) {
        if (mirror == null) mirror = new DiscLibraryConfig();
        var previous = mirror.library(value.worldId(), value.worldName());
        Map<String, DiscDefinition> existing = new HashMap<>();
        previous.forEach(d -> existing.put(d.id, d));
        List<DiscDefinition> replacement = new ArrayList<>();
        // Separate mutable editor data from the authoritative runtime snapshot.
        var copy =
                MusicProtocol.JSON.fromJson(MusicProtocol.JSON.toJson(value), MusicCatalog.class);
        for (var entry : copy.discs()) {
            var next = entry.view(CACHE);
            var old = existing.get(next.id);
            if (old != null) {
                DiscDraft.apply(next, old);
                old.source_mp3 = next.source_mp3;
                old.audio_hash = next.audio_hash;
                old.audio_size = next.audio_size;
                old.duration_seconds = next.duration_seconds;
                old.audio_status = next.audio_status;
                old.audio_error = next.audio_error;
                replacement.add(old);
            } else replacement.add(next);
        }
        previous.clear();
        previous.addAll(replacement);
        mirror.revision = value.revision();
    }

    public static Path cached(String hash) {
        Path known = AUDIO.get(hash);
        if (known != null && Files.isRegularFile(known)) return known;
        Path remote = VorbisReader.cached(CACHE, hash);
        if (Files.isRegularFile(remote) && MusicProtocol.hash(hash)) {
            // Hash-check disk cache entries before trusting them in the current connection.
            if (!REQUESTED.containsKey(hash)) {
                REQUESTED.put(hash, System.nanoTime());
                FILES.execute(() -> {
                    try {
                        if (MusicProtocol.digest(remote).equals(hash)) AUDIO.put(hash, remote);
                        else Files.deleteIfExists(remote);
                    } catch (Exception ignored) {
                    } finally {
                        Minecraft.getInstance().execute(() -> REQUESTED.remove(hash));
                    }
                });
            }
            return null;
        }
        for (var disc : DiscLibrary.get())
            if (hash.equals(disc.audio_hash) && !fr.zazac1.mp3musicdiscs.Java8.isBlank(disc.source_mp3)) {
                Path local = java.nio.file.Paths.get(disc.source_mp3);
                if (Files.isRegularFile(local)) {
                    AUDIO.put(hash, local);
                    return local;
                }
            }
        return null;
    }

    public static Path verified(String hash) {
        Path path = AUDIO.get(hash);
        return path != null && Files.isRegularFile(path) ? path : null;
    }

    public static void requestAudio(String hash) {
        if (!MusicProtocol.hash(hash) || !fr.zazac1.mp3musicdiscs.ForgeNetworking.clientCanSend(MusicProtocol.Message.TYPE))
            return;
        long now = System.nanoTime();
        Long last = REQUESTED.get(hash);
        if (last != null && now - last < 10_000_000_000L) return;
        REQUESTED.put(hash, now);
        fr.zazac1.mp3musicdiscs.ForgeNetworking.send(MusicProtocol.message("audio", "hash", hash));
    }

    private static void tick(Minecraft client) {
        for (var entry : new ArrayList<>(INCOMING.entrySet()))
            if (entry.getValue().expired()) {
                entry.getValue().close();
                INCOMING.remove(entry.getKey());
            }
        for (int i = 0; i < 2 && !OUTGOING.isEmpty(); i++)
            try {
                var transfer = OUTGOING.peek();
                var part = transfer.next();
                if (part != null) {
                    fr.zazac1.mp3musicdiscs.ForgeNetworking.send(part);
                    if (pending != null) {
                        pending.sent += part.bytes().length;
                        pending.progressAt = System.nanoTime();
                    }
                }
                if (transfer.done()) {
                    transfer.close();
                    OUTGOING.remove();
                }
            } catch (Exception failure) {
                try {
                    OUTGOING.remove().close();
                } catch (Exception ignored) {
                }
                if (pending != null) {
                    pending.answered = true;
                    pending.code = "transfer_failed";
                    stopShare(pending);
                }
            }
        if (pending != null) {
            Pending value = pending;
            if (value.screen == null) {
                if (value.next == null) value.next = client.screen;
                value.screen = new RemoteOperationScreen(value);
                client.setScreen(value.screen);
            }
            if (value.verifying && !value.answered) value.progressAt = System.nanoTime();
            if ((!value.answered || value.success)
                    && System.nanoTime() - value.progressAt > 60_000_000_000L) {
                value.answered = true;
                value.success = false;
                value.code = "timeout";
                stopShare(value);
            }
            if (value.answered
                    && value.success
                    && catalog != null
                    && catalog.revision() >= value.revision) {
                pending = null;
                if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(value.importId)) {
                    var disc =
                            mirror.library(catalog.worldId(), catalog.worldName()).stream()
                                    .filter(d -> d.id.equals(value.importId))
                                    .findFirst()
                                    .orElse(null);
                    if (disc != null) {
                        client.setScreen(new DiscEditorScreen(value.next, disc, true));
                        return;
                    }
                }
                if (value.next instanceof DiscSharingScreen sharing) {
                    if (value.exportDestination != null)
                        sharing.completed(MusicScreen.text("share.exported").getString());
                    else if (value.share != null)
                        sharing.completed(MusicScreen.text("share.imported").getString());
                    else if (value.recovered >= 0)
                        sharing.completed(
                                MusicScreen.text("share.recovered", value.recovered).getString());
                }
                client.setScreen(value.next);
            }
        }
        DiscAudioPlayer.tick(client);
    }

    static void back(Pending value) {
        if (pending == value) pending = null;
        Minecraft.getInstance().setScreen(value.origin);
    }

    private static void reset() {
        generation++;
        shareLimit = 0;
        stopShare(pending);
        editing = false;
        catalog = null;
        mirror = null;
        runtime = fr.zazac1.mp3musicdiscs.Java8.list();
        authoritative = "";
        pending = null;
        INCOMING.values().forEach(MusicProtocol.Incoming::close);
        INCOMING.clear();
        REQUESTED.clear();
        AUDIO.clear();
        for (var transfer : OUTGOING)
            try {
                transfer.close();
            } catch (Exception ignored) {
            }
        OUTGOING.clear();
        DiscAudioPlayer.clear();
    }

    private ClientMusicNetwork() {}
}
