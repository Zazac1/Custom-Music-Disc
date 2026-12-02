package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.List;

class MusicCatalogTest {
    @Test
    void publicCatalogueRoundTripsWithoutPrivateSourcePaths() {
        var d = new DiscDefinition();
        d.source_mp3 = "C:/private/server/music.mp3";
        d.audio_ogg = "C:/private/server/music.ogg";
        d.audio_error = "private conversion details";
        var catalogue =
                new MusicCatalog(
                        "world",
                        "World",
                        1,
                        true,
                        List.of(MusicCatalog.Entry.of(d)),
                        List.of("minecraft:chests/simple_dungeon"));
        String json = MusicProtocol.JSON.toJson(catalogue);
        assertFalse(json.contains("private"));
        assertFalse(json.contains("source_mp3"));
        assertTrue(catalogue.fitsProtocol());
        var decoded = MusicProtocol.JSON.fromJson(json, MusicCatalog.class);
        assertEquals("world", decoded.worldId());
        assertEquals("World", decoded.worldName());
        assertEquals(1, decoded.revision());
        assertTrue(decoded.canManage());
        assertEquals(d.id, decoded.discs().get(0).id());
        assertEquals(catalogue.lootTables(), decoded.lootTables());
    }

    @Test
    void checksEncodedUtf8BytesAndLootIdentifiersBeforeCommittingAConfiguration() {
        var d = new DiscDefinition();
        d.description = "音".repeat(1_500_000);
        assertFalse(
                new MusicCatalog(
                                "world",
                                "World",
                                1,
                                true,
                                List.of(MusicCatalog.Entry.of(d)),
                                List.of())
                        .fitsProtocol());
        d.description = "Valid";
        assertFalse(
                new MusicCatalog(
                                "world",
                                "World",
                                1,
                                true,
                                List.of(MusicCatalog.Entry.of(d)),
                                List.of("x".repeat(MusicProtocol.MAX_DOCUMENT)))
                        .fitsProtocol());
    }
}
