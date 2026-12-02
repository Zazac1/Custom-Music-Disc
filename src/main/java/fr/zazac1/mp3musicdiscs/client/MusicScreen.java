package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

abstract class MusicScreen extends StyledScreen {
    protected String error = "";

    MusicScreen(String key) {
        super(text(key));
    }

    static net.minecraft.network.chat.MutableComponent text(String key, Object... args) {
        return Component.translatable("mp3musicdiscs." + key, args);
    }

    protected Button button(String key, int x, int y, int w, Runnable action) {
        return button(key,x,y,w,20,action);
    }

    protected Button button(String key,int x,int y,int w,int h,Runnable action) {
        return addRenderableWidget(Button.builder(text(key),b->action.run()).bounds(x,y,w,h).build());
    }

    protected Button iconButton(
            String key, ResourceLocation icon, int x, int y, int w, int h, Runnable action) {
        return addRenderableWidget(new MusicIconButton(x, y, w, h, text(key), icon, false, action));
    }

    protected void heading(GuiGraphics g) {
        g.drawCenteredString(font, title, width / 2, 10, MusicScreenStyle.INK);
        if (!error.isBlank())
            g.drawCenteredString(
                    font, fit(error, width - 24), width / 2, errorY(), MusicScreenStyle.DANGER);
    }

    protected int errorY() {
        return height - 43;
    }

    protected String fit(String value, int pixels) {
        if (pixels <= 0) return "";
        String ellipsis = Character.toString(0x2026);
        return font.width(value) <= pixels
                ? value
                : font.plainSubstrByWidth(value, Math.max(0, pixels - font.width(ellipsis)))
                        + ellipsis;
    }

    protected void label(GuiGraphics g, String key, int x, int y) {
        g.drawString(font, text(key), x, y, MusicScreenStyle.MUTED, false);
    }

    protected void tooltip(GuiGraphics g, String value, int mx, int my) {
        drawWrappedTooltip(g, java.util.List.of(Component.literal(value)), mx, my);
    }

    protected boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
