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
        fr.zazac1.mp3musicdiscs.Java8.writeString(file(), "damaged original");
        assertFalse(DiscStorage.load(file()).writable());
        DiscStorage.importValidated(file(), config(3));
        assertTrue(DiscStorage.load(file()).writable());
        assertEquals(3, DiscStorage.load(file()).config().global_library.size());
        try (var files = Files.list(folder)) {
            assertTrue(
                    files.anyMatch(p -> {
                        try {
                            return p.getFileName().toString().contains(".unreadable-")
                                    && fr.zazac1.mp3musicdiscs.Java8.readString(p).equals("damaged original");
                        } catch (Exception error) {
                            return false;
                        }
                    }));
        }
    }

    @Test
    void explicitImportStillPreservesNewerSchemas() throws Exception {
        String original = "{\"schema_version\":99}";
        fr.zazac1.mp3musicdiscs.Java8.writeString(file(), original);
        assertThrows(
                java.io.IOException.class, () -> DiscStorage.importValidated(file(), config(1)));
        assertEquals(original, fr.zazac1.mp3musicdiscs.Java8.readString(file()));
    }

    @Test
    void failedExplicitImportDoesNotDestroyTheUnreadableOriginal() throws Exception {
        fr.zazac1.mp3musicdiscs.Java8.writeString(file(), "keep original");
        Files.createDirectory(DiscStorage.sibling(file(), ".tmp"));
        assertThrows(
                java.io.IOException.class, () -> DiscStorage.importValidated(file(), config(1)));
        assertEquals("keep original", fr.zazac1.mp3musicdiscs.Java8.readString(file()));
    }

    @Test
    void corruptPrimaryRecoversWithoutLosingTheOriginal() throws Exception {
        DiscStorage.save(file(), config(3));
        fr.zazac1.mp3musicdiscs.Java8.writeString(file(), "broken bytes");
        var loaded = DiscStorage.load(file());
        assertTrue(loaded.writable());
        assertEquals(3, loaded.config().global_library.size());
        try (var files = Files.list(folder)) {
            assertTrue(
                    files.anyMatch(p -> {
                        try {
                            return p.getFileName().toString().contains(".unreadable-")
                                    && fr.zazac1.mp3musicdiscs.Java8.readString(p).equals("broken bytes");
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
        fr.zazac1.mp3musicdiscs.Java8.writeString(file(), future);
        assertFalse(DiscStorage.load(file()).writable());
        assertThrows(java.io.IOException.class, () -> DiscStorage.save(file(), config(1)));
        assertEquals(future, fr.zazac1.mp3musicdiscs.Java8.readString(file()));
    }

    @Test
    void corruptWithoutRecoveryBlocksWrites() throws Exception {
        fr.zazac1.mp3musicdiscs.Java8.writeString(file(), "not JSON");
        assertFalse(DiscStorage.load(file()).writable());
        assertThrows(java.io.IOException.class, () -> DiscStorage.save(file(), config(0)));
        assertEquals("not JSON", fr.zazac1.mp3musicdiscs.Java8.readString(file()));
    }

    @Test
    void failedTemporaryWritePreservesCommittedBytes() throws Exception {
        DiscStorage.save(file(), config(2));
        String original = fr.zazac1.mp3musicdiscs.Java8.readString(file());
        Files.createDirectory(DiscStorage.sibling(file(), ".tmp"));
        assertThrows(java.io.IOException.class, () -> DiscStorage.save(file(), config(0)));
        assertEquals(original, fr.zazac1.mp3musicdiscs.Java8.readString(file()));
    }

    @Test
    void boundedHistoryNeverDeletesUnrelatedFiles() throws Exception {
        Files.createDirectories(DiscStorage.history(file()));
        Path unrelated = DiscStorage.history(file()).resolve("personal-notes.json");
        fr.zazac1.mp3musicdiscs.Java8.writeString(unrelated, "keep");
        for (int i = 0; i < 27; i++) {
            var c = config(1);
            c.revision = i;
            DiscStorage.save(file(), c);
        }
        try (var files = Files.list(DiscStorage.history(file()))) {
            assertEquals(21, files.count());
        }
        assertEquals("keep", fr.zazac1.mp3musicdiscs.Java8.readString(unrelated));
    }

    @Test
    void recoveryAddsMissingIdsAcrossWorldsWithoutOverwritingEdits() throws Exception {
        var old = config(2);
        old.library("world-a", "A").addAll(config(1).global_library);
        DiscStorage.save(file(), old);
        var current = config(1);
        current.global_library.get(0).name = "My edit";
        assertEquals(2, DiscStorage.recover(file(), current));
        assertEquals("My edit", current.global_library.get(0).name);
        assertEquals(0, DiscStorage.recover(file(), current));
    }

    @Test
    void unrelatedJsonIsNotAcceptedAsAnEmptyLibrary() {
        assertThrows(RuntimeException.class, () -> DiscStorage.parse("{}"));
    }

    @Test
    void replacementBacksUpPlayablePathsAndLeavesOriginalOnBackupFailure() throws Exception {
        var before = config(1);
        before.global_library.get(0).source_mp3 = "old.mp3";
        DiscStorage.save(file(), before);
        fr.zazac1.mp3musicdiscs.Java8.writeString(DiscStorage.history(file()), "occupied");
        assertThrows(java.io.IOException.class, () -> DiscStorage.importValidated(file(), config(2)));
        assertEquals("old.mp3", DiscStorage.read(file()).global_library.get(0).source_mp3);
        Files.delete(DiscStorage.history(file()));
        DiscStorage.importValidated(file(), config(2));
        assertEquals("old.mp3", DiscStorage.read(DiscStorage.sibling(file(), ".previous")).global_library.get(0).source_mp3);
    }
}
