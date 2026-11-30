package fr.zazac1.mp3musicdiscs;

import java.awt.image.BufferedImage;

import javax.imageio.ImageIO;

/** The same 16x16 ARGB image drives the editor, previews and item components. */
public final class DiscPixels {
    public static final int SIZE = 16;
    public static final int COUNT = SIZE * SIZE;
    private static final int[] BASE = loadBase();

    private DiscPixels() {}

    public static int baseColour(int index) {
        return BASE[index];
    }

    public static int[] base() {
        return BASE.clone();
    }

    public static int colour(DiscDefinition.Appearance appearance, int index) {
        return valid(appearance.pixels) ? appearance.pixels[index] : BASE[index];
    }

    public static int[] copy(DiscDefinition.Appearance appearance) {
        return valid(appearance.pixels) ? appearance.pixels.clone() : base();
    }

    public static boolean valid(int[] pixels) {
        return pixels != null && pixels.length == COUNT;
    }

    public static void normalize(DiscDefinition.Appearance appearance) {
        if (appearance.pixels != null && !valid(appearance.pixels)) appearance.pixels = null;
        if (valid(appearance.pixels)) {
            for (int i = 0; i < COUNT; i++)
                appearance.pixels[i] = opaqueOrClear(appearance.pixels[i]);
        } else if (appearance.disc_color != 0xFF42505B
                || appearance.label_color != 0xFFE7D2A0
                || appearance.zone_color != 0xFF65B8B0
                || !"rings".equals(appearance.pattern)) {
            migrateLegacy(appearance);
        }
    }

    public static int opaqueOrClear(int colour) {
        return colour >>> 24 == 0 ? 0 : 0xFF000000 | colour;
    }

    private static int[] loadBase() {
        try (var input =
                DiscPixels.class.getResourceAsStream(
                        "/assets/mp3musicdiscs/textures/item/paint_base.png")) {
            if (input == null) throw new IllegalStateException("Missing Minecraft disc template");
            BufferedImage image = ImageIO.read(input);
            if (image.getWidth() != SIZE || image.getHeight() != SIZE)
                throw new IllegalStateException("Invalid template size");
            return image.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
        } catch (Exception error) {
            throw new IllegalStateException("Could not load disc painting template", error);
        }
    }

    /** Preserve previously customized colour/pattern discs as editable pixels. */
    private static void migrateLegacy(DiscDefinition.Appearance look) {
        try (var input =
                DiscPixels.class.getResourceAsStream(
                        "/assets/mp3musicdiscs/textures/gui/disc_zone_mask.png")) {
            if (input == null) return;
            BufferedImage mask = ImageIO.read(input);
            int[] pixels = new int[COUNT];
            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++) {
                    int pixel = mask.getRGB(x, y);
                    if (pixel >>> 24 == 0) continue;
                    int colour =
                            switch (pixel & 0xFFFFFF) {
                                case 0x00FFF6 ->
                                        shade(look.disc_color, (x + y) % 3 == 0 ? .72f : .92f);
                                case 0x00FF00 -> shade(look.label_color, .92f);
                                case 0xFF00FF -> {
                                    int dx = x * 2 - SIZE + 1, dy = y * 2 - SIZE + 1;
                                    boolean accent =
                                            switch (look.pattern) {
                                                case "stripes" -> y % 4 == 0;
                                                case "dots" -> x % 4 == 1 && y % 4 == 1;
                                                case "checker" -> ((x / 3 + y / 3) & 1) == 0;
                                                case "gradient" -> y < SIZE / 2;
                                                default ->
                                                        dx * dx + dy * dy > 34
                                                                && dx * dx + dy * dy < 58;
                                            };
                                    yield shade(look.zone_color, accent ? 1.14f : .72f);
                                }
                                default -> 0;
                            };
                    pixels[y * SIZE + x] = colour;
                }
            look.pixels = pixels;
        } catch (Exception error) {
            throw new IllegalStateException("Could not preserve legacy disc appearance", error);
        }
    }

    private static int shade(int colour, float factor) {
        return 0xFF000000
                | Math.min(255, (int) (((colour >>> 16) & 255) * factor)) << 16
                | Math.min(255, (int) (((colour >>> 8) & 255) * factor)) << 8
                | Math.min(255, (int) ((colour & 255) * factor));
    }
}
