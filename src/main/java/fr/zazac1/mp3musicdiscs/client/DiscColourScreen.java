package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.IntConsumer;

/** Vanilla dye palette with the same native controls and panel as the other editors. */
final class DiscColourScreen extends MusicFormScreen {
    private static final int[] COLOURS = {
        0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52, 0x9D9D97,
        0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21
    };
    private static final String[] NAMES = {
        "white",
        "orange",
        "magenta",
        "light_blue",
        "yellow",
        "lime",
        "pink",
        "gray",
        "light_gray",
        "cyan",
        "purple",
        "blue",
        "brown",
        "green",
        "red",
        "black"
    };
    private final Screen parent;
    private final IntConsumer apply;
    private String hex;
    private EditBox input;

    DiscColourScreen(Screen parent, int colour, IntConsumer apply) {
        super(parent, "colour_title", 200);
        this.parent = parent;
        this.apply = apply;
        hex = String.format("%06X", colour & 0xFFFFFF);
    }

    @Override
    protected void init() {
        int w = fieldW(), x = fieldX(), y = panelY() + 34, cell = w / 8;
        for (int i = 0; i < COLOURS.length; i++) {
            final int colour = COLOURS[i];
            final String name = NAMES[i];
            int bx = x + (i % 8) * cell, by = y + (i / 8) * 30;
            Button b =
                    addRenderableWidget(
                            Button.builder(
                                            net.minecraft.network.chat.Component.empty(),
                                            btn -> {
                                                hex = String.format("%06X", colour);
                                                input.setValue(hex);
                                            })
                                    .createNarration(supplier -> text("colour." + name))
                                    .bounds(bx, by, cell - 2, 26)
                                    .build());
            b.setTooltip(
                    fr.zazac1.mp3musicdiscs.client.compat.Tooltip.create(text("colour." + name)));
            addLegacyRenderable((g, mx, my, d) ->
                    g.fill(bx + 4, by + 4, bx + cell - 6, by + 22, 0xFF000000 | colour));
        }
        input = new EditBox(font, x, y + 82, w - 40, 20, text("hex_colour"));
        input.setMaxLength(7);
        input.setValue(hex);
        input.setResponder(v -> {
            hex = v;
            error = "";
        });
        addRenderableWidget(input);
        footer("cancel", MusicSprites.REJECT, false, this::cancelModal);
        footer(
                "apply",
                MusicSprites.ACCEPT,
                true,
                () -> {
                    String value = hex.startsWith("#") ? hex.substring(1) : hex;
                    if (!value.matches("[a-fA-F0-9]{6}")) {
                        error = text("invalid_colour").getString();
                        return;
                    }
                    apply.accept(0xFF000000 | Integer.parseInt(value, 16));
                    minecraft.setScreen(parent);
                });
    }

    @Override
    protected void drawForm(fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics g, int mx, int my) {
        int x = fieldX(), y = panelY() + 34;
        g.drawString(font, text("hex_colour"), x, y + 71, MusicScreenStyle.MUTED, true);
        String value = hex.startsWith("#") ? hex.substring(1) : hex;
        if (value.matches("[a-fA-F0-9]{6}")) {
            int colour = 0xFF000000 | Integer.parseInt(value, 16);
            g.fill(x + fieldW() - 32, y + 82, x + fieldW(), y + 102, colour);
            g.renderOutline(x + fieldW() - 32, y + 82, 32, 20, MusicScreenStyle.BORDER);
        }
    }
}
