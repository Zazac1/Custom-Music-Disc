package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Native button chrome and input, with one shared, pixel-aligned content layout. */
final class MusicIconButton extends Button {
    private final ResourceLocation icon;
    private final boolean iconOnly;

    MusicIconButton(
            int x,
            int y,
            int w,
            int h,
            Component label,
            ResourceLocation icon,
            boolean iconOnly,
            Runnable action) {
        super(x, y, w, h, label, b -> action.run(), DEFAULT_NARRATION);
        this.icon = icon;
        this.iconOnly = iconOnly;
        setTooltip(Tooltip.create(label));
        setTooltipDelay(java.time.Duration.ofMillis(350));
    }

    record Content(int iconX, int iconY, int iconSize, int textX, int textY, String label) {}

    Content content() {
        var font = Minecraft.getInstance().font;
        int size = icon.equals(MusicSprites.REJECT) || icon.equals(MusicSprites.ACCEPT) ? 18 : 16;
        if (iconOnly)
            return new Content(
                    getX() + (getWidth() - size) / 2,
                    getY() + (getHeight() - size) / 2,
                    size,
                    0,
                    0,
                    "");
        int available = Math.max(0, getWidth() - size - 4 - 8);
        String label = getMessage().getString();
        if (font.width(label) > available) {
            String ellipsis = Character.toString(0x2026);
            label =
                    font.plainSubstrByWidth(label, Math.max(0, available - font.width(ellipsis)))
                            + ellipsis;
        }
        int left = getX() + (getWidth() - size - 4 - font.width(label)) / 2;
        return new Content(
                left,
                getY() + (getHeight() - size) / 2,
                size,
                left + size + 4,
                getY() + (getHeight() - 8) / 2,
                label);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
        Component label = getMessage();
        setMessage(Component.empty());
        super.renderWidget(g, mx, my, delta);
        setMessage(label);
        g.pose().translate(0, 0, 1);
        Content c = content();
        MusicSprites.draw(g, icon, c.iconX(), c.iconY(), c.iconSize(), c.iconSize());
        if (!iconOnly)
            g.drawString(
                    Minecraft.getInstance().font,
                    c.label(),
                    c.textX(),
                    c.textY(),
                    active ? MusicScreenStyle.INK : MusicScreenStyle.DIM,
                    true);
    }
}
