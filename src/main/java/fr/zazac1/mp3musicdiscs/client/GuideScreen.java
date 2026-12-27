package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscLibrary;
import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import net.minecraft.client.gui.screen.ConfirmOpenLinkScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;

import java.net.URI;

final class GuideScreen extends MusicScreen {
    static final URI DISCORD = URI.create("https://discord.gg/fw6J3wuNUC");
    private static final String[] TOPICS = {"start", "loot", "sharing", "server", "trouble"};
    private final Screen parent;
    private String topic;
    private int page;

    GuideScreen(Screen parent) {
        super("guide.help");
        this.parent = parent;
    }

    private ITextComponent content() {
        return text("guide." + topic + ".body");
    }

    @Override
    public String getNarrationMessage() {
        return (topic == null ? title : text("guide." + topic).append(" ").append(content())).getString();
    }

    private int rows() { return Math.max(1, (height - 90) / 12); }
    private int lineWidth() { return Math.min(350, width - 48); }

    @Override
    protected void init() {
        int w = Math.min(260, width - 32), x = (width - w) / 2;
        if (topic == null) {
            int y = Math.max(25, (height - 213) / 2);
            int gap = Math.min(25, (height - 55) / 8);
            button("guide.replay", x, y, w, () -> minecraft.setScreen(new TutorialScreen(this, 0)));
            for (String key : TOPICS) {
                y += gap;
                button("guide." + key, x, y, w, () -> {
                    topic = key;
                    page = 0;
                    rebuildWidgets();
                });
            }
            button("pack.title", x, y + gap, w, () -> PackListScreen.open(this)).active = !DiscLibrary.remoteEditing();
            button("guide.discord", x, y + 2 * gap, w,
                    () -> minecraft.setScreen(new ConfirmOpenLinkScreen(approved -> {
                        if (approved) net.minecraft.util.Util.getPlatform().openUri(DISCORD);
                        minecraft.setScreen(this);
                    }, DISCORD.toString(), false)));
        } else {
            int count = font.split(content(), lineWidth()).size();
            page = Math.min(page, Math.max(0, (count - 1) / rows()));
            if (count > rows()) {
                button("guide.prev", x, height - 52, w / 2 - 2, () -> { page--; rebuildWidgets(); }).active = page > 0;
                button("guide.next", x + w / 2 + 2, height - 52, w / 2 - 2, () -> {
                    page++;
                    rebuildWidgets();
                }).active = (page + 1) * rows() < count;
            }
        }
        button("back", x, height - 28, w, this::onClose);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        if (topic == null) heading(g);
        else {
            g.drawCenteredString(font, text("guide." + topic), width / 2, 12, MusicScreenStyle.ACCENT);
            var lines = font.split(content(), lineWidth());
            int left = (width - lineWidth()) / 2;
            MusicScreenStyle.tablePanel(g, left - 10, 26, width - left + 10, height - 58);
            for (int i = page * rows(); i < Math.min(lines.size(), (page + 1) * rows()); i++)
                g.drawString(font, lines.get(i), left, 33 + (i % rows()) * 12, MusicScreenStyle.INK, false);
        }
    }

    @Override
    public void onClose() {
        if (topic != null) {
            topic = null;
            rebuildWidgets();
        } else minecraft.setScreen(parent);
    }
}
