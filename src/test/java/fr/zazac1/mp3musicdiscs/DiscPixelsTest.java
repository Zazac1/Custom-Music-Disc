package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;

import org.junit.jupiter.api.Test;

class DiscPixelsTest {
    @Test
    void minecraftBaseHasTransparentCornersAndIsNotSharedWithCallers() {
        var base = DiscPixels.base();
        assertEquals(256, base.length);
        assertEquals(0, base[0]);
        assertTrue(java.util.Arrays.stream(base).anyMatch(p -> p != 0));
        base[0] = -1;
        assertEquals(0, DiscPixels.base()[0]);
    }

    @Test
    void paintedPixelsSurviveSerializationAndIndependentWorldCopies() {
        var config = new DiscLibraryConfig();
        var source = new DiscDefinition();
        source.appearance.pixels = DiscPixels.base();
        source.appearance.pixels[0] = 0xFFFF0000;
        config.global_library.add(source);
        config.importLibrary("world-a", "A");
        var copy = config.library("world-a", "A").getFirst();
        copy.appearance.pixels[0] = 0;
        assertEquals(0xFFFF0000, source.appearance.pixels[0]);
        var restored = new Gson().fromJson(new Gson().toJson(copy), DiscDefinition.class);
        assertArrayEquals(copy.appearance.pixels, restored.appearance.pixels);
    }

    @Test
    void legacyCustomizedPatternsBecomeEditablePixels() {
        var look = new DiscDefinition.Appearance();
        look.pattern = "checker";
        look.zone_color = 0xFFFF0000;
        DiscPixels.normalize(look);
        assertTrue(DiscPixels.valid(look.pixels));
        assertNotEquals(
                java.util.Arrays.toString(DiscPixels.base()),
                java.util.Arrays.toString(look.pixels));
        var before = look.pixels.clone();
        DiscPixels.normalize(look);
        assertArrayEquals(before, look.pixels);
    }

    @Test
    void malformedPixelsFallBackAndPaintIsEitherOpaqueOrTransparent() {
        var look = new DiscDefinition.Appearance();
        look.pixels = new int[3];
        DiscPixels.normalize(look);
        assertNull(look.pixels);
        look.pixels = new int[256];
        look.pixels[0] = 0x80123456;
        DiscPixels.normalize(look);
        assertEquals(0xFF123456, look.pixels[0]);
        assertEquals(0, look.pixels[1]);
    }
}
