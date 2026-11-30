package fr.zazac1.mp3musicdiscs.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CompanionShortcutLayoutTest {
    @Test
    void fourCombinationsKeepTheCompanionGapAndCornerMargins() {
        for (boolean recipes : new boolean[] {false, true})
            for (boolean loot : new boolean[] {false, true}) {
                int count = (recipes ? 1 : 0) + (loot ? 1 : 0);
                assertEquals(
                        320 - 40 - count * 24,
                        CompanionShortcutLayout.titleY(320, recipes, loot, false));
                assertEquals(
                        320 - 28 - count * 24, CompanionShortcutLayout.pauseY(320, recipes, loot));
                if (count > 0) {
                    int highestTitle = 320 - 40 - (count - 1) * 24;
                    int highestPause = 320 - 28 - (count - 1) * 24;
                    assertEquals(
                            4,
                            highestTitle
                                    - (CompanionShortcutLayout.titleY(320, recipes, loot, false)
                                            + 20));
                    assertEquals(
                            4,
                            highestPause
                                    - (CompanionShortcutLayout.pauseY(320, recipes, loot) + 20));
                }
            }
        assertEquals(612, CompanionShortcutLayout.x(640));
    }

    @Test
    void modMenuDoesNotLeaveEmptyTitleSlotsWhenCompanionsAreHidden() {
        for (boolean recipes : new boolean[] {false, true})
            for (boolean loot : new boolean[] {false, true})
                assertEquals(280, CompanionShortcutLayout.titleY(320, recipes, loot, true));
    }
}
