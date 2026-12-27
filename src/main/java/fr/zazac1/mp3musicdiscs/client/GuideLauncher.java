package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** One instance-local invitation, followed by at most one pack list once back at the title. */
final class GuideLauncher extends MusicScreen {
    private static GuideState state;
    private static int stable;
    private static boolean invited, checked;
    private static CompletableFuture<List<GuideState.Pack>> scan;
    private final Screen parent;

    private GuideLauncher(Screen parent) {
        super("guide.welcome");
        this.parent = parent;
    }

    static GuideState state() throws IOException {
        if (state == null)
            state = new GuideState(FabricLoader.getInstance().getConfigDir().resolve("custommusicdisc"));
        return state;
    }

    static void remember(int step) {
        try {
            state().step(step);
        } catch (IOException failure) {
            Mp3MusicDiscsMod.LOGGER.warn("Could not save tutorial progress", failure);
        }
    }

    static CompletableFuture<List<GuideState.Pack>> scan(boolean automatic) throws IOException {
        var current = state();
        return CompletableFuture.supplyAsync(() -> {
            try {
                return current.scan(automatic);
            } catch (IOException problem) {
                throw new java.util.concurrent.CompletionException(problem);
            }
        });
    }

    static void tick(Minecraft client) {
        if (checked) return;
        if (!(client.gui.screen() instanceof TitleScreen title) || client.gui.overlay() != null
                || client.getConnection() != null || client.player != null) {
            stable = 0;
            return;
        }
        if (++stable < 40) return;
        try {
            if (!invited) {
                invited = true;
                if (state().step() < GuideState.STEPS) {
                    client.gui.setScreen(new GuideLauncher(title));
                    return;
                }
            }
            if (scan == null) scan = scan(true);
            if (!scan.isDone()) return;
            checked = true;
            if (!scan.join().isEmpty()) client.gui.setScreen(new PackListScreen(title, scan));
        } catch (IOException | RuntimeException error) {
            checked = true;
            Mp3MusicDiscsMod.LOGGER.warn("Could not read Custom Music Disc guide or modpacks", error);
        }
    }

    @Override
    protected void init() {
        int x = width / 2 - 110, y = height / 2;
        int saved = state.step();
        button(saved == 0 ? "guide.start" : "guide.resume", x, y, 220,
                () -> minecraft.gui.setScreen(new TutorialScreen(parent, saved)));
        button("guide.later", x, y + 25, 108, this::onClose);
        button("guide.skip", x + 112, y + 25, 108, () -> {
            remember(GuideState.STEPS);
            onClose();
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        super.extractRenderState(g);
        int y = height / 2 - 66;
        g.centeredText(font, title, width / 2, y, MusicScreenStyle.ACCENT);
        for (var line : font.split(text("guide.invite"), Math.min(290, width - 32)))
            g.centeredText(font, line, width / 2, y += 14, MusicScreenStyle.INK);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
