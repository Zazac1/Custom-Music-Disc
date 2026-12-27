package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;

class MusicProtocolTest {
    @TempDir Path folder;

    @Test
    void transfersUnicodeDocumentsAcrossMultiplePacketsAndCleansTemporaryFiles() throws Exception {
        String text = "{\"name\":\"" + fr.zazac1.mp3musicdiscs.Java8.repeat("音楽é", 15000) + "\"}";
        try (var out = new MusicProtocol.Outbound("save", "world", text)) {
            var first = out.next();
            Path temporary;
            try (var in = new MusicProtocol.Incoming(first, folder, MusicProtocol.MAX_DOCUMENT)) {
                temporary = in.file;
                in.accept(first);
                for (MusicProtocol.Chunk part; (part = out.next()) != null; ) in.accept(part);
                assertEquals(text, fr.zazac1.mp3musicdiscs.Java8.readString(in.finish()));
            }
            assertFalse(Files.exists(temporary));
        }
    }

    @Test
    void rejectsOutOfOrderAndSwitchedTransfers() throws Exception {
        try (var out = new MusicProtocol.Outbound("save", "world", fr.zazac1.mp3musicdiscs.Java8.repeat("x", 60000))) {
            var first = out.next();
            var second = out.next();
            try (var in = new MusicProtocol.Incoming(first, folder, MusicProtocol.MAX_DOCUMENT)) {
                assertThrows(java.io.IOException.class, () -> in.accept(second));
                var swapped =
                        new MusicProtocol.Chunk(
                                "upload",
                                first.transfer(),
                                first.resource(),
                                first.digest(),
                                first.total(),
                                first.offset(),
                                first.bytes());
                assertThrows(java.io.IOException.class, () -> in.accept(swapped));
            }
        }
    }

    @Test
    void rejectsCorruptionEvenWhenSizeAndOrderingAreCorrect() throws Exception {
        try (var out = new MusicProtocol.Outbound("save", "world", "original")) {
            var first = out.next();
            first.bytes()[0] ^= 1;
            try (var in = new MusicProtocol.Incoming(first, folder, MusicProtocol.MAX_DOCUMENT)) {
                in.accept(first);
                assertThrows(java.io.IOException.class, in::finish);
            }
        }
    }

    @Test
    void rejectsOversizedTransfersBeforeAllocatingDiskSpace() throws Exception {
        try (var out = new MusicProtocol.Outbound("save", "world", "data")) {
            var first = out.next();
            assertThrows(
                    java.io.IOException.class, () -> new MusicProtocol.Incoming(first, folder, 2));
            try (var files = Files.list(folder)) {
                assertEquals(0, files.count());
            }
        }
    }

    @Test
    void enforcesByteSizeAndNestingLimitsWithoutCountingQuotedBraces() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new MusicProtocol.Outbound(
                                "save", "world", fr.zazac1.mp3musicdiscs.Java8.repeat("音", MusicProtocol.MAX_DOCUMENT / 2)));
        assertThrows(
                IllegalArgumentException.class,
                () -> MusicProtocol.object(fr.zazac1.mp3musicdiscs.Java8.repeat("[", 33) + "0" + fr.zazac1.mp3musicdiscs.Java8.repeat("]", 33)));
        assertEquals(
                fr.zazac1.mp3musicdiscs.Java8.repeat("[", 100),
                MusicProtocol.object("{\"text\":\"" + fr.zazac1.mp3musicdiscs.Java8.repeat("[", 100) + "\"}")
                        .get("text")
                        .getAsString());
    }

    @Test
    void closesAndDeletesOnlyExplicitlyOwnedOutboundFiles() throws Exception {
        Path file = folder.resolve("owned.zip");
        fr.zazac1.mp3musicdiscs.Java8.writeString(file, "payload");
        try (var out =
                new MusicProtocol.Outbound(
                        "share-export",
                        java.util.UUID.randomUUID().toString(),
                        "share",
                        MusicProtocol.digest(file),
                        file,
                        true)) {
            assertTrue(Files.exists(file));
        }
        assertFalse(Files.exists(file));
        fr.zazac1.mp3musicdiscs.Java8.writeString(file, "keep");
        try (var out =
                new MusicProtocol.Outbound(
                        "audio",
                        java.util.UUID.randomUUID().toString(),
                        "audio",
                        MusicProtocol.digest(file),
                        file)) {}
        assertEquals("keep", fr.zazac1.mp3musicdiscs.Java8.readString(file));
    }

    @Test
    void twoGiBHeaderAndInterruptedTransferRespectServerQuota() throws Exception {
        long size = 1L << 31;
        var chunk = new MusicProtocol.Chunk("share-import", java.util.UUID.randomUUID().toString(),
                "share", fr.zazac1.mp3musicdiscs.Java8.repeat("a", 64), size, 0, new byte[128]);
        assertThrows(java.io.IOException.class, () -> new MusicProtocol.Incoming(chunk, folder, size - 1));
        Path file;
        try (var input = new MusicProtocol.Incoming(chunk, folder, size)) {
            file = input.file;
            input.accept(chunk);
            assertFalse(input.done());
            assertThrows(java.io.IOException.class, input::finish);
        }
        assertFalse(Files.exists(file));
    }
}
