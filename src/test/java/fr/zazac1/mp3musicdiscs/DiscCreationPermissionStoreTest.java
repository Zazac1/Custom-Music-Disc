package fr.zazac1.mp3musicdiscs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class DiscCreationPermissionStoreTest {
    @TempDir Path directory;
    private final UUID alice = UUID.fromString("a8cf7f4d-8ca6-46ce-a040-ab69649825db");
    private final UUID bob = UUID.fromString("f9057650-c173-434c-8d55-03862a9a3689");
    private Path file() { return directory.resolve("world/data/custommusicdisc-permissions.json"); }
    private void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    @Test void newWorldStartsWithNoDelegatedAccess() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        assertFalse(store.contains(alice));
        assertTrue(store.entries().isEmpty());
        assertFalse(Files.exists(file()));
    }

    @Test void grantsPersistAcrossRestartUsingUuid() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        assertTrue(store.grant(alice, "Alice"));
        assertFalse(store.grant(alice, "Alice"));
        DiscCreationPermissionStore restarted = DiscCreationPermissionStore.load(file());
        assertTrue(restarted.contains(alice));
        assertFalse(restarted.contains(bob));
        assertEquals("Alice", restarted.entries().get(alice));
    }

    @Test void renameDoesNotCreateAnotherIdentity() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        store.grant(alice, "Alice");
        store.grant(alice, "RenamedAlice");
        assertEquals(1, store.entries().size());
        assertEquals("RenamedAlice", DiscCreationPermissionStore.load(file()).entries().get(alice));
    }

    @Test void revocationPersistsWhileUnrelatedGrantsRemain() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        store.grant(alice, "Alice");
        store.grant(bob, "Bob");
        assertTrue(store.revoke(alice));
        DiscCreationPermissionStore restarted = DiscCreationPermissionStore.load(file());
        assertFalse(restarted.contains(alice));
        assertTrue(restarted.contains(bob));
    }

    @Test void grantsAreIsolatedBetweenWorlds() throws Exception {
        DiscCreationPermissionStore first = DiscCreationPermissionStore.load(file());
        first.grant(alice, "Alice");
        DiscCreationPermissionStore second = DiscCreationPermissionStore.load(directory.resolve("another/data/custommusicdisc-permissions.json"));
        assertFalse(second.contains(alice));
        second.grant(bob, "Bob");
        assertFalse(first.contains(bob));
    }

    @Test void corruptPrimaryNeverRestoresRevokedAccessFromBackup() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        store.grant(alice, "Alice");
        store.revoke(alice);
        assertTrue(Files.exists(file().resolveSibling(file().getFileName()+".previous")));
        write(file(), "{broken");
        assertThrows(IOException.class, () -> DiscCreationPermissionStore.load(file()));
        assertEquals("{broken", new String(Files.readAllBytes(file()), StandardCharsets.UTF_8));
    }

    @Test void futurePermissionSchemaIsPreserved() throws Exception {
        String text = "{\"schema_version\":2,\"creators\":[],\"future\":true}";
        write(file(), text);
        assertThrows(IOException.class, () -> DiscCreationPermissionStore.load(file()));
        assertEquals(text, new String(Files.readAllBytes(file()), StandardCharsets.UTF_8));
    }

    @Test void failedWriteNeverGrantsAccessInMemory() throws Exception {
        Path blocker = directory.resolve("not-a-directory");
        Files.write(blocker, new byte[]{1});
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(blocker.resolve("permissions.json"));
        assertThrows(IOException.class, () -> store.grant(alice, "Alice"));
        assertFalse(store.contains(alice));
        assertArrayEquals(new byte[]{1}, Files.readAllBytes(blocker));
    }

    @Test void externalChangesAreNotSilentlyOverwritten() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        store.grant(alice, "Alice");
        String future = "{\"schema_version\":2,\"creators\":[]}";
        write(file(), future);
        assertThrows(IOException.class, () -> store.grant(bob, "Bob"));
        assertFalse(store.contains(bob));
        assertEquals(future, new String(Files.readAllBytes(file()), StandardCharsets.UTF_8));
    }

    @Test void unknownRevocationDoesNotWriteAndReturnedEntriesCannotGrant() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        assertFalse(store.revoke(alice));
        assertFalse(Files.exists(file()));
        assertThrows(UnsupportedOperationException.class, () -> store.entries().put(alice, "Alice"));
    }

    @Test void duplicateUuidsAreRejected() throws Exception {
        String entry = "{\"uuid\":\""+alice+"\",\"name\":\"Alice\"}";
        write(file(), "{\"schema_version\":1,\"creators\":["+entry+","+entry+"]}");
        assertThrows(IOException.class, () -> DiscCreationPermissionStore.load(file()));
    }

    @Test void invalidPlayerDataIsRejectedBeforeWriting() throws Exception {
        DiscCreationPermissionStore store = DiscCreationPermissionStore.load(file());
        assertThrows(IllegalArgumentException.class, () -> store.grant(null, "Alice"));
        assertThrows(IllegalArgumentException.class, () -> store.grant(alice, ""));
        assertFalse(store.contains(alice));
        assertFalse(Files.exists(file()));
    }
}
