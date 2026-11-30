package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Reference table colours from Custom Recipe and Custom Loot Tables. */
final class MusicScreenStyle {
    static final int INK = 0xFFFFFFFF, MUTED = 0xFFAAAAAA, DIM = 0xFF888888;
    static final int ACCENT = 0xFFFFFF55, TEAL = 0xFF55FF55, DANGER = 0xFFFF5555;
    static final int BORDER = 0xFF6E7678, DIVIDER = 0xFF39433F;

    static void panel(GuiGraphicsExtractor g, int x, int y, int right, int bottom) {
        g.fill(x, y, right, bottom, 0x99141A20);
        g.outline(x, y, right - x, bottom - y, 0xFF40506A);
    }

    static void tablePanel(GuiGraphicsExtractor g, int x, int y, int right, int bottom) {
        g.fill(x, y, right, bottom, 0x99141A20);
        g.outline(x, y, right - x, bottom - y, BORDER);
    }

    private MusicScreenStyle() {}
}
