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
        source.global_library.get(0).appearance.pixels = new int[256];
        source.global_library.get(0).appearance.pixels[101] = 0xFFFF00FF;
        source.library("world", "My world").addAll(config().global_library);
        Path file = folder.resolve("backup.zip");
        DiscShare.exportTo(source, file);
        var result = DiscShare.read(file);
        assertEquals(2, result.count());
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
                () -> DiscShare.read(archive("audio/" + fr.zazac1.mp3musicdiscs.Java8.repeat("a",64) + ".mp3", "invalid")));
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
}
