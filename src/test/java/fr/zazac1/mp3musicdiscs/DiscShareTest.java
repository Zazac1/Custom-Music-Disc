package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.*;

class DiscShareTest {
    @TempDir Path folder;

    DiscLibraryConfig config() {
        var value = new DiscLibraryConfig();
        var d = new DiscDefinition();
        d.id = "disc-1";
        d.name = "Shared disc";
        value.global_library.add(d);
        return value;
    }

    Path archive(String name, String data) throws Exception {
        Path file = folder.resolve("input.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(data.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return file;
    }

    @Test
    void refusesAmbiguousWorldImportsWithoutChoosingAnEmptyLibrary() {
        var source = new DiscLibraryConfig();
        source.library("a", "A").addAll(config().global_library);
        source.library("b", "B").addAll(config().global_library);
        assertThrows(
                DiscShare.AmbiguousLibraryException.class,
                () -> DiscShare.serverLibrary(source, "other"));
        assertEquals(
                source.world_libraries.get("b"),
                assertDoesNotThrow(() -> DiscShare.serverLibrary(source, "b")));
    }

    @Test
    void choosesGlobalOrTheOnlyWorldAndAllowsAnExplicitEmptyBackup() throws Exception {
        var source = config();
        source.library("a", "A").addAll(config().global_library);
        assertSame(source.global_library, DiscShare.serverLibrary(source, "a"));
        source.global_library.clear();
        assertSame(source.world_libraries.get("a"), DiscShare.serverLibrary(source, "other"));
        assertTrue(DiscShare.serverLibrary(new DiscLibraryConfig(), "world").isEmpty());
    }

    @Test
    void preservesEveryLibraryPixelAndLootFlag() throws Exception {
        var source = config();
        var placement = new DiscDefinition.LootPlacement();
        placement.table = "example:chests/test";
        placement.chance_percent = 37;
        source.global_library.get(0).loot.add(placement);
        source.global_library.get(0).appearance.pixels = new int[256];
        source.global_library.get(0).appearance.pixels[101] = 0xFFFF00FF;
        source.library("world", "My world").addAll(config().global_library);
        Path file = folder.resolve("backup.zip");
        DiscShare.exportTo(source, file);
        var result = DiscShare.read(file);
        assertEquals(2, result.count());
        assertEquals(37, result.config().global_library.get(0).loot.get(0).chance_percent);
        assertEquals(0xFFFF00FF, result.config().global_library.get(0).appearance.pixels[101]);
        assertEquals("My world", result.config().world_names.get("world"));
        assertEquals(
                "", result.install(folder.resolve("audio")).global_library.get(0).source_mp3);
    }

    @Test
    void rejectsTraversalWithoutWritingOutsideTheArchive() throws Exception {
        assertThrows(
                java.io.IOException.class,
                () -> DiscShare.read(archive("../escaped.mp3", "payload")));
        assertFalse(Files.exists(folder.getParent().resolve("escaped.mp3")));
    }

    @Test
    void rejectsMissingManifestAndUnknownFiles() throws Exception {
        assertThrows(
                java.io.IOException.class,
                () -> DiscShare.read(archive("audio/" + fr.zazac1.mp3musicdiscs.Java8.repeat("a", 64) + ".mp3", "invalid")));
        assertThrows(
                java.io.IOException.class, () -> DiscShare.read(archive("unrelated.txt", "data")));
    }

    @Test
    void rejectsWrongProductAndFutureShareFormat() throws Exception {
        String config = DiscStorage.JSON.toJson(config());
        assertThrows(
                java.io.IOException.class,
                () ->
                        DiscShare.read(
                                archive(
                                        "config.json",
                                        "{\"format\":\"othermod-share\",\"share_file_version\":1,\"config\":"
                                                + config
                                                + "}")));
        assertThrows(
                java.io.IOException.class,
                () ->
                        DiscShare.read(
                                archive(
                                        "config.json",
                                        "{\"format\":\"custommusicdisc-share\",\"share_file_version\":2,\"config\":"
                                                + config
                                                + "}")));
    }

    @Test
    void rejectsExternalAudioPathsAndMissingBundledAudio() throws Exception {
        var source = config();
        source.global_library.get(0).source_mp3 = "C:/private/server/file.mp3";
        String manifest =
                "{\"format\":\"custommusicdisc-share\",\"share_file_version\":1,\"config\":"
                        + DiscStorage.JSON.toJson(source)
                        + "}";
        assertThrows(
                java.io.IOException.class, () -> DiscShare.read(archive("config.json", manifest)));
    }

    @Test
    void exportFailurePreservesExistingDestination() throws Exception {
        Path file = folder.resolve("existing.zip");
        fr.zazac1.mp3musicdiscs.Java8.writeString(file, "old bytes");
        var source = config();
        source.global_library.get(0).source_mp3 = folder.resolve("missing.mp3").toString();
        assertThrows(java.io.IOException.class, () -> DiscShare.exportTo(source, file));
        assertEquals("old bytes", fr.zazac1.mp3musicdiscs.Java8.readString(file));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="CMD_PATCH_QA", matches=".+")
    void relocatedModpack() throws Exception {
        Path qa = java.nio.file.Paths.get(System.getenv("CMD_PATCH_QA"));
        var source = new DiscLibraryConfig();
        Path instance = Files.createDirectory(folder.resolve("pack"));
        for (String name : new String[]{"noise.mp3", "noise.ogg"}) {
            var disc = new DiscDefinition();
            disc.id = name.replace('.', '_');
            disc.source_mp3 = Files.copy(qa.resolve(name), instance.resolve(name)).toString();
            disc.audio_hash = MusicProtocol.digest(java.nio.file.Paths.get(disc.source_mp3));
            disc.audio_status = name.endsWith(".ogg") ? "ready" : "mp3_fallback";
            disc.appearance.pixels = new int[256];
            disc.appearance.pixels[5] = 0xffaa3366;
            var loot = new DiscDefinition.LootPlacement();
            loot.table = "example:chests/test";
            loot.enabled = false;
            disc.loot.add(loot);
            source.global_library.add(disc);
        }
        Path archive = qa.resolve("legacy.zip");
        if (!Files.exists(archive)) DiscShare.exportTo(source, archive);
        DiscStorage.save(instance.resolve("config.json"), source);
        Path moved = Files.move(instance, folder.resolve("friend"));
        var broken = DiscStorage.read(moved.resolve("config.json"));
        assertEquals(2, broken.global_library.size());
        for (var disc : broken.global_library) assertFalse(Files.exists(java.nio.file.Paths.get(disc.source_mp3)));
        var installed = DiscShare.read(archive).install(moved.resolve("audio"));
        broken.global_library.get(0).name = "Friend's edit";
        var repaired = ShareImport.plan(broken, installed, true, null, ShareImport.Mode.MERGE);
        assertEquals(2, repaired.result().global_library.size());
        assertEquals("Friend's edit", repaired.result().global_library.get(0).name);
        assertEquals(1, repaired.duplicates());
        for (var disc : repaired.result().global_library) {
            assertEquals(0xffaa3366, disc.appearance.pixels[5]);
            assertEquals(10, disc.loot.get(0).chance_percent);
            assertFalse(disc.loot.get(0).enabled);
            assertEquals("example:chests/test", disc.loot.get(0).table);
            assertEquals(MusicProtocol.digest(moved.resolve(disc.id.replace('_','.'))),
                    AudioConversion.inspect(java.nio.file.Paths.get(disc.source_mp3)).hash());
            assertTrue(disc.isPlayable());
        }
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="CMD_PATCH_QA", matches=".+")
    void largeCollection() throws Exception {
        Path qa = java.nio.file.Paths.get(System.getenv("CMD_PATCH_QA"));
        var source = new DiscLibraryConfig();
        for (int i=1; i<=6; i++) {
            var disc = new DiscDefinition();
            disc.source_mp3 = qa.resolve("noise" + i + ".mp3").toString();
            source.global_library.add(disc);
        }
        Path archive = folder.resolve("music.zip");
        DiscShare.exportTo(source, archive);
        System.out.println("ZIP bytes=" + Files.size(archive) + " heap=" + Runtime.getRuntime().maxMemory());
        assertTrue(Files.size(archive) > 256L * 1024 * 1024);
        var installed = DiscShare.read(archive).install(folder.resolve("audio"));
        assertEquals(6, installed.global_library.stream().map(d -> d.audio_hash).distinct().count());
        for (var disc : installed.global_library)
            assertEquals(disc.audio_hash, MusicProtocol.digest(java.nio.file.Paths.get(disc.source_mp3)));
    }

    @Test
    void mergeTwoBatchesAndKeepBothIdempotently() throws Exception {
        var local = config();
        local.global_library.get(0).name = "Edited here";
        local.library("other", "Other").add(config().global_library.get(0));
        var first = config();
        var second = config();
        second.global_library.get(0).id = "disc-2";
        var preview = ShareImport.plan(local, first, true, null, ShareImport.Mode.MERGE);
        assertEquals(1, preview.conflicts().size());
        assertEquals("Edited here", preview.result().global_library.get(0).name);
        var both = ShareImport.plan(local, first, true, null, ShareImport.Mode.KEEP_BOTH);
        var combined = ShareImport.plan(both.result(), second, true, null, ShareImport.Mode.MERGE);
        var again = ShareImport.plan(combined.result(), first, true, null, ShareImport.Mode.KEEP_BOTH);
        assertEquals(1, again.duplicates());
        assertEquals(0, again.added());
        assertEquals(3, again.result().global_library.stream().map(d -> d.id).distinct().count());
        assertEquals(1, again.result().world_libraries.get("other").size());
        assertEquals(1, local.global_library.size());
        var replaced = ShareImport.plan(again.result(), first, true, null, ShareImport.Mode.REPLACE);
        assertEquals(1, replaced.result().global_library.size());
        assertEquals(1, replaced.result().world_libraries.get("other").size());
    }

    @Test
    void selectedLotFitsEvenWhenAllLocalSavesExceedOneArchive() throws Exception {
        var local = new DiscLibraryConfig();
        for (int i = 0; i < 256; i++) local.library("world-" + i, "Save " + i);
        var source = config();
        source.library("new", "New save").add(source.global_library.get(0));
        var plan = ShareImport.plan(local, source, true, null, ShareImport.Mode.MERGE);
        assertEquals(257, plan.result().world_libraries.size());
        assertThrows(java.io.IOException.class, () -> DiscShare.validate(plan.result()));
        Path file = folder.resolve("many-saves.json");
        DiscStorage.importValidated(file, plan.result());
        assertEquals(257, DiscStorage.read(file).world_libraries.size());
    }

    @Test
    void selectedWorldPreservesGlobalAndOtherWorlds() throws Exception {
        var source = config();
        source.library("world", "A").add(config().global_library.get(0));
        source.library("other", "B").add(config().global_library.get(0));
        var selected = DiscShare.selection(source, Java8.map("world", Java8.set("disc-1")));
        Path archive = folder.resolve("selected.zip");
        DiscShare.exportTo(selected, archive, false, new DiscShare.Progress());
        Path staging;
        try (var prepared = DiscShare.read(archive)) {
            staging = prepared.staging();
            assertFalse(prepared.includeGlobal());
            assertEquals(1, prepared.count());
            var plan = ShareImport.plan(source, prepared.config(), false, null, ShareImport.Mode.REPLACE);
            assertEquals(1, plan.result().global_library.size());
            assertEquals(2, plan.result().world_libraries.size());
            var server = ShareImport.plan(source, prepared.config(), false, "active", ShareImport.Mode.MERGE);
            assertEquals(1, server.result().world_libraries.get("active").size());
            assertEquals(3, server.result().world_libraries.size());
        }
        assertFalse(Files.exists(staging));
    }

    @Test
    void cancellationPreservesDestinationAndCleansStaging() throws Exception {
        Path archive = folder.resolve("existing.zip");
        DiscShare.exportTo(config(), archive);
        String old = MusicProtocol.digest(archive);
        var progress = new DiscShare.Progress();
        progress.cancelled = true;
        assertThrows(java.io.InterruptedIOException.class, () -> DiscShare.exportTo(config(), archive, true, progress));
        assertEquals(old, MusicProtocol.digest(archive));
        var prepared = DiscShare.read(archive);
        assertThrows(java.io.InterruptedIOException.class, () -> prepared.install(folder.resolve("audio"), progress));
        assertFalse(Files.exists(prepared.staging()));
    }

    @Test
    void negotiatedQuotaIncludesExpandedDataWithoutTouchingDestination() throws Exception {
        var source = config();
        source.global_library.get(0).description = fr.zazac1.mp3musicdiscs.Java8.repeat("x", 4096);
        Path archive = folder.resolve("quota.zip");
        DiscShare.exportTo(source, archive);
        long bytes = Files.size(archive);
        assertTrue(bytes < 4096);
        var quota = new DiscShare.Progress(bytes);
        assertThrows(DiscShare.LimitException.class, () -> DiscShare.read(archive, quota));
        assertThrows(DiscShare.LimitException.class, () -> DiscShare.exportTo(source, archive, true, quota));
        assertEquals(bytes, Files.size(archive));
        try (var verified = DiscShare.read(archive)) {
            assertEquals(1, verified.count());
        }
    }

    @Test
    void bundleLimitUsesLongAndIncludesExactBoundary() throws Exception {
        long limit = DiscShare.MAX_BUNDLE;
        DiscShare.checkSize(limit - 1);
        DiscShare.checkSize(limit);
        assertThrows(java.io.IOException.class, () -> DiscShare.checkSize(limit + 1));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="CMD_PATCH_STRESS", matches="1")
    void nearTwoGiBWithRealChunks() throws Exception {
        Path qa = java.nio.file.Paths.get(System.getenv("CMD_PATCH_QA"));
        var source = new DiscLibraryConfig();
        long bytes = 0;
        for (int i = 0; i < 39; i++) {
            Path track = Files.copy(qa.resolve("noise" + (1 + i % 5) + ".mp3"), folder.resolve(i + ".mp3"));
            try (var channel = java.nio.channels.FileChannel.open(track, StandardOpenOption.WRITE)) {
                channel.truncate(channel.size() - (140 + i) * 960L);
            }
            bytes += Files.size(track);
            var disc = new DiscDefinition();
            disc.source_mp3 = track.toString();
            source.global_library.add(disc);
        }
        assertTrue(bytes > (1L << 31) - 1048576 && bytes < (1L << 31));
        Path archive = folder.resolve("stress.zip");
        DiscShare.exportTo(source, archive);
        String digest = MusicProtocol.digest(archive);
        int chunks = 0;
        try (var out = new MusicProtocol.Outbound("share-import", java.util.UUID.randomUUID().toString(),
                "share", digest, archive)) {
            var first = out.next();
            try (var in = new MusicProtocol.Incoming(first, folder, DiscShare.MAX_BUNDLE)) {
                for (var part = first; part != null; part = out.next()) {
                    in.accept(part);
                    chunks++;
                }
                var result = DiscShare.read(in.finish()).install(folder.resolve("restored"));
                assertEquals(39, result.global_library.stream().map(d -> d.audio_hash).distinct().count());
                for (var disc : result.global_library)
                    assertEquals(disc.audio_hash, MusicProtocol.digest(java.nio.file.Paths.get(disc.source_mp3)));
                System.out.println("source=" + bytes + " ZIP=" + Files.size(archive) + " chunks=" + chunks
                        + " heap=" + Runtime.getRuntime().maxMemory() + " digest=" + digest);
            }
        }
    }
}
