package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Only the navigation controls participate in input. The demo screens are never installed or ticked. */
final class TutorialScreen extends MusicScreen {
    private final Screen parent;
    private int step, left, top, boxWidth, boxHeight;
    private MusicScreen demo;
    private AbstractWidget focus;

    TutorialScreen(Screen parent, int step) {
        super("guide.help");
        this.parent = parent;
        this.step = step;
        GuideLauncher.remember(step);
    }

    private Component description() {
        return text("guide.step." + (step + 1));
    }

    @Override
    public Component getNarrationMessage() {
        return text("guide.count", step + 1, GuideState.STEPS).append(" ").append(description());
    }

    private void go(int next) {
        GuideLauncher.remember(next);
        if (next == GuideState.STEPS) {
            minecraft.setScreen(parent);
            return;
        }
        step = next;
        clearAndInit();
    }

    @Override
    protected void init() {
        var disc = new DiscDefinition();
        disc.id = "demo";
        disc.name = "Aurora";
        disc.description = text("guide.example").getString();
        disc.audio_status = "ready";
        demo = switch (step) {
            case 0 -> new ShortcutDemo();
            case 1, 2 -> MusicDiscsScreen.demonstration(this);
            case 3 -> new DiscEditorScreen(this, disc, true);
            case 4 -> new LootConfigurationScreen(this, disc);
            case 5, 6 -> new DiscSharingScreen(this);
            default -> new GuideScreen(this);
        };
        demo.init(minecraft, width, height);
        int target = switch (step) {
            case 2, 3 -> 2;
            case 4, 6 -> 1;
            case 7 -> 4;
            default -> 0;
        };
        focus = (AbstractWidget) demo.children().get(target);
        boxWidth = Math.min(344, width - 16);
        boxHeight = 58 + 11 * font.split(description(), boxWidth - 20).size();
        left = Math.max(8, Math.min(width - boxWidth - 8, focus.x + (focus.getWidth() - boxWidth) / 2));
        int below = focus.y + focus.getHeight() + 8;
        top = below + boxHeight <= height - 4 ? below : Math.max(4, focus.y - boxHeight - 8);
        int w = (boxWidth - 24) / 3, y = top + boxHeight - 27;
        button("guide.prev", left + 8, y, w, () -> go(step - 1)).active = step > 0;
        button(step == GuideState.STEPS - 1 ? "guide.finish" : "guide.next", left + w + 12, y, w, () -> go(step + 1));
        button("guide.quit", left + 2 * w + 16, y, w, this::onClose);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        demo.render(g, -10000, -10000, delta);

        g.pose().pushPose();
        g.pose().translate(0, 0, 1);
        int x = focus.x - 2, y = focus.y - 2;
        int right = x + focus.getWidth() + 4, bottom = y + focus.getHeight() + 4;
        int shade = 0xC0101216;
        g.fill(0, 0, width, y, shade);
        g.fill(0, y, x, bottom, shade);
        g.fill(right, y, width, bottom, shade);
        g.fill(0, bottom, width, height, shade);
        g.renderOutline(x, y, right - x, bottom - y, MusicScreenStyle.ACCENT);
        g.fill(left, top, left + boxWidth, top + boxHeight, 0xFF181B1E);
        g.renderOutline(left, top, boxWidth, boxHeight, MusicScreenStyle.BORDER);
        int arrow = Math.min(left + boxWidth - 8, Math.max(left + 8, (x + right) / 2));
        if (top >= bottom) g.fill(arrow - 1, bottom, arrow + 1, top, MusicScreenStyle.ACCENT);
        else if (top + boxHeight <= y) g.fill(arrow - 1, top + boxHeight, arrow + 1, y, MusicScreenStyle.ACCENT);
        g.drawCenteredString(font, text("guide.count", step + 1, GuideState.STEPS), left + boxWidth / 2, top + 8, MusicScreenStyle.ACCENT);
        int lineY = top + 22;
        for (var line : font.split(description(), boxWidth - 20)) {
            g.drawString(font, line, left + 10, lineY, MusicScreenStyle.INK, false);
            lineY += 11;
        }
        super.render(g, mx, my, delta);

        g.pose().popPose();
    }

    @Override
    public void onClose() {
        GuideLauncher.remember(step);
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        // The demo already drew the background.
    }

    private static final class ShortcutDemo extends MusicScreen {
        ShortcutDemo() { super("title"); }

        @Override
        protected void init() {
            var loader = net.minecraftforge.fml.ModList.get();
            int x = CompanionShortcutLayout.x(width);
            int y = CompanionShortcutLayout.titleY(height, loader.isLoaded("customrecipe"),
                    loader.isLoaded("customloottables"), false);
            addRenderableWidget(Button.builder(fr.zazac1.mp3musicdiscs.Texts.empty(), ignored -> {}).bounds(x, y, 20, 20).build());
            addLegacyRenderable((g, mx, my, delta) -> {

                MusicSprites.draw(g, new ResourceLocation("mp3musicdiscs", "textures/gui/mod_logo.png"),
                        x + 2, y + 2, 16, 16);
            });
        }
    }
}
