package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.List;

class MusicCatalogTest {
    @Test
    void publicCatalogueNeverSerializesPrivateSourcePaths() {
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
    }

    @Test
    void checksEncodedUtf8BytesAndLootResourceLocationsBeforeCommittingAConfiguration() {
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
