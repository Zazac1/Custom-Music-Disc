package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscPixels;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;

final class DiscPreview {
    static void draw(
            GuiGraphics g, int x, int y, int size, DiscDefinition.Appearance appearance) {
        for (int py = 0; py < 16; py++)
            for (int px = 0; px < 16; px++) {
                int colour = DiscPixels.colour(appearance, py * 16 + px);
                if (colour >>> 24 == 0) continue;
                int left = x + px * size / 16, top = y + py * size / 16;
                g.fill(left, top, x + (px + 1) * size / 16, y + (py + 1) * size / 16, colour);
            }
    }

    private DiscPreview() {}
}
