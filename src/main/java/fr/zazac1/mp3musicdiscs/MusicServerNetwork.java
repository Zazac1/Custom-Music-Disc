package fr.zazac1.mp3musicdiscs;

import com.google.gson.*;

import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Server-authoritative catalogue, revision-checked editing and content-addressed audio. */
public final class MusicServerNetwork {
    private static final Map<UUID, Peer> PEERS = new HashMap<>();
    private static final Set<String> INSPECTING = ConcurrentHashMap.newKeySet();
    private static final ExecutorService INSPECTOR =
            Executors.newSingleThreadExecutor(r -> {
                var t = new Thread(r, "custommusicdisc-audio-inspection");
                t.setDaemon(true);
                return t;
            });
    private static volatile boolean dirty;
    private static int ticks;

    private static final class Peer {
        MusicProtocol.Incoming incoming;
        final Deque<MusicProtocol.Outbound> outgoing = new ArrayDeque<>();
        JsonObject upload;
        long uploadAt;
        String busy = "";
        DiscShare.Progress progress = new DiscShare.Progress();
        long window = System.nanoTime();
        int received, rpcs;

        void cancelShare(String request) {
            if (request.equals(busy)) progress.cancelled = true;
            if (upload != null && "share-import".equals(upload.get("op").getAsString())
                    && request.equals(upload.get("request").getAsString())) {
                if (incoming != null) incoming.close();
                incoming = null;
                upload = null;
            }
            outgoing.removeIf(value -> {
                if (!value.kind.equals("share-export") || !request.equals(value.transfer)) return false;
                try { value.close(); } catch (Exception ignored) {}
                return true;
            });
        }

        void close() {
            progress.cancelled = true;
            if (incoming != null) incoming.close();
            for (var value : outgoing)
                try {
                    value.close();
                } catch (Exception ignored) {
                }
            outgoing.clear();
        }

        boolean permit(int bytes) {
            long now = System.nanoTime();
            if (now - window > 1_000_000_000L) {
                window = now;
                received = 0;
                rpcs = 0;
            }
            received += bytes;
            return received <= 2 * 1024 * 1024;
        }

        boolean rpc() {
            permit(0);
            return ++rpcs <= 30;
        }
    }

    public static void initialize() {
        MusicProtocol.register();
        ServerPlayNetworking.registerGlobalReceiver(
                MusicProtocol.Message.TYPE,
                (payload, context) ->
                        context.server().execute(() -> message(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(
                MusicProtocol.Chunk.TYPE,
                (payload, context) ->
                        context.server().execute(() -> chunk(context.player(), payload)));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> sendCatalog(handler.player, false));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerDiscPlayback.disconnected(handler.player.getUUID());
            var peer = PEERS.remove(handler.player.getUUID());
            if (peer != null) peer.close();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            for (var d : DiscLibrary.get())
                if (d.audio_status.equals("converting")) d.audio_status = "not_converted";
            inspectMissing(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PEERS.values().forEach(Peer::close);
            PEERS.clear();
            INSPECTING.clear();
            ServerDiscPlayback.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(MusicServerNetwork::tick);
    }

    public static boolean supported(ServerPlayer player) {
        try {
            return ServerPlayNetworking.canSend(player, MusicProtocol.Chunk.TYPE)
                    && ServerPlayNetworking.canSend(player, MusicProtocol.Message.TYPE);
        } catch (RuntimeException disconnected) {
            return false;
        }
    }

    public static boolean canManage(ServerPlayer player) {
        return DiscEditorPermissions.canEdit(player);
    }

    public static void permissionsChanged(ServerPlayer player) {
        Peer previous = PEERS.remove(player.getUUID());
        if (previous != null) previous.close();
        sendCatalog(player, false);
    }

    public static void librarySaved() {
        dirty = true;
    }

    public static boolean openEditor(ServerPlayer player) {
        if (!supported(player)) return false;
        sendCatalog(player, true);
        return true;
    }

    public static void send(ServerPlayer player, MusicProtocol.Message message) {
        if (supported(player)) ServerPlayNetworking.send(player, message);
    }

    private static Peer peer(ServerPlayer player) {
        return PEERS.computeIfAbsent(player.getUUID(), id -> new Peer());
    }

    private static void result(ServerPlayer player, String request, boolean success, String code) {
        send(
                player,
                MusicProtocol.message(
                        "result",
                        "request",
                        request,
                        "success",
                        success,
                        "code",
                        code,
                        "revision",
                        DiscLibrary.config().revision));
    }

    private static void message(ServerPlayer player, MusicProtocol.Message payload) {
        if (!supported(player) || !peer(player).rpc()) return;
        try {
            JsonObject message = MusicProtocol.object(payload.json());
            String operation = MusicProtocol.text(message, "op", 24);
            if ((operation.equals("share-import") || operation.equals("share-export"))
                    && (!message.has("version") || message.get("version").getAsInt() != MusicProtocol.SHARE_VERSION)) {
                result(player, MusicProtocol.text(message, "request", 36), false, "share_version");
                return;
            }
            switch (operation) {
                case "hello" -> {
                    send(player, MusicProtocol.message("share-caps", "version", MusicProtocol.SHARE_VERSION,
                            "limit", DiscShare.MAX_BUNDLE));
                    sendCatalog(player, false);
                }
                case "share-cancel" -> peer(player).cancelShare(MusicProtocol.text(message, "request", 36));
                case "editor" -> {
                    if (canManage(player)) sendCatalog(player, true);
                    else result(player, "", false, "permission_denied");
                }
                case "audio" -> {
                    String hash = MusicProtocol.text(message, "hash", 64);
                    if (!MusicProtocol.hash(hash)) return;
                    var disc =
                            DiscLibrary.get().stream()
                                    .filter(d -> hash.equals(d.audio_hash) && d.isPlayable())
                                    .findFirst()
                                    .orElse(null);
                    Peer peer = peer(player);
                    if (disc == null || peer.outgoing.size() >= 5) {
                        send(player, MusicProtocol.message("audio_retry", "hash", hash));
                        return;
                    }
                    if (peer.outgoing.stream()
                            .anyMatch(out -> out.kind.equals("audio") && out.resource.equals(hash)))
                        return;
                    peer.outgoing.add(
                            new MusicProtocol.Outbound(
                                    "audio",
                                    UUID.randomUUID().toString(),
                                    hash,
                                    hash,
                                    Path.of(disc.source_mp3)));
                }
                case "import" -> {
                    String request = MusicProtocol.text(message, "request", 36);
                    UUID.fromString(request);
                    if (!canManage(player)) {
                        result(player, request, false, "permission_denied");
                        return;
                    }
                    Peer peer = peer(player);
                    String id = MusicProtocol.text(message, "id", 64);
                    UUID.fromString(id);
                    String hash = MusicProtocol.text(message, "hash", 64);
                    int size = message.get("size").getAsInt();
                    if (!MusicProtocol.hash(hash)
                            || size < 1
                            || size > MusicProtocol.MAX_AUDIO
                            || peer.upload != null
                            || !peer.busy.isBlank()
                            || DiscLibrary.find(id) != null)
                        throw new IllegalArgumentException("Invalid import");
                    String name = MusicProtocol.text(message, "name", 128);
                    if (name.isBlank()) throw new IllegalArgumentException("Missing name");
                    if (message.get("revision").getAsLong() != DiscLibrary.config().revision) {
                        result(player, request, false, "conflict");
                        sendCatalog(player, false);
                        return;
                    }
                    peer.upload = message;
                    peer.uploadAt = System.nanoTime();
                }
                case "share-export" -> {
                    String request = MusicProtocol.text(message, "request", 36);
                    UUID.fromString(request);
                    if (!canManage(player)) {
                        result(player, request, false, "permission_denied");
                        return;
                    }
                    Peer peer = peer(player);
                    if (peer.outgoing.size() >= 5) throw new IllegalArgumentException("Busy");
                    if (!peer.busy.isBlank()) throw new IllegalArgumentException("Busy");
                    long revision = message.get("revision").getAsLong();
                    if (revision != DiscLibrary.config().revision) {
                        result(player, request, false, "conflict");
                        sendCatalog(player, false);
                        return;
                    }
                    var snapshot = DiscShare.oneLibrary(DiscLibrary.get());
                    long limit = Math.min(DiscShare.MAX_BUNDLE, message.get("limit").getAsLong());
                    String bits = MusicProtocol.text(message, "selection", 1024);
                    if (bits.length() != snapshot.global_library.size() || !bits.matches("[01]*"))
                        throw new IllegalArgumentException("Invalid selection");
                    for (int i = bits.length() - 1; i >= 0; i--)
                        if (bits.charAt(i) == '0') snapshot.global_library.remove(i);
                    var progress = peer.progress = new DiscShare.Progress(limit);
                    var server = player.level().getServer();
                    peer.busy = request;
                    INSPECTOR.execute(() -> {
                        Path file = null;
                        try {
                            file =
                                    Files.createTempFile(
                                            DiscLibrary.audioDirectory(), "share-export-", ".zip");
                            DiscShare.exportTo(snapshot, file, true, progress);
                            var transfer =
                                    new MusicProtocol.Outbound(
                                            "share-export",
                                            request,
                                            "share",
                                            MusicProtocol.digest(file),
                                            file,
                                            true);
                            server.execute(() -> {
                                peer.busy = "";
                                if (progress.cancelled || PEERS.get(player.getUUID()) != peer || !canManage(player)
                                        || revision != DiscLibrary.config().revision) {
                                    if (!progress.cancelled) result(player, request, false, "conflict");
                                    try {
                                        transfer.close();
                                    } catch (Exception ignored) {
                                    }
                                    return;
                                }
                                peer.outgoing.add(transfer);
                            });
                        } catch (Exception error) {
                            if (file != null)
                                try {
                                    Files.deleteIfExists(file);
                                } catch (Exception ignored) {
                                }
                            server.execute(() -> {
                                peer.busy = "";
                                result(player, request, false, error instanceof DiscShare.LimitException ? "share_limit" : "export_failed");
                            });
                        }
                    });
                }
                case "share-import" -> {
                    String request = MusicProtocol.text(message, "request", 36);
                    UUID.fromString(request);
                    if (!canManage(player)) {
                        result(player, request, false, "permission_denied");
                        return;
                    }
                    Peer peer = peer(player);
                    if (!peer.busy.isBlank()
                            || peer.upload != null
                            || message.get("revision").getAsLong()
                                    != DiscLibrary.config().revision) {
                        result(player, request, false, "conflict");
                        sendCatalog(player, false);
                        return;
                    }
                    long bytes = message.get("size").getAsLong();
                    if (bytes < 1 || bytes > DiscShare.MAX_BUNDLE) {
                        result(player, request, false, "share_limit");
                        return;
                    }
                    ShareImport.Mode.valueOf(MusicProtocol.text(message, "mode", 16));
                    if (!MusicProtocol.hash(MusicProtocol.text(message, "hash", 64)))
                        throw new IllegalArgumentException("Invalid share digest");
                    peer.upload = message;
                    peer.uploadAt = System.nanoTime();
                }
                case "recover" -> {
                    String request = MusicProtocol.text(message, "request", 36);
                    if (!canManage(player)) {
                        result(player, request, false, "permission_denied");
                        return;
                    }
                    if (message.get("revision").getAsLong() != DiscLibrary.config().revision) {
                        result(player, request, false, "conflict");
                        sendCatalog(player, false);
                        return;
                    }
                    int count = DiscLibrary.recoverMissing();
                    sendCatalog(player, false);
                    WorldDiscAssignments.reload();
                    send(
                            player,
                            MusicProtocol.message(
                                    "result",
                                    "request",
                                    request,
                                    "success",
                                    count >= 0,
                                    "code",
                                    count >= 0 ? "ok" : "write_failed",
                                    "revision",
                                    DiscLibrary.config().revision,
                                    "added",
                                    count));
                }
                default -> {}
            }
        } catch (Exception invalid) {
            result(player, "", false, "invalid_request");
        }
    }

    private static void chunk(ServerPlayer player, MusicProtocol.Chunk chunk) {
        Peer peer = peer(player);
        if (!canManage(player)) {
            peer.cancelShare(chunk.transfer());
            result(player, chunk.transfer(), false, "permission_denied");
            return;
        }
        try {
            if (!peer.busy.isBlank()) throw new IllegalArgumentException("Busy");
            if (!peer.permit(chunk.bytes().length))
                throw new IllegalArgumentException("Transfer rate exceeded");
            boolean upload = chunk.kind().equals("upload"),
                    save = chunk.kind().equals("save"),
                    share = chunk.kind().equals("share-import");
            if (!upload && !save && !share)
                throw new IllegalArgumentException("Invalid transfer kind");
            if (share
                    && (peer.upload == null
                            || chunk.total() != peer.upload.get("size").getAsLong()
                            || !chunk.digest().equals(peer.upload.get("hash").getAsString())
                            || !"share-import".equals(peer.upload.get("op").getAsString())
                            || !chunk.transfer().equals(peer.upload.get("request").getAsString())))
                throw new IllegalArgumentException("Unsolicited share");
            if (upload
                    && (peer.upload == null
                            || !chunk.transfer().equals(peer.upload.get("request").getAsString())
                            || !chunk.resource().equals(peer.upload.get("id").getAsString())
                            || !chunk.digest().equals(peer.upload.get("hash").getAsString())
                            || chunk.total() != peer.upload.get("size").getAsInt()))
                throw new IllegalArgumentException("Unsolicited upload");
            if (peer.incoming == null)
                peer.incoming =
                        new MusicProtocol.Incoming(
                                chunk,
                                DiscLibrary.audioDirectory().resolve(".incoming"),
                                share
                                        ? DiscShare.MAX_BUNDLE
                                        : upload
                                                ? MusicProtocol.MAX_AUDIO
                                                : MusicProtocol.MAX_DOCUMENT);
            peer.incoming.accept(chunk);
            if (!peer.incoming.done()) return;
            Path file = peer.incoming.finish();
            try {
                if (save)
                    save(player, MusicProtocol.object(Files.readString(file)), chunk.transfer());
                else if (share) {
                    if (peer.upload.get("revision").getAsLong() != DiscLibrary.config().revision) {
                        result(player, chunk.transfer(), false, "conflict");
                        sendCatalog(player, false);
                        return;
                    }
                    var mode = ShareImport.Mode.valueOf(peer.upload.get("mode").getAsString());
                    var progress = peer.progress = new DiscShare.Progress();
                    var existing = DiscShare.copy(DiscLibrary.config());
                    Path staged = file.resolveSibling("share-" + UUID.randomUUID() + ".zip");
                    Files.move(file, staged);
                    String world = WorldDiscAssignments.activeWorldId();
                    long revision = DiscLibrary.config().revision;
                    var server = player.level().getServer();
                    String request = chunk.transfer();
                    peer.busy = request;
                    INSPECTOR.execute(() -> {
                        try {
                            var prepared = DiscShare.read(staged, progress);
                            DiscLibraryConfig imported;
                            try (prepared) {
                                DiscShare.serverLibrary(prepared.config(), world);
                                imported = prepared.install(DiscLibrary.audioDirectory(), progress);
                            }
                            var plan = ShareImport.plan(existing, imported, prepared.includeGlobal(), world, mode);
                            var replacement = plan.result().library(world, null);
                            server.execute(() -> {
                                peer.busy = "";
                                if (progress.cancelled) return;
                                if (PEERS.get(player.getUUID()) != peer || !canManage(player)) {
                                    result(player, request, false, "permission_denied");
                                    return;
                                }
                                if (WorldDiscAssignments.server() != server
                                        || !world.equals(WorldDiscAssignments.activeWorldId())
                                        || revision != DiscLibrary.config().revision) {
                                    result(player, request, false, "conflict");
                                    sendCatalog(player, false);
                                    return;
                                }
                                if (!catalogFor(player, replacement).fitsProtocol()) {
                                    result(player, request, false, "too_large");
                                    return;
                                }
                                boolean saved =
                                        DiscLibrary.change(config -> {
                                            var target =
                                                    config.library(
                                                            world,
                                                            WorldDiscAssignments.activeWorldName());
                                            target.clear();
                                            target.addAll(replacement);
                                        });
                                if (saved) {
                                    refreshInventories(server);
                                    WorldDiscAssignments.reload();
                                }
                                sendCatalog(player, false);
                                result(player, request, saved, saved ? "ok" : "write_failed");
                            });
                        } catch (Exception error) {
                            server.execute(() -> {
                                peer.busy = "";
                                result(
                                        player,
                                        request,
                                        false,
                                        error instanceof DiscShare.AmbiguousLibraryException
                                                ? "ambiguous_library"
                                                : error instanceof DiscShare.LimitException ? "share_limit" : "import_failed");
                            });
                        } finally {
                            try {
                                Files.deleteIfExists(staged);
                            } catch (Exception ignored) {
                            }
                        }
                    });
                } else finishImport(player, peer, file, chunk.transfer());
            } finally {
                peer.incoming.close();
                peer.incoming = null;
                peer.upload = null;
            }
        } catch (Exception invalid) {
            if (peer.incoming != null) peer.incoming.close();
            peer.incoming = null;
            peer.upload = null;
            result(player, chunk.transfer(), false, "invalid_request");
        }
    }

    private static void save(ServerPlayer player, JsonObject message, String request) {
        if (!canManage(player)) {
            result(player, request, false, "permission_denied");
            return;
        }
        String world = MusicProtocol.text(message, "world", 64);
        if (!world.equals(WorldDiscAssignments.activeWorldId())
                || message.get("revision").getAsLong() != DiscLibrary.config().revision) {
            result(player, request, false, "conflict");
            sendCatalog(player, false);
            return;
        }
        MusicCatalog.Entry[] entries =
                MusicProtocol.JSON.fromJson(message.get("discs"), MusicCatalog.Entry[].class);
        if (entries == null || entries.length > 1024)
            throw new IllegalArgumentException("Too many discs");
        Map<String, DiscDefinition> originals = new HashMap<>();
        DiscLibrary.get().forEach(d -> originals.put(d.id, d));
        Set<String> ids = new HashSet<>();
        List<DiscDefinition> replacement = new ArrayList<>();
        for (var entry : entries) {
            DiscDefinition original = originals.get(entry.id());
            if (original == null
                    || !ids.add(entry.id())
                    || entry.name() == null
                    || entry.name().isBlank()
                    || entry.name().length() > 128
                    || entry.description() == null
                    || entry.description().length() > 4096
                    || entry.appearance() == null
                    || entry.loot() == null
                    || entry.loot().size() > 128)
                throw new IllegalArgumentException("Invalid disc");
            var appearance = entry.appearance();
            if (appearance.pixels != null && appearance.pixels.length != 256)
                throw new IllegalArgumentException("Invalid texture");
            for (var placement : entry.loot())
                if (placement == null
                        || placement.table == null
                        || Identifier.tryParse(placement.table) == null
                        || !placement.validChance()
                        || placement.weight < 1
                        || placement.weight > 10000
                        || placement.min_count < 1
                        || placement.max_count < placement.min_count
                        || placement.max_count > 64)
                    throw new IllegalArgumentException("Invalid placement");
            DiscDefinition copy =
                    MusicProtocol.JSON.fromJson(
                            MusicProtocol.JSON.toJson(original), DiscDefinition.class);
            copy.name = entry.name();
            copy.description = entry.description();
            copy.appearance = appearance;
            copy.loot = entry.loot();
            DiscLibrary.normalize(copy);
            replacement.add(copy);
        }
        if (!catalogFor(player, replacement).fitsProtocol()) {
            result(player, request, false, "too_large");
            return;
        }
        boolean saved =
                DiscLibrary.change(config -> {
                    var target = config.library(world, WorldDiscAssignments.activeWorldName());
                    target.clear();
                    target.addAll(replacement);
                });
        if (saved) {
            refreshInventories(player.level().getServer());
            WorldDiscAssignments.reload();
            sendCatalog(player, false);
        }
        result(player, request, saved, saved ? "ok" : "write_failed");
    }

    private static void finishImport(ServerPlayer player, Peer peer, Path file, String request)
            throws Exception {
        JsonObject upload = peer.upload;
        if (!canManage(player)
                || upload.get("revision").getAsLong() != DiscLibrary.config().revision) {
            result(player, request, false, "conflict");
            return;
        }
        if (DiscLibrary.get().size() >= 1024) throw new IllegalArgumentException("Library full");
        String id = upload.get("id").getAsString(), name = upload.get("name").getAsString();
        if (DiscLibrary.find(id) != null) throw new IllegalArgumentException("ID collision");
        String world = WorldDiscAssignments.activeWorldId();
        long revision = DiscLibrary.config().revision;
        var server = player.level().getServer();
        Path staged = Files.createTempFile(DiscLibrary.audioDirectory(), "audio-upload-", ".part");
        Files.copy(file, staged, StandardCopyOption.REPLACE_EXISTING);
        peer.busy = request;
        INSPECTOR.execute(() -> {
            try {
                var info = AudioConversion.inspect(staged);
                Path cached = DiscLibrary.audioDirectory().resolve(info.hash() + VorbisReader.extension(staged));
                if (!Files.isRegularFile(cached)
                        || !MusicProtocol.digest(cached).equals(info.hash()))
                    DiscStorage.move(staged, cached);
                var disc = new DiscDefinition();
                disc.id = id;
                disc.name = name;
                disc.source_mp3 = cached.toAbsolutePath().toString();
                disc.audio_hash = info.hash();
                disc.audio_size = info.size();
                disc.duration_seconds = info.seconds();
                disc.audio_status = cached.toString().endsWith(".ogg") ? "ready" : "mp3_fallback";
                server.execute(() -> {
                    peer.busy = "";
                    if (PEERS.get(player.getUUID()) != peer || !canManage(player)) {
                        result(player, request, false, "permission_denied");
                        return;
                    }
                    if (WorldDiscAssignments.server() != server
                            || !world.equals(WorldDiscAssignments.activeWorldId())
                            || revision != DiscLibrary.config().revision) {
                        result(player, request, false, "conflict");
                        sendCatalog(player, false);
                        return;
                    }
                    if (DiscLibrary.find(id) != null || DiscLibrary.get().size() >= 1024) {
                        result(player, request, false, "invalid_request");
                        return;
                    }
                    var proposed = new ArrayList<>(DiscLibrary.get());
                    proposed.add(disc);
                    if (!catalogFor(player, proposed).fitsProtocol()) {
                        result(player, request, false, "too_large");
                        return;
                    }
                    boolean saved =
                            DiscLibrary.change(config ->
                                    config.library(world, WorldDiscAssignments.activeWorldName())
                                            .add(disc));
                    sendCatalog(player, false);
                    result(player, request, saved, saved ? "ok" : "write_failed");
                });
            } catch (Exception invalid) {
                server.execute(() -> {
                    peer.busy = "";
                    result(player, request, false, "import_failed");
                });
            } finally {
                try {
                    Files.deleteIfExists(staged);
                } catch (Exception ignored) {
                }
            }
        });
    }

    private static MusicCatalog catalogFor(ServerPlayer player, List<DiscDefinition> discs) {
        List<String> tables =
                player.level()
                        .getServer()
                        .reloadableRegistries()
                        .lookup()
                        .lookupOrThrow(Registries.LOOT_TABLE)
                        .listElementIds()
                        .map(key -> key.identifier().toString())
                        .sorted()
                        .toList();
        return new MusicCatalog(
                WorldDiscAssignments.activeWorldId(),
                WorldDiscAssignments.activeWorldName(),
                DiscLibrary.config().revision,
                canManage(player),
                discs.stream().map(MusicCatalog.Entry::of).toList(),
                tables);
    }

    public static void sendCatalog(ServerPlayer player, boolean open) {
        if (!supported(player) || open && !canManage(player)) return;
        try {
            MusicCatalog catalog = catalogFor(player, DiscLibrary.get());
            Peer peer = peer(player);
            String kind = open ? "catalog-open" : "catalog";
            peer.outgoing.removeIf(out -> {
                if (out.kind.equals("catalog") && !out.started()) {
                    try {
                        out.close();
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                return false;
            });
            if (peer.outgoing.size() < 6)
                peer.outgoing.add(
                        new MusicProtocol.Outbound(
                                kind, "catalog", MusicProtocol.JSON.toJson(catalog)));
        } catch (Exception error) {
            result(player, "", false, "catalog_failed");
        }
    }

    private static void refreshInventories(MinecraftServer server) {
        for (var player : server.getPlayerList().getPlayers()) {
            for (var stack : player.getInventory().getNonEquipmentItems()) {
                var d = DiscLibrary.find(DiscStacks.id(stack));
                if (d != null) DiscStacks.applyAppearance(stack, d);
            }
            var d = DiscLibrary.find(DiscStacks.id(player.getOffhandItem()));
            if (d != null) DiscStacks.applyAppearance(player.getOffhandItem(), d);
            player.containerMenu.broadcastChanges();
        }
    }

    private static void inspectMissing(MinecraftServer server) {
        for (var disc : new ArrayList<>(DiscLibrary.get())) {
            if (disc.source_mp3.isBlank()
                    || disc.audio_status.equals("import_failed")
                    || disc.audio_status.equals("converting")) continue;
            if (MusicProtocol.hash(disc.audio_hash)
                    && disc.duration_seconds > 0
                    && disc.isPlayable()) continue;
            String key = disc.id + disc.source_mp3;
            if (!INSPECTING.add(key)) continue;
            INSPECTOR.execute(() -> {
                try {
                    var info = AudioConversion.inspect(Path.of(disc.source_mp3));
                    server.execute(() -> {
                        if (WorldDiscAssignments.server() != server) return;
                        disc.audio_hash = info.hash();
                        disc.audio_size = info.size();
                        disc.duration_seconds = info.seconds();
                        if (!disc.isPlayable()) disc.audio_status = "mp3_fallback";
                        DiscLibrary.audioCompleted(disc);
                    });
                } catch (Exception invalid) {
                    server.execute(() -> {
                        if (WorldDiscAssignments.server() != server) return;
                        disc.audio_status = "import_failed";
                        disc.audio_error = "The cached audio is missing or invalid.";
                        DiscLibrary.audioCompleted(disc);
                    });
                } finally {
                    INSPECTING.remove(key);
                }
            });
        }
    }

    private static void tick(MinecraftServer server) {
        ticks++;
        if (ticks % 20 == 0) inspectMissing(server);
        ServerDiscPlayback.tick(server);
        if (dirty && ticks % 5 == 0) {
            dirty = false;
            refreshInventories(server);
            for (var player : server.getPlayerList().getPlayers()) sendCatalog(player, false);
        }
        for (var player : server.getPlayerList().getPlayers()) {
            Peer peer = PEERS.get(player.getUUID());
            if (peer == null) continue;
            if (!peer.busy.isBlank() && ticks % 20 == 0)
                send(player, MusicProtocol.message("processing", "request", peer.busy));
            if (peer.upload != null
                    && peer.incoming == null
                    && System.nanoTime() - peer.uploadAt > 60_000_000_000L) peer.upload = null;
            if (peer.incoming != null && peer.incoming.expired()) {
                peer.incoming.close();
                peer.incoming = null;
                peer.upload = null;
            }
            for (int i = 0; i < 2 && !peer.outgoing.isEmpty(); i++)
                try {
                    var transfer = peer.outgoing.peek();
                    if (transfer.kind.equals("share-export") && !canManage(player)) {
                        peer.cancelShare(transfer.transfer);
                        result(player, transfer.transfer, false, "permission_denied");
                        continue;
                    }
                    var part = transfer.next();
                    if (part != null) ServerPlayNetworking.send(player, part);
                    if (transfer.done()) {
                        transfer.close();
                        peer.outgoing.remove();
                    }
                } catch (Exception error) {
                    try {
                        peer.outgoing.remove().close();
                    } catch (Exception ignored) {
                    }
                }
        }
    }

    private MusicServerNetwork() {}
}
