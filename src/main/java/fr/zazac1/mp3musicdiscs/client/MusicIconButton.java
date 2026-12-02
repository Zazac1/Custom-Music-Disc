package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.Minecraft;
import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;

/** Native button chrome and input, with one shared, pixel-aligned content layout. */
final class MusicIconButton extends Button {
    private final ResourceLocation icon;
    private final boolean iconOnly;

    MusicIconButton(
            int x,
            int y,
            int w,
            int h,
            ITextComponent label,
            ResourceLocation icon,
            boolean iconOnly,
            Runnable action) {
        super(x, y, w, h, label, b -> action.run());
        this.icon = icon;
        this.iconOnly = iconOnly;
        setTooltip(Tooltip.create(label));

    }

    @com.github.bsideup.jabel.Desugar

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
            String ellipsis = Character.toString((char)0x2026);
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
    public void renderButton(com.mojang.blaze3d.matrix.MatrixStack pose, int mx, int my, float delta) {
        GuiGraphics g = new GuiGraphics(pose);
        ITextComponent label = getMessage();
        setMessage(fr.zazac1.mp3musicdiscs.Texts.empty());
        super.renderButton(pose, mx, my, delta);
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
