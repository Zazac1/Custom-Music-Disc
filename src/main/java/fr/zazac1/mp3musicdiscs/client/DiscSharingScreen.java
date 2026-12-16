package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.nio.file.Path;

/** Same export/import/confirmation flow as the companion configuration screens. */
final class DiscSharingScreen extends MusicScreen {
    private final Screen parent;
    private boolean busy;
    private String notice = "";

    DiscSharingScreen(Screen parent) {
        super("share.title");
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(260, width - 32), x = (width - w) / 2, y = Math.max(40, height / 2 - 55);
        button(
                "share.export",
                x,
                y,
                w,
                () ->
                        DiscFileDialogs.saveZip(
                                "Custom-Music-Disc.zip", this::exportFile, this::failed));
        button(
                "share.import",
                x,
                y + 28,
                w,
                () -> DiscFileDialogs.openZip(this::preview, this::failed));
        button(
                "share.recover",
                x,
                y + 56,
                w,
                () ->
                        minecraft.gui.setScreen(
                                new MusicConfirmationScreen(
                                        this,
                                        text("share.recover"),
                                        text("share.recover_confirm"),
                                        () -> {
                                            minecraft.gui.setScreen(this);
                                            if (DiscLibrary.remoteEditing())
                                                ClientMusicNetwork.recoverShare();
                                            else {
                                                int count = DiscLibrary.recoverMissing();
                                                if (count < 0)
                                                    failed(text("save_failed").getString());
                                                else
                                                    notice =
                                                            text("share.recovered", count)
                                                                    .getString();
                                            }
                                        },
                                        () -> {},
                                        false)));
        button("back", x, y + 96, w, this::onClose);
    }

    void completed(String message) {
        notice = message;
        error = "";
    }

    private void failed(String message) {
        busy = false;
        error = message;
    }

    private void exportFile(Path path) {
        if (!path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip"))
            path = path.resolveSibling(path.getFileName() + ".zip");
        final Path destination = path;
        if (java.nio.file.Files.exists(path))
            minecraft.gui.setScreen(
                    new MusicConfirmationScreen(
                            this,
                            text("share.export"),
                            text("share.overwrite"),
                            () -> {
                                minecraft.gui.setScreen(this);
                                write(destination);
                            },
                            () -> {},
                            false));
        else write(path);
    }

    private void write(Path path) {
        if (DiscLibrary.remoteEditing()) {
            ClientMusicNetwork.exportShare(path);
            return;
        }
        var snapshot = DiscShare.copy(DiscLibrary.config());
        work(
                () -> {
                    DiscShare.exportTo(snapshot, path);
                    return null;
                },
                ignored -> notice = text("share.exported").getString());
    }

    private void preview(Path path) {
        work(
                () -> DiscShare.read(path),
                prepared -> {
                    if (DiscLibrary.remoteEditing())
                        try {
                            DiscShare.serverLibrary(
                                    prepared.config(), ((MusicDiscsScreen) parent).target.id());
                        } catch (DiscShare.AmbiguousLibraryException error) {
                            failed(text("remote.error.ambiguous_library").getString());
                            return;
                        }
                    minecraft.gui.setScreen(
                            new MusicConfirmationScreen(
                                    this,
                                    text("share.import"),
                                    text("share.import_confirm", prepared.count()),
                                    () -> {
                                        minecraft.gui.setScreen(this);
                                        if (DiscLibrary.remoteEditing()) {
                                            ClientMusicNetwork.importShare(path, parent);
                                            return;
                                        }
                                        work(
                                                () ->
                                                        prepared.install(
                                                                DiscLibrary.audioDirectory()),
                                                imported -> {
                                                    boolean saved =
                                                            DiscLibrary.importConfiguration(
                                                                    imported);
                                                    if (saved) {
                                                        WorldDiscAssignments.reload();
                                                        notice = text("share.imported").getString();
                                                    } else failed(text("save_failed").getString());
                                                });
                                    },
                                    () -> {},
                                    false));
                });
    }

    private <T> void work(
            java.util.concurrent.Callable<T> action, java.util.function.Consumer<T> complete) {
        if (busy) return;
        busy = true;
        error = "";
        notice = "";
        var thread =
                new Thread(
                        () -> {
                            try {
                                T value = action.call();
                                minecraft.execute(() -> {
                                    busy = false;
                                    // Revocation or disconnect must not reopen an obsolete editor.
                                    if (minecraft.gui.screen() != this) return;
                                    complete.accept(value);
                                });
                            } catch (Exception error) {
                                minecraft.execute(() ->
                                        failed(
                                                text("share.failed").getString()
                                                        + " "
                                                        + String.valueOf(error.getMessage())));
                            }
                        },
                        "custommusicdisc-share");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void tick() {
        super.tick();
        for (var child : children())
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget)
                widget.active = !busy;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        super.extractRenderState(g);
        heading(g);
        String status = busy ? text("share.working").getString() : notice;
        g.centeredText(
                font, fit(status, width - 24), width / 2, height - 28, MusicScreenStyle.MUTED);
    }

    @Override
    public void onClose() {
        if (!busy) minecraft.gui.setScreen(parent);
    }
}
