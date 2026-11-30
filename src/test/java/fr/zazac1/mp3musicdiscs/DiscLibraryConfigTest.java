package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

class DiscLibraryConfigTest {
    private DiscLibraryConfig library() {
        var config = new DiscLibraryConfig();
        var disc = new DiscDefinition();
        disc.source_mp3 = "cache/music.mp3";
        var placement = new DiscDefinition.LootPlacement();
        placement.table = "minecraft:chests/simple_dungeon";
        disc.loot.add(placement);
        config.global_library.add(disc);
        return config;
    }

    @Test
    void malformedPlacementsRemainEditableWithoutNullRowsOrTableNames() {
        var disc = new DiscDefinition();
        var missingTable = new DiscDefinition.LootPlacement();
        missingTable.table = null;
        disc.loot = java.util.Arrays.asList(null, missingTable);
        DiscLibrary.normalize(disc);
        assertEquals(1, disc.loot.size());
        assertEquals("", disc.loot.getFirst().table);
        assertDoesNotThrow(
                () -> disc.loot.forEach(p -> p.table.toLowerCase(java.util.Locale.ROOT)));
    }

    @Test
    void importsAreIndependentForEveryWorldAndKeepSharedAudio() {
        var config = library();
        assertEquals(1, config.importLibrary("world-a", "A"));
        assertEquals(1, config.importLibrary("world-b", "B"));
        var a = config.library("world-a", "A").getFirst();
        var b = config.library("world-b", "B").getFirst();
        var global = config.global_library.getFirst();
        assertNotEquals(a.id, b.id);
        assertNotEquals(global.id, a.id);
        assertEquals(global.source_mp3, a.source_mp3);
        a.name = "Changed in A";
        a.loot.getFirst().enabled = false;
        a.appearance.label_color = 123;
        assertNotEquals(a.name, b.name);
        assertNotEquals(a.name, global.name);
        assertTrue(b.loot.getFirst().enabled);
        assertTrue(global.loot.getFirst().enabled);
        assertNotEquals(123, b.appearance.label_color);
        assertEquals(0, config.importLibrary("world-a", "A"));
        assertEquals(0, config.importable("world-a"));
    }

    @Test
    void legacyRecoveryKeepsExistingStackIdsAndRunsOnlyOnce() {
        String legacy = new Gson().toJson(library().global_library);
        var config = DiscLibraryConfig.read(JsonParser.parseString(legacy));
        assertTrue(config.legacy_recovery_pending);
        config.recoverLegacy("world-a", "A");
        assertEquals(
                config.global_library.getFirst().id, config.library("world-a", "A").getFirst().id);
        assertNotSame(config.global_library.getFirst(), config.library("world-a", "A").getFirst());
        config.recoverLegacy("world-b", "B");
        assertTrue(config.library("world-b", "B").isEmpty());
        assertFalse(config.legacy_recovery_pending);
    }

    @Test
    void automaticTemplatesAffectKnownAndFutureWorldsWithoutOverwritingEdits() {
        var config = library();
        config.library("world-a", "A");
        config.global_library.getFirst().all_worlds = true;
        config.synchronizeKnownWorlds();
        var copy = config.library("world-a", "A").getFirst();
        copy.name = "Local change";
        config.synchronizeAutomatic("world-a", "A");
        assertEquals("Local change", copy.name);
        assertEquals(1, config.library("world-a", "A").size());
        assertTrue(config.synchronizeAutomatic("world-b", "B"));
        assertEquals(1, config.library("world-b", "B").size());
        assertFalse(config.synchronizeAutomatic("world-b", "B"));
        config.global_library.getFirst().all_worlds = false;
        config.synchronizeKnownWorlds();
        assertTrue(config.library("world-a", "A").isEmpty());
        assertTrue(config.library("world-b", "B").isEmpty());
    }

    @Test
    void disablingOrDeletingTemplateKeepsManualWorldCopies() {
        var config = library();
        config.importLibrary("world-a", "A");
        config.global_library.getFirst().all_worlds = true;
        config.synchronizeAutomatic("world-a", "A");
        assertEquals(1, config.library("world-a", "A").size());
        assertFalse(config.library("world-a", "A").getFirst().automatic_copy);
        config.global_library.clear();
        config.synchronizeKnownWorlds();
        assertEquals(1, config.library("world-a", "A").size());
    }

    @Test
    void exportAndReloadRetainWorldSettingsAndPreferredTarget() {
        var config = library();
        config.importLibrary("world-a", "A");
        var local = config.library("world-a", "A").getFirst();
        local.name = "A's music";
        var exported = config.exportToLibrary(local);
        assertNotEquals(local.id, exported.id);
        assertFalse(exported.all_worlds);
        assertEquals("", exported.library_source_id);
        exported.loot.getFirst().enabled = false;
        assertTrue(local.loot.getFirst().enabled);
        config.default_editor_target_id = "world-a";
        config.default_editor_target_name = "A";
        var restored = DiscLibraryConfig.read(JsonParser.parseString(new Gson().toJson(config)));
        assertEquals("world-a", restored.default_editor_target_id);
        assertEquals("A's music", restored.library("world-a", "A").getFirst().name);
        assertEquals(2, restored.global_library.size());
        assertTrue(restored.library("world-b", "B").isEmpty());
    }

    @Test
    void malformedOrFutureConfigurationIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> DiscLibraryConfig.read(JsonParser.parseString("null")));
        assertThrows(
                IllegalArgumentException.class,
                () -> DiscLibraryConfig.read(JsonParser.parseString("{\"schema_version\":2}")));
    }

    @Test
    void conversionFinishingAfterImportUpdatesEverySharedAudioCopyOnly() {
        var config = library();
        var source = config.global_library.getFirst();
        source.audio_status = "converting";
        config.importLibrary("world-a", "A");
        config.importLibrary("world-b", "B");
        var unrelated = new DiscDefinition();
        unrelated.source_mp3 = "cache/other.mp3";
        config.library("world-b", "B").add(unrelated);
        source.audio_status = "ready";
        source.audio_ogg = "cache/music.ogg";
        config.updateAudioResult(source);
        assertEquals("ready", config.library("world-a", "A").getFirst().audio_status);
        assertEquals("cache/music.ogg", config.library("world-b", "B").getFirst().audio_ogg);
        assertEquals("not_converted", unrelated.audio_status);
    }
}
