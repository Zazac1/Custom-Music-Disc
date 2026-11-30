package fr.zazac1.mp3musicdiscs.client;

import static org.junit.jupiter.api.Assertions.*;

import fr.zazac1.mp3musicdiscs.DiscPixels;

import org.junit.jupiter.api.Test;

class DiscPaintCanvasTest {
    @Test
    void fastDragsHaveNoGapsAndUndoAsOneStroke() {
        var image = new DiscPaintCanvas(new int[256]);
        image.begin();
        image.draw(0, 0, 0xFF123456, 1);
        image.draw(15, 15, 0xFF123456, 1);
        image.end();
        for (int i = 0; i < 16; i++) assertEquals(0xFF123456, image.colour(i, i));
        image.undo();
        assertArrayEquals(new int[256], image.copy());
        assertFalse(image.canUndo());
        assertTrue(image.canRedo());
        image.redo();
        assertEquals(0xFF123456, image.colour(15, 15));
    }

    @Test
    void leavingTheBoardDoesNotConnectAcrossItOnReentry() {
        var image = new DiscPaintCanvas(new int[256]);
        image.begin();
        image.draw(0, 0, -1, 1);
        image.disconnect();
        image.draw(15, 15, -1, 1);
        image.end();
        assertEquals(0, image.colour(8, 8));
        image.undo();
        assertArrayEquals(new int[256], image.copy());
    }

    @Test
    void largeBrushClipsAtEdgesAndEraserRestoresTransparency() {
        var image = new DiscPaintCanvas(new int[256]);
        image.begin();
        image.draw(0, 0, 0xFFFF0000, 3);
        image.end();
        assertEquals(4, java.util.Arrays.stream(image.copy()).filter(p -> p != 0).count());
        image.begin();
        image.draw(0, 0, 0, 3);
        image.end();
        assertArrayEquals(new int[256], image.copy());
        image.undo();
        assertEquals(0xFFFF0000, image.colour(0, 0));
    }

    @Test
    void fillIsBoundedByFourConnectedColoursAndUndoable() {
        int[] pixels = new int[256];
        for (int y = 0; y < 16; y++) pixels[y * 16 + 8] = 0xFF000000;
        var image = new DiscPaintCanvas(pixels);
        image.fill(0, 0, 0xFFABCDEF);
        assertEquals(0xFFABCDEF, image.colour(7, 15));
        assertEquals(0xFF000000, image.colour(8, 15));
        assertEquals(0, image.colour(9, 15));
        image.undo();
        assertArrayEquals(pixels, image.copy());
    }

    @Test
    void unchangedActionsDoNotConsumeUndoAndEditingInvalidatesRedo() {
        var image = new DiscPaintCanvas(new int[256]);
        image.fill(0, 0, 0);
        assertFalse(image.canUndo());
        image.fill(0, 0, -1);
        image.undo();
        assertTrue(image.canRedo());
        image.begin();
        image.draw(3, 3, 0xFF123456, 1);
        image.end();
        assertFalse(image.canRedo());
    }

    @Test
    void baseResetClearAndSnapshotsDoNotAliasTheImage() {
        int[] pixels = DiscPixels.base();
        var image = new DiscPaintCanvas(pixels);
        pixels[0] = -1;
        assertNotEquals(-1, image.colour(0, 0));
        var copy = image.copy();
        copy[0] = -1;
        assertNotEquals(-1, image.colour(0, 0));
        image.replace(new int[256]);
        assertArrayEquals(new int[256], image.copy());
        image.undo();
        assertArrayEquals(DiscPixels.base(), image.copy());
    }
}
