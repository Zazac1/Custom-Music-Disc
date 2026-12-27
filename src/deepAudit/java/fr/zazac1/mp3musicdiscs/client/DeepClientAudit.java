package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.*;

import fr.zazac1.mp3musicdiscs.*;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.client.gui.screen.ConnectingScreen;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;

import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;

import java.nio.file.*;
import java.util.*;

public final class DeepClientAudit  {
    private final String role = System.getProperty("cmd.qa.role");
    private int ticks, stable, delay, soundWait;
    private boolean connecting, bootPreview;
    private String last = "";
    private JsonObject pending;
    private String error = "";

    public void onInitializeClient() {
        if (System.getProperty("cmd.qa.mode", "").equals("paint-cold")) return;
        if (System.getProperty("cmd.qa.mode", "").equals("guide")) return;
        var c = DiscLibrary.config();
        c.global_library.clear();
        c.world_libraries.clear();
        var d = new DiscDefinition();
        d.id = "local-track";
        d.name = "Client-only track";
        d.source_mp3 = System.getProperty("cmd.qa.tone");
        c.global_library.add(d);
        DiscLibrary.save();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {if(event.phase==net.minecraftforge.event.TickEvent.Phase.END) tick(Minecraft.getInstance());});
    }

    private void tick(Minecraft client) {
        try {
            if (++ticks > 18000) throw new AssertionError("Client QA timed out");
            if (!connecting) {
                if (client.screen == null || client.getOverlay() != null || ++stable < 40)
                    return;
                // Keep both render surfaces visible: fully occluded GLFW windows may stall driver swaps.
                org.lwjgl.glfw.GLFW.glfwSetWindowPos(client.getWindow().getWindow(),role.equals("op")?8:980,32);
                client.options.renderDistance=2;
                client.options.framerateLimit=30;
                if (Boolean.getBoolean("cmd.qa.paint-before-connect") && !bootPreview) {
                    client.setScreen(
                            new DiscPaintScreen(null, new DiscDefinition.Appearance()));
                    QaEvidence.record(
                            "paint-before-world-join",
                            !((ItemStack) QaEvidence.field(client.screen, "preview"))
                                    .isEmpty(),
                            "Cold title preview initializes before joining the server",
                            true);
                    client.setScreen(new MainMenuScreen());
                    bootPreview = true;
                    return;
                }
                String address = System.getProperty("cmd.qa.address");
                client.setScreen(new ConnectingScreen(
                        new MainMenuScreen(),client,new ServerData("Owned local QA", address, false)));
                connecting = true;
                return;
            }
            if (pending != null) {
                if (--delay > 0) return;
                // The real UI blocks the next action until its result and catalogue arrive.
                // Legacy resource reloads can exceed the old fixed frame delay.
                if (ClientMusicNetwork.pending != null
                        && (!ClientMusicNetwork.pending.answered || ClientMusicNetwork.pending.success)) return;
                String pendingAction=pending.get("action").getAsString();
                int expectedSounds=pendingAction.equals("jukebox-second")?2:pendingAction.equals("jukebox")?1:0;
                if(expectedSounds>0 && DiscAudioPlayer.debugActiveCount()<expectedSounds && ++soundWait<=200)return;
                var result = snapshot(client);
                result.addProperty("audio_start_extra_wait_ticks",soundWait);
                result.addProperty("remote_operation_pending",ClientMusicNetwork.pending!=null);
                result.addProperty("remote_operation_code",ClientMusicNetwork.pending==null?"":ClientMusicNetwork.pending.code);
                result.addProperty("id", pending.get("id").getAsString());
                result.addProperty("error", error);
                if (pending.get("action").getAsString().equals("command")
                        || pending.get("action").getAsString().equals("selector"))
                    capture(client, pending.get("id").getAsString());
                Path response = QaEvidence.ROOT.resolve(role + "-response-" + last + ".json");
                Path temp = response.resolveSibling(response.getFileName() + ".tmp");
                fr.zazac1.mp3musicdiscs.Java8.writeString(
                        temp, new GsonBuilder().setPrettyPrinting().create().toJson(result));
                Files.move(
                        temp,
                        response,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
                boolean finish = pending.get("action").getAsString().equals("finish");
                pending = null;
                if (finish) {
                    client.clearLevel(new MainMenuScreen());
                    client.stop();
                }
                return;
            }
            if (client.player == null || client.level == null) return;
            Path file;
            try (var files = Files.list(QaEvidence.ROOT)) {
                file =
                        files.filter(p ->
                                        p.getFileName()
                                                .toString()
                                                .matches(role + "-action-[0-9]+\\.json"))
                                .max(
                                        java.util.Comparator.comparingInt(p ->
                                                Integer.parseInt(
                                                        p.getFileName()
                                                                .toString()
                                                                .replace(role + "-action-", "")
                                                                .replace(".json", ""))))
                                .orElse(null);
            }
            if (file == null) return;
            JsonObject action = new JsonParser().parse(fr.zazac1.mp3musicdiscs.Java8.readString(file)).getAsJsonObject();
            String id = action.get("id").getAsString();
            if (id.equals(last)) return;
            last = id;
            pending = action;
            error = "";
            soundWait = 0;
            delay = Math.max(35, action.get("times").getAsInt());
            try {
                act(client, action);
            } catch (Throwable e) {
                error = e.toString();
            }
        } catch (Throwable e) {
            QaEvidence.record(
                    "client-harness-exception", false, "Client remains connected", e.toString());
            e.printStackTrace();
            client.stop();
        }
    }

    private void act(Minecraft client, JsonObject action) throws Exception {
        String type = action.get("action").getAsString();
        if (PermissionClientAudit.act(client, action)) return;
        if (client.screen != null && !(client.screen instanceof MainMenuScreen))
            client.screen.onClose();
        Hand hand =
                action.has("offhand") && action.get("offhand").getAsBoolean()
                        ? Hand.OFF_HAND
                        : Hand.MAIN_HAND;
        switch (type) {
            case "edit-save", "delete-upload" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                if (type.equals("edit-save"))
                    home.target.discs().stream()
                                    .filter(d -> d.id.equals("server-track"))
                                    .findFirst()
                                    .orElseThrow(java.util.NoSuchElementException::new)
                                    .name =
                            "Edited on server";
                else
                    DiscLibrary.config()
                            .library(home.target.id(), home.target.name())
                            .removeIf(d -> d.name.equals("tone"));
                if (!DiscLibrary.save()) throw new AssertionError("Remote save did not start");
            }
            case "forged-save", "stale-save", "bad-checksum" -> {
                var list =
                        DiscLibrary.get().stream()
                                .map(d ->
                                        MusicProtocol.JSON.fromJson(
                                                MusicProtocol.JSON.toJson(MusicCatalog.Entry.of(d)),
                                                MusicCatalog.Entry.class))
                                .collect(java.util.stream.Collectors.toList());
                var data = new JsonObject();
                data.addProperty("world", action.get("world").getAsString());
                data.addProperty(
                        "revision",
                        type.equals("stale-save") ? -1 : action.get("revision").getAsLong());
                data.add("discs", MusicProtocol.JSON.toJsonTree(list));
                for (var entry : data.getAsJsonArray("discs"))
                    entry.getAsJsonObject().addProperty("name", "Malicious overwrite");
                try (var transfer =
                        new MusicProtocol.Outbound(
                                "save", action.get("world").getAsString(), data.toString())) {
                    for (MusicProtocol.Chunk part; (part = transfer.next()) != null; ) {
                        if (type.equals("bad-checksum"))
                            part =
                                    new MusicProtocol.Chunk(
                                            part.kind(),
                                            part.transfer(),
                                            part.resource(),
                                            fr.zazac1.mp3musicdiscs.Java8.repeat("0",64),
                                            part.total(),
                                            part.offset(),
                                            part.bytes());
                        ForgeNetworking.send(part);
                    }
                }
            }
            case "upload-invalid" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                Path file = QaEvidence.ROOT.resolve("invalid.mp3");
                fr.zazac1.mp3musicdiscs.Java8.writeString(file, "not an MP3");
                ClientMusicNetwork.importFile(file, home);
            }
            case "upload-audio" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                ClientMusicNetwork.importFile(java.nio.file.Paths.get(System.getProperty("cmd.qa.tone")), home);
            }
            case "share-export" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                ClientMusicNetwork.exportShare(QaEvidence.ROOT.resolve("operator-share.zip"));
            }
            case "share-ambiguous" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                var prepared = DiscShare.read(QaEvidence.ROOT.resolve("operator-share.zip"));
                var imported = prepared.install(QaEvidence.ROOT.resolve("share-audio"));
                imported.library("first", "First").addAll(imported.global_library);
                imported.library("second", "Second").addAll(imported.global_library);
                imported.global_library.clear();
                Path file = QaEvidence.ROOT.resolve("operator-ambiguous.zip");
                DiscShare.exportTo(imported, file);
                ClientMusicNetwork.importShare(file, home);
            }
            case "share-import" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                var prepared = DiscShare.read(QaEvidence.ROOT.resolve("operator-share.zip"));
                var imported = prepared.install(QaEvidence.ROOT.resolve("share-audio"));
                imported.global_library.stream()
                                .filter(d -> d.id.equals("server-track"))
                                .findFirst()
                                .orElseThrow(java.util.NoSuchElementException::new)
                                .name =
                        "Imported share track";
                Path file = QaEvidence.ROOT.resolve("operator-edited.zip");
                DiscShare.exportTo(imported, file);
                ClientMusicNetwork.importShare(file, home);
            }
            case "recover" -> {
                var home = ClientMusicNetwork.editor(client.screen);
                client.setScreen(home);
                ClientMusicNetwork.recoverShare();
            }
            case "paint-preview" ->
                    client.setScreen(
                            new DiscPaintScreen(
                                    null,
                                    DiscDraft.copy(
                                            DiscLibrary.get().get(0).appearance,
                                            DiscDefinition.Appearance.class)));
            case "command" ->
                    client.player.chat("/"+(action.has("command") ? action.get("command").getAsString() : "custommusicdisc"));
            case "selector" -> client.gameMode.useItem(client.player, client.level, hand);
            case "select" -> {
                int times = action.has("times") ? action.get("times").getAsInt() : 1;
                for (int i = 0; i < times; i++)
                    ForgeNetworking.send(
                            new DiscSelectionPayload(
                                    action.get("disc").getAsString(),
                                    hand == Hand.OFF_HAND));
            }
            case "load-audio" -> {
                try {
                    Class.forName("fr.zazac1.mp3musicdiscs.client.ClientMusicNetwork");
                    break;
                } catch (ClassNotFoundException legacy) {
                }
                var d = new DiscDefinition();
                d.id = "server-track";
                d.name = "QA local override " + role;
                d.source_mp3 = System.getProperty("cmd.qa.tone");
                d.audio_status = "ready";
                DiscLibrary.config().global_library.add(d);
                DiscLibrary.save();
            }
            case "jukebox", "jukebox-second" -> {
                int x = type.equals("jukebox-second") ? 1 : 0;
                client.gameMode.useItemOn(
                        client.player,
                        client.level,
                        hand,
                        new BlockRayTraceResult(
                                new Vector3d(x + 0.5, 65.5, 0.5),
                                Direction.UP,
                                new BlockPos(x, 65, 0),
                                false));
            }
            case "probe", "finish", "wait-audio-end" -> {}
            default -> throw new IllegalArgumentException(type);
        }
    }

    private JsonObject snapshot(Minecraft client) throws Exception {
        var result = new JsonObject();
        result.addProperty("editor_access", ClientMusicNetwork.canOpenEditor());
        result.addProperty("editor_editing", DiscLibrary.remoteEditing());
        var screen = client.screen;
        result.addProperty("screen", screen == null ? "world" : screen.getClass().getSimpleName());
        Object engine=QaEvidence.field(client.getSoundManager(),"soundEngine");
        Map<?,?> channels=(Map<?,?>)QaEvidence.field(engine,"instanceToChannel");
        result.addProperty("native_audio_channels",channels.keySet().stream()
                .filter(sound->sound.getClass().getName().equals("fr.zazac1.mp3musicdiscs.client.DiscAudioPlayer$RuntimeSound")).count());
        result.addProperty("active_world", WorldDiscAssignments.activeWorldId());
        if (screen instanceof DiscPaintScreen) {
            var preview = (ItemStack) QaEvidence.field(screen, "preview");
            result.addProperty(
                    "preview_has_jukebox_defaults",
                    !preview.isEmpty() && preview.getItem() instanceof net.minecraft.item.MusicDiscItem);
            result.addProperty(
                    "preview_has_painted_model",
                    preview.getTag() != null && DiscStacks.pixels(preview).length == 256);
        }
        if (screen instanceof MusicDiscsScreen home) {
            result.addProperty("target", home.target.id());
            result.addProperty("loot_allowed", home.allowLootConfiguration);
        }
        if (screen instanceof DiscSelectionScreen list) {
            var ids = new JsonArray();
            list.library().forEach(d -> ids.add(d.id));
            result.add("selector_ids", ids);
        }
        if (client.player != null) {
            result.addProperty("main", DiscStacks.id(client.player.getMainHandItem()));
            result.addProperty("off", DiscStacks.id(client.player.getOffhandItem()));
            result.addProperty(
                    "main_name", client.player.getMainHandItem().getHoverName().getString());
        }
        var cls = Class.forName("fr.zazac1.mp3musicdiscs.client.DiscAudioPlayer");
        try {
            int active = ((Number) cls.getMethod("debugActiveCount").invoke(null)).intValue();
            result.addProperty("audio_player_active", active > 0);
            result.addProperty(
                    "audio_position", String.valueOf(cls.getMethod("debugPositions").invoke(null)));
            result.addProperty("audio_playback_threads", active);
        } catch (NoSuchMethodException legacy) {
            var playing = cls.getDeclaredField("activePlayer");
            playing.setAccessible(true);
            result.addProperty("audio_player_active", playing.get(null) != null);
            var position = cls.getDeclaredField("playingPosition");
            position.setAccessible(true);
            result.addProperty("audio_position", String.valueOf(position.get(null)));
            result.addProperty(
                    "audio_playback_threads",
                    Thread.getAllStackTraces().keySet().stream()
                            .filter(t ->
                                    t.isAlive() && t.getName().equals("mp3musicdiscs-playback"))
                            .count());
        }
        var serverTrack =
                DiscLibrary.get().stream()
                        .filter(d -> d.id.equals("server-track"))
                        .findFirst()
                        .orElse(null);
        result.addProperty("runtime_name", serverTrack == null ? "" : serverTrack.name);
        try (var decoded = new Mp3AudioStream(java.nio.file.Paths.get(System.getProperty("cmd.qa.tone")), 0)) {
            result.addProperty("decoded_channels", decoded.getFormat().getChannels());
            var pcm = decoded.read(4096);
            result.addProperty("decoded_pcm_bytes", pcm.remaining());
            org.lwjgl.system.MemoryUtil.memFree(pcm);
        }
        result.addProperty(
                "local_audio_file_exists",
                Files.isRegularFile(java.nio.file.Paths.get(System.getProperty("cmd.qa.tone"))));
        return result;
    }

    private void capture(Minecraft client, String id) throws Exception {
        String name = "network-" + role + "-" + id + ".png";
        Path source = client.gameDirectory.toPath().resolve("screenshots").resolve(name);
        Files.createDirectories(source.getParent());
        Files.deleteIfExists(source);
        ScreenShotHelper.grab(
                client.gameDirectory,
                name,
                client.getWindow().getWidth(),client.getWindow().getHeight(),client.getMainRenderTarget(),
                message -> {
                    try {
                        Files.copy(
                                source,
                                QaEvidence.ROOT.resolve(name),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
    }
}
