package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.ResourceLocation;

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

    protected net.minecraft.util.text.IFormattableTextComponent text(String key, Object... args) {
        return MusicScreen.text(key, args);
    }

    protected void footer(String key, ResourceLocation icon, boolean right, Runnable action) {
        int x = width / 2 + (right ? 4 : -104), y = panelY() + panelHeight - 32;
        addRenderableWidget(new MusicIconButton(x, y, 100, 20, text(key), icon, false, action));
    }

    protected String fit(String value, int pixels) {
        if (font.width(value) <= pixels) return value;
        String ellipsis = Character.toString((char)0x2026);
        return font.plainSubstrByWidth(value, Math.max(0, pixels - font.width(ellipsis)))
                + ellipsis;
    }

    protected abstract void drawForm(GuiGraphics g, int mx, int my);

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        renderInertParent(g, delta);
        g.pose().translate(0, 0, 1);
        g.fill(0, 0, width, height, 0x98000000);
        int x = panelX(), y = panelY(), w = panelW();
        g.fill(x, y, x + w, y + panelHeight, 0xF0181B1E);
        g.renderOutline(x, y, w, panelHeight, 0xFF6E7678);
        g.drawCenteredString(font, title, width / 2, y + 11, MusicScreenStyle.INK);
        drawForm(g, mx, my);
        if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(error))
            g.drawCenteredString(
                    font,
                    fit(error, w - 24),
                    width / 2,
                    y + panelHeight - 47,
                    MusicScreenStyle.DANGER);
        super.render(g, mx, my, delta);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        returnScreen.renderBackground(g.pose());
    }
}
