package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;

class DiscStorageTest {
    @TempDir Path folder;

    Path file() {
        return folder.resolve("mp3musicdiscs.json");
    }

    DiscLibraryConfig config(int count) {
        var value = new DiscLibraryConfig();
        for (int i = 0; i < count; i++) {
            var d = new DiscDefinition();
            d.id = "disc-" + i;
            value.global_library.add(d);
        }
        return value;
    }

    @Test
    void explicitValidatedImportRepairsAnUnreadablePrimaryAndPreservesItsBytes() throws Exception {
        Files.writeString(file(), "damaged original");
        assertFalse(DiscStorage.load(file()).writable());
        DiscStorage.importValidated(file(), config(3));
        assertTrue(DiscStorage.load(file()).writable());
        assertEquals(3, DiscStorage.load(file()).config().global_library.size());
        try (var files = Files.list(folder)) {
            assertTrue(
                    files.anyMatch(p -> {
                        try {
                            return p.getFileName().toString().contains(".unreadable-")
                                    && Files.readString(p).equals("damaged original");
                        } catch (Exception error) {
                            return false;
                        }
                    }));
        }
    }

    @Test
    void explicitImportStillPreservesNewerSchemas() throws Exception {
        String original = "{\"schema_version\":99}";
        Files.writeString(file(), original);
        assertThrows(
                java.io.IOException.class, () -> DiscStorage.importValidated(file(), config(1)));
        assertEquals(original, Files.readString(file()));
    }

    @Test
    void failedExplicitImportDoesNotDestroyTheUnreadableOriginal() throws Exception {
        Files.writeString(file(), "keep original");
        Files.createDirectory(DiscStorage.sibling(file(), ".tmp"));
        assertThrows(
                java.io.IOException.class, () -> DiscStorage.importValidated(file(), config(1)));
        assertEquals("keep original", Files.readString(file()));
    }

    @Test
    void corruptPrimaryRecoversWithoutLosingTheOriginal() throws Exception {
        DiscStorage.save(file(), config(3));
        Files.writeString(file(), "broken bytes");
        var loaded = DiscStorage.load(file());
        assertTrue(loaded.writable());
        assertEquals(3, loaded.config().global_library.size());
        try (var files = Files.list(folder)) {
            assertTrue(
                    files.anyMatch(p -> {
                        try {
                            return p.getFileName().toString().contains(".unreadable-")
                                    && Files.readString(p).equals("broken bytes");
                        } catch (Exception e) {
                            return false;
                        }
                    }));
        }
    }

    @Test
    void missingPrimaryRecoversAndEmptySaveRetainsRicherMirror() throws Exception {
        DiscStorage.save(file(), config(4));
        DiscStorage.save(file(), config(0));
        Files.delete(file());
        assertEquals(4, DiscStorage.load(file()).config().global_library.size());
    }

    @Test
    void futureSchemaIsNeverReplacedEvenWithValidRecovery() throws Exception {
        DiscStorage.save(file(), config(2));
        String future = "{\"schema_version\":99,\"payload\":\"keep\"}";
        Files.writeString(file(), future);
        assertFalse(DiscStorage.load(file()).writable());
        assertThrows(java.io.IOException.class, () -> DiscStorage.save(file(), config(1)));
        assertEquals(future, Files.readString(file()));
    }

    @Test
    void corruptWithoutRecoveryBlocksWrites() throws Exception {
        Files.writeString(file(), "not JSON");
        assertFalse(DiscStorage.load(file()).writable());
        assertThrows(java.io.IOException.class, () -> DiscStorage.save(file(), config(0)));
        assertEquals("not JSON", Files.readString(file()));
    }

    @Test
    void failedTemporaryWritePreservesCommittedBytes() throws Exception {
        DiscStorage.save(file(), config(2));
        String original = Files.readString(file());
        Files.createDirectory(DiscStorage.sibling(file(), ".tmp"));
        assertThrows(java.io.IOException.class, () -> DiscStorage.save(file(), config(0)));
        assertEquals(original, Files.readString(file()));
    }

    @Test
    void boundedHistoryNeverDeletesUnrelatedFiles() throws Exception {
        Files.createDirectories(DiscStorage.history(file()));
        Path unrelated = DiscStorage.history(file()).resolve("personal-notes.json");
        Files.writeString(unrelated, "keep");
        for (int i = 0; i < 27; i++) {
            var c = config(1);
            c.revision = i;
            DiscStorage.save(file(), c);
        }
        try (var files = Files.list(DiscStorage.history(file()))) {
            assertEquals(21, files.count());
        }
        assertEquals("keep", Files.readString(unrelated));
    }

    @Test
    void recoveryAddsMissingIdsAcrossWorldsWithoutOverwritingEdits() throws Exception {
        var old = config(2);
        old.library("world-a", "A").addAll(config(1).global_library);
        DiscStorage.save(file(), old);
        var current = config(1);
        current.global_library.getFirst().name = "My edit";
        assertEquals(2, DiscStorage.recover(file(), current));
        assertEquals("My edit", current.global_library.getFirst().name);
        assertEquals(0, DiscStorage.recover(file(), current));
    }

    @Test
    void unrelatedJsonIsNotAcceptedAsAnEmptyLibrary() {
        assertThrows(RuntimeException.class, () -> DiscStorage.parse("{}"));
    }

    @Test
    void replacementBacksUpPlayablePathsAndLeavesOriginalOnBackupFailure() throws Exception {
        var before = config(1);
        before.global_library.getFirst().source_mp3 = "old.mp3";
        DiscStorage.save(file(), before);
        Files.writeString(DiscStorage.history(file()), "occupied");
        assertThrows(java.io.IOException.class, () -> DiscStorage.importValidated(file(), config(2)));
        assertEquals("old.mp3", DiscStorage.read(file()).global_library.getFirst().source_mp3);
        Files.delete(DiscStorage.history(file()));
        DiscStorage.importValidated(file(), config(2));
        assertEquals("old.mp3", DiscStorage.read(DiscStorage.sibling(file(), ".previous")).global_library.getFirst().source_mp3);
    }
}
