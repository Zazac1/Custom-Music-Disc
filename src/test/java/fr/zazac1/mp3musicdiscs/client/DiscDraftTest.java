package fr.zazac1.mp3musicdiscs.client;

import static org.junit.jupiter.api.Assertions.*;

import fr.zazac1.mp3musicdiscs.DiscDefinition;

import org.junit.jupiter.api.Test;

class DiscDraftTest {
    @Test
    void discardingNestedEditsLeavesTheLibraryUntouched() {
        DiscDefinition saved = new DiscDefinition();
        var placement = new DiscDefinition.LootPlacement();
        placement.table = "minecraft:chests/simple_dungeon";
        saved.loot.add(placement);
        String before = DiscDraft.state(saved);

        DiscDefinition draft = DiscDraft.copy(saved);
        draft.name = "A new name";
        draft.appearance.label_color = 0xFF123456;
        draft.loot.getFirst().enabled = false;
        draft.loot.add(new DiscDefinition.LootPlacement());

        assertEquals(before, DiscDraft.state(saved));
        assertNotEquals(before, DiscDraft.state(draft));
    }

    @Test
    void savingDuringConversionPreservesNewAudioResults() {
        DiscDefinition saved = new DiscDefinition();
        saved.audio_status = "converting";
        DiscDefinition draft = DiscDraft.copy(saved);
        draft.name = "Updated disc";
        draft.appearance.pattern = "checker";
        // Conversion completes after the editor has opened.
        saved.audio_status = "ready";
        saved.source_mp3 = "cache/new.mp3";
        saved.audio_ogg = "cache/new.ogg";
        saved.audio_error = "latest converter message";
        String id = saved.id;
        draft.id = "a draft cannot change the disc identity";

        DiscDraft.apply(draft, saved);

        assertEquals("Updated disc", saved.name);
        assertEquals("checker", saved.appearance.pattern);
        assertEquals(id, saved.id);
        assertEquals("ready", saved.audio_status);
        assertEquals("cache/new.mp3", saved.source_mp3);
        assertEquals("cache/new.ogg", saved.audio_ogg);
        assertEquals("latest converter message", saved.audio_error);
    }

    @Test
    void applyingDoesNotShareMutableStateWithClosedEditor() {
        DiscDefinition saved = new DiscDefinition();
        DiscDefinition draft = DiscDraft.copy(saved);
        draft.loot.add(new DiscDefinition.LootPlacement());
        draft.loot.getFirst().weight = 7;
        DiscDraft.apply(draft, saved);

        draft.appearance.pattern = "dots";
        draft.loot.getFirst().weight = 100;
        draft.loot.clear();

        assertEquals("rings", saved.appearance.pattern);
        assertEquals(1, saved.loot.size());
        assertEquals(7, saved.loot.getFirst().weight);
    }

    @Test
    void backgroundConversionDoesNotTriggerUnsavedChanges() {
        DiscDefinition draft = new DiscDefinition();
        String before = DiscDraft.state(draft);
        draft.audio_status = "ready";
        draft.audio_error = "";
        draft.audio_ogg = "cache/finished.ogg";
        assertEquals(before, DiscDraft.state(draft));

        draft.description = "An actual user edit";
        assertNotEquals(before, DiscDraft.state(draft));
    }
}
