package fr.zazac1.mp3musicdiscs.client;

/** Custom Recipe/Custom Loot Tables use 20px buttons separated by 4px. */
public final class CompanionShortcutLayout {
    public static final int BUTTON_SIZE = 20;
    public static final int STEP = 24;

    private CompanionShortcutLayout() {}

    public static int x(int width) {
        return width - 28;
    }

    public static int titleY(int height, boolean recipes, boolean loot, boolean modMenu) {
        // Both companions hide their title shortcuts when Mod Menu is present.
        return height - 40 - STEP * (modMenu ? 0 : count(recipes, loot));
    }

    public static int pauseY(int height, boolean recipes, boolean loot) {
        return height - 28 - STEP * count(recipes, loot);
    }

    private static int count(boolean recipes, boolean loot) {
        return (recipes ? 1 : 0) + (loot ? 1 : 0);
    }
}
