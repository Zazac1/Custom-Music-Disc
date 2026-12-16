package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Inert-parent modal adapted from Custom Loot Tables' SaveChangesScreen. */
final class MusicConfirmationScreen extends ModalConfirmationScreen {
    private final Component message;
    private final Runnable accept, discard;
    private final boolean unsaved;

    MusicConfirmationScreen(
            Screen parent,
            Component title,
            Component message,
            Runnable accept,
            Runnable discard,
            boolean unsaved) {
        super(title, parent);
        this.message = message;
        this.accept = accept;
        this.discard = discard;
        this.unsaved = unsaved;
    }

    static MusicConfirmationScreen unsaved(Screen parent, Runnable save, Runnable discard) {
        return new MusicConfirmationScreen(
                parent,
                MusicScreen.text("unsaved.title"),
                MusicScreen.text("unsaved.message"),
                save,
                discard,
                true);
    }

    private int actionWidth() {
        if (!unsaved) return 100;
        int required =
                Math.max(
                                font.width(MusicScreen.text("save")),
                                Math.max(
                                        font.width(MusicScreen.text("discard")),
                                        font.width(MusicScreen.text("cancel"))))
                        + 12;
        return Math.min(Math.max(64, required), (width - 48) / 3);
    }

    private int panelWidth() {
        return Math.min(width - 24, unsaved ? Math.max(250, actionWidth() * 3 + 36) : 250);
    }

    @Override
    protected void init() {
        int y = height / 2 + (unsaved ? 16 : 25), w = actionWidth();
        int left = (width - (unsaved ? 3 * w + 12 : 2 * w + 8)) / 2;
        addRenderableWidget(
                Button.builder(MusicScreen.text(unsaved ? "save" : "confirm"), b -> accept.run())
                        .bounds(left, y, w, 20)
                        .build());
        if (unsaved)
            addRenderableWidget(
                    Button.builder(MusicScreen.text("discard"), b -> discard.run())
                            .bounds(left + w + 6, y, w, 20)
                            .build());
        addRenderableWidget(
                Button.builder(MusicScreen.text("cancel"), b -> cancelModal())
                        .bounds(left + (unsaved ? 2 * (w + 6) : w + 8), y, w, 20)
                        .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        renderInertParent(g, delta);
        g.nextStratum();
        g.fill(0, 0, width, height, 0x98000000);
        int w = panelWidth(), h = unsaved ? 92 : 110, x = (width - w) / 2, y = (height - h) / 2;
        g.fill(x, y, x + w, y + h, 0xFF181B1E);
        g.outline(x, y, w, h, 0xFF6E7678);
        g.centeredText(font, title, width / 2, y + 12, 0xFFFFFFFF);
        if (unsaved) {
            g.centeredText(font, MusicScreen.text("unsaved.line1"), width / 2, y + 28, 0xFFE0E6E3);
            g.centeredText(
                    font, MusicScreen.text("unsaved.message"), width / 2, y + 40, 0xFFB8C7C1);
        } else {
            int lineY = y + 30;
            for (var line : font.split(message, w - 24)) {
                if (lineY > y + 60) break;
                g.text(font, line, width / 2 - font.width(line) / 2, lineY, 0xFFB8C7C1, false);
                lineY += 10;
            }
        }
        g.horizontalLine(x + 8, x + w - 9, y + h - 40, 0xFF3E4749);
        super.extractRenderState(g);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        g.extractWithoutMouse(() -> returnScreen.extractBackground(g));
    }
}
