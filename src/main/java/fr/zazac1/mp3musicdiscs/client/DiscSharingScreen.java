package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;
import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import net.minecraft.client.gui.screen.Screen;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.util.text.ITextComponent;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

final class DiscSharingScreen extends MusicScreen {
    private final Screen parent;
    private DiscShare.Progress progress;
    private DiscShare.Prepared prepared;
    private DiscLibraryConfig snapshot;
    private ShareImport.Preview preview;
    private Path archive;
    private String world;
    private int conflict;
    private boolean replacing;
    private String notice = "";
    private Path automatic;
    private final Consumer<String> installed;

    DiscSharingScreen(Screen parent) {
        this(parent, null, null);
    }

    DiscSharingScreen(Screen parent, Path pack, Consumer<String> installed) {
        super("share.title");
        this.parent = parent;
        this.automatic = pack;
        this.installed = installed;
    }

    @Override
    protected void init() {
        int w = Math.min(280, width - 32), x = (width - w) / 2, y = Math.max(28, height / 2 - 80);
        if (progress != null) {
            button("cancel", x, height - 33, w, this::onClose);
        } else if (prepared != null) {
            int bottom = height - 28;
            if (replacing) {
                button("confirm", x, bottom - 25, w, () -> commit(ShareImport.Mode.REPLACE));
                button("cancel", x, bottom, w, this::onClose);
            } else {
                if (!preview.conflicts().isEmpty()) {
                    var conflicts = button("share.conflicts", x, bottom - 102, w, () -> {
                        conflict = (conflict + 1) % preview.conflicts().size();
                        rebuildWidgets();
                    });
                    conflicts.setTooltip(Tooltip.create(fr.zazac1.mp3musicdiscs.Texts.literal(preview.conflicts().get(conflict))));
                    conflicts.setMessage(fr.zazac1.mp3musicdiscs.Texts.literal(fit(text("share.conflicts", conflict + 1,
                            preview.conflicts().get(conflict)).getString(), w - 12)));
                    button("share.both", x, bottom - 50, w, () -> commit(ShareImport.Mode.KEEP_BOTH));
                }
                button("share.merge", x, bottom - (preview.conflicts().isEmpty() ? 50 : 75), w, () -> commit(ShareImport.Mode.MERGE));
                button("share.replace", x, bottom - 25, w, () -> {
                    replacing = true;
                    rebuildWidgets();
                });
                button("cancel", x, bottom, w, this::onClose);
            }
        } else if (installed != null) {
            button("back", x, height - 28, w, this::onClose);
        } else {
            button("share.export", x, y, w, () -> minecraft.setScreen(new ShareSelectionScreen(this, false)));
            button("share.pack", x, y + 25, w, () -> minecraft.setScreen(new ShareSelectionScreen(this, true)));
            button("share.import", x, y + 50, w, () -> DiscFileDialogs.openZip(this::preview, this::failed));
            button("share.recover", x, y + 75, w, () -> minecraft.setScreen(
                    new MusicConfirmationScreen(this, text("share.recover"), text("share.recover_confirm"), () -> {
                        minecraft.setScreen(this);
                        if (DiscLibrary.remoteEditing()) ClientMusicNetwork.recoverShare();
                        else {
                            int count = DiscLibrary.recoverMissing();
                            if (count < 0) failed(text("save_failed").getString());
                            else completed(text("share.recovered", count).getString());
                        }
                    }, () -> {}, false)));
            button("back", x, height - 28, w, this::onClose);
        }
    }

    void completed(String message) {
        notice = message;
        error = "";
    }

    private void failed(String message) {
        notice = "";
        error = message;
    }

    void chooseDestination(DiscLibraryConfig source, boolean global, boolean pack, long revision) {
        DiscFileDialogs.saveZip(pack ? "Custom-Music-Disc-Modpack.zip" : "Custom-Music-Disc.zip", path -> {
            Path destination = path.toString().toLowerCase(Locale.ROOT).endsWith(".zip")
                    ? path : path.resolveSibling(path.getFileName() + ".zip");
            Runnable save = () -> {
                if (DiscLibrary.remoteEditing()) {
                    Set<String> ids = new HashSet<>();
                    source.global_library.forEach(d -> ids.add(d.id));
                    source.world_libraries.values().forEach(list -> list.forEach(d -> ids.add(d.id)));
                    ClientMusicNetwork.exportShare(destination, ids, revision);
                    return;
                }
                var task = new DiscShare.Progress();
                work(task, () -> {
                    DiscShare.exportTo(source, destination, global, task);
                    return Files.size(destination);
                }, bytes -> completed(text(pack ? "share.folder" : "share.saved",
                        String.format(Locale.ROOT, "%.2f", bytes / 1048576.0)).getString()));
            };
            if (Files.exists(destination))
                minecraft.setScreen(new MusicConfirmationScreen(this, text("share.export"),
                        text("share.overwrite"), () -> {
                            minecraft.setScreen(this);
                            save.run();
                        }, () -> {}, false));
            else save.run();
        }, this::failed);
    }

    void preview(Path path) {
        archive = path;
        world = DiscLibrary.remoteEditing() ? ((MusicDiscsScreen) parent).target.id() : null;
        if (world != null && ClientMusicNetwork.shareLimit() <= 0) {
            failed(text("remote.error.share_version").getString());
            return;
        }
        snapshot = DiscShare.copy(DiscLibrary.config());
        var task = new DiscShare.Progress(world == null ? DiscShare.MAX_BUNDLE : ClientMusicNetwork.shareLimit());
        work(task, () -> {
            var result = DiscShare.read(path, task);
            try {
                preview = ShareImport.plan(snapshot, result.config(), result.includeGlobal(), world, ShareImport.Mode.MERGE);
                return result;
            } catch (Exception failure) {
                result.close();
                throw failure;
            }
        }, result -> {
            prepared = result;
            conflict = 0;
            replacing = false;
        });
    }

    @Override
    public String getNarrationMessage() {
        if (prepared == null) return title.getString();
        return fr.zazac1.mp3musicdiscs.Texts.literal(targets() + ". ").append(text("share.stats", targetCount(),
                preview.duplicates(), preview.conflicts().size())).append(" ")
                .append(replacing ? text("share.import_confirm", targetCount()) : text("share.explain")).getString();
    }

    private void commit(ShareImport.Mode mode) {
        var input = prepared;
        prepared = null;
        replacing = false;
        if (world != null) {
            dispose(input);
            rebuildWidgets();
            ClientMusicNetwork.importShare(archive, this, mode, snapshot.revision, input.digest());
            return;
        }
        var task = new DiscShare.Progress();
        work(task, () -> {
            var imported = input.install(DiscLibrary.audioDirectory(), task);
            var plan = ShareImport.plan(snapshot, imported, input.includeGlobal(), null, mode);
            task.commit();
            return DiscLibrary.importIfCurrent(plan.result(), snapshot.revision, mode == ShareImport.Mode.REPLACE) ? plan : null;
        }, plan -> {
            if (plan != null) {
                WorldDiscAssignments.reload();
                completed(text("share.summary", plan.added(), plan.duplicates(), plan.conflicts().size()).getString());
                if (installed != null) installed.accept(input.digest());
            } else failed(text("share.changed").getString());
        });
    }

    private static void dispose(AutoCloseable value) {
        java.util.concurrent.CompletableFuture.runAsync(() -> close(value));
    }

    private static void close(AutoCloseable result) {
        try {
            result.close();
        } catch (Exception problem) {
            Mp3MusicDiscsMod.LOGGER.warn("Could not clean up temporary share files", problem);
        }
    }

    private <T> void work(DiscShare.Progress task, Callable<T> action, Consumer<T> complete) {
        if (progress != null) return;
        progress = task;
        error = notice = "";
        rebuildWidgets();
        var thread = new Thread(() -> {
            try {
                T value = action.call();
                minecraft.execute(() -> {
                    progress = null;
                    if (minecraft.screen != this || task.cancelled) {
                        if (value instanceof AutoCloseable resource) dispose(resource);
                    } else complete.accept(value);
                    if (minecraft.screen == this) rebuildWidgets();
                });
            } catch (Exception problem) {
                minecraft.execute(() -> {
                    progress = null;
                    if (minecraft.screen != this) return;
                    if (!task.cancelled) failed(problem instanceof DiscShare.AmbiguousLibraryException
                            ? text("remote.error.ambiguous_library").getString()
                            : text("share.failed").getString() + " " + problem.getMessage());
                    rebuildWidgets();
                });
            }
        }, "custommusicdisc-share");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void tick() {
        super.tick();
        if (progress != null && progress.committing)
            for (var child : children())
                if (child instanceof net.minecraft.client.gui.widget.Widget widget)
                    widget.active = false;
        if (automatic != null) {
            Path path = automatic;
            automatic = null;
            preview(path);
        }
    }

    @Override
    public void removed() {
        if (progress != null) progress.cancel();
        if (prepared != null) dispose(prepared);
        prepared = null;
        super.removed();
    }

    private int targetCount() {
        return preview.added() + preview.duplicates() + preview.conflicts().size();
    }

    private String targets() {
        if (world != null) return ((MusicDiscsScreen) parent).target.displayName();
        var labels = new ArrayList<String>();
        if (prepared.includeGlobal()) labels.add(text("global_library").getString());
        for (String id : prepared.config().world_libraries.keySet())
            labels.add(prepared.config().world_names.getOrDefault(id, id));
        return String.join(", ", labels);
    }

    @Override
    protected int errorY() {
        return height - 48;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        heading(g);
        if (progress != null) {
            long percent = progress.total <= 0 ? 0 : Math.min(100, 100 * progress.done / progress.total);
            g.drawCenteredString(font, text("share.working"), width / 2, height / 2 - 22, MusicScreenStyle.INK);
            g.fill(width / 2 - 100, height / 2, width / 2 + 100, height / 2 + 4, MusicScreenStyle.BORDER);
            g.fill(width / 2 - 100, height / 2, width / 2 - 100 + (int) percent * 2, height / 2 + 4, MusicScreenStyle.TEAL);
            g.drawCenteredString(font, percent + "%", width / 2, height / 2 + 10, MusicScreenStyle.MUTED);
        } else if (prepared != null) {
            String target = targets();
            g.drawCenteredString(font, fit(target, width - 24), width / 2, 32, MusicScreenStyle.ACCENT);
            if (my >= 28 && my <= 44) tooltip(g, target, mx, my);
            g.drawCenteredString(font, fit(text("share.stats", targetCount(), preview.duplicates(),
                    preview.conflicts().size()).getString(), width - 16), width / 2, 49, MusicScreenStyle.INK);
            ITextComponent detail = replacing ? text("share.import_confirm", targetCount()) : text("share.explain");
            int y = 66;
            for (var line : font.split(detail, Math.min(338, width - 24))) {
                if (y + 10 > height - (replacing ? 56 : 134)) break;
                g.drawCenteredString(font, line, width / 2, y, MusicScreenStyle.MUTED);
                y += 11;
            }
        } else {
            g.drawCenteredString(font, fit(notice, width - 16), width / 2, height - 48, MusicScreenStyle.TEAL);
            if (my >= height - 52 && my <= height - 36 && (!fr.zazac1.mp3musicdiscs.Java8.isBlank(notice) || !fr.zazac1.mp3musicdiscs.Java8.isBlank(error)))
                tooltip(g, fr.zazac1.mp3musicdiscs.Java8.isBlank(error) ? notice : error, mx, my);
        }
    }

    @Override
    public void onClose() {
        if (progress != null) {
            progress.cancel();
        } else if (prepared != null && replacing) {
            replacing = false;
            rebuildWidgets();
        } else if (prepared != null && installed == null) {
            dispose(prepared);
            prepared = null;
            rebuildWidgets();
        } else minecraft.setScreen(parent);
    }
}
