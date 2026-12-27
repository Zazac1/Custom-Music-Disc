package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

final class PackListScreen extends MusicScreen {
    private final Screen parent;
    private CompletableFuture<List<GuideState.Pack>> future;
    private final List<GuideState.Pack> packs = new ArrayList<>();
    private int index;

    PackListScreen(Screen parent, CompletableFuture<List<GuideState.Pack>> future) {
        super("pack.title");
        this.parent = parent;
        this.future = future;
    }

    static void open(MusicScreen owner) {
        try {
            var next = new PackListScreen(owner, GuideLauncher.scan(false));
            net.minecraft.client.Minecraft.getInstance().gui.setScreen(next);
        } catch (IOException problem) {
            owner.error = text("pack.failed").getString();
        }
    }

    private void decide(String hash, String status) {
        try {
            GuideLauncher.state().decide(hash, status);
            var pack = packs.get(index);
            packs.set(index, new GuideState.Pack(pack.file(), hash, status));
            if (index + 1 < packs.size()) index++;
            rebuildWidgets();
        } catch (IOException problem) {
            error = text("pack.failed").getString();
        }
    }

    @Override
    public void tick() {
        if (future == null || !future.isDone()) return;
        try {
            packs.addAll(future.join());
        } catch (RuntimeException problem) {
            error = text("pack.failed").getString();
        }
        future = null;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int x = width / 2 - 124, y = height / 2 - 8;
        if (!packs.isEmpty()) {
            var pack = packs.get(index);
            button("guide.prev", x, y, 122, () -> { index--; rebuildWidgets(); }).active = index > 0;
            button("guide.next", x + 126, y, 122, () -> { index++; rebuildWidgets(); }).active = index + 1 < packs.size();
            if (!pack.hash().isEmpty()) {
                button("pack.preview", x, y + 24, 248, () -> minecraft.gui.setScreen(
                        new DiscSharingScreen(this, pack.file(), hash -> decide(hash, "installed"))));
                if (!pack.status().equals("installed")) {
                    button("guide.later", x, y + 48, 122, () -> decide(pack.hash(), "later"));
                    button("pack.decline", x + 126, y + 48, 122, () -> decide(pack.hash(), "declined"));
                }
            }
        }
        button("back", x, height - 28, 248, this::onClose);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        super.extractRenderState(g);
        heading(g);
        int y = height / 2 - 66;
        if (packs.isEmpty()) {
            g.centeredText(font, text(future == null ? "pack.empty" : "share.working"), width / 2, y, MusicScreenStyle.MUTED);
            g.centeredText(font, "config/custommusicdisc/modpacks/", width / 2, y + 20, MusicScreenStyle.INK);
        } else {
            var pack = packs.get(index);
            g.centeredText(font, (index + 1) + " / " + packs.size(), width / 2, y, MusicScreenStyle.MUTED);
            g.centeredText(font, fit(pack.file().getFileName().toString(), width - 30), width / 2, y + 17, MusicScreenStyle.ACCENT);
            g.centeredText(font, text("pack." + pack.status()), width / 2, y + 34, MusicScreenStyle.INK);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
