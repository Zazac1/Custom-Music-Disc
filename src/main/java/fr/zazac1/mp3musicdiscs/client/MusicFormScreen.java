package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** Compact inert-parent form, using Custom Recipe's RenameCustomItemScreen geometry. */
abstract class MusicFormScreen extends ModalConfirmationScreen {
    protected String error = "";
    private final int panelHeight;

    MusicFormScreen(Screen parent, String key, int panelHeight) {
        super(MusicScreen.text(key), parent);
        this.panelHeight = panelHeight;
    }

    protected int panelW() {
        return Math.min(360, width - 32);
    }

    protected int panelX() {
        return (width - panelW()) / 2;
    }

    protected int panelY() {
        return (height - panelHeight) / 2;
    }

    protected int fieldX() {
        return panelX() + 16;
    }

    protected int fieldW() {
        return panelW() - 32;
    }

    protected net.minecraft.network.chat.MutableComponent text(String key, Object... args) {
        return MusicScreen.text(key, args);
    }

    protected void footer(String key, Identifier icon, boolean right, Runnable action) {
        int x = width / 2 + (right ? 4 : -104), y = panelY() + panelHeight - 32;
        addRenderableWidget(new MusicIconButton(x, y, 100, 20, text(key), icon, false, action));
    }

    protected String fit(String value, int pixels) {
        if (font.width(value) <= pixels) return value;
        String ellipsis = Character.toString(0x2026);
        return font.plainSubstrByWidth(value, Math.max(0, pixels - font.width(ellipsis)))
                + ellipsis;
    }

    protected abstract void drawForm(GuiGraphicsExtractor g, int mx, int my);

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        renderInertParent(g, delta);
        g.nextStratum();
        g.fill(0, 0, width, height, 0x98000000);
        int x = panelX(), y = panelY(), w = panelW();
        g.fill(x, y, x + w, y + panelHeight, 0xF0181B1E);
        g.outline(x, y, w, panelHeight, 0xFF6E7678);
        g.centeredText(font, title, width / 2, y + 11, MusicScreenStyle.INK);
        drawForm(g, mx, my);
        if (!error.isBlank())
            g.centeredText(
                    font,
                    fit(error, w - 24),
                    width / 2,
                    y + panelHeight - 47,
                    MusicScreenStyle.DANGER);
        super.extractRenderState(g);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        g.extractWithoutMouse(() -> returnScreen.extractBackground(g));
    }
}
