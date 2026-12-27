package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;
import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.util.text.ITextComponent;

import java.util.*;

final class ShareSelectionScreen extends MusicScreen {
    private final DiscSharingScreen parent;
    private final DiscLibraryConfig source;
    private final boolean pack;
    private final Map<String, Set<String>> selected = new LinkedHashMap<>();
    private final List<String> libraries = new ArrayList<>();
    private int index, page;
    private String summary;

    ShareSelectionScreen(DiscSharingScreen parent, boolean pack) {
        super(pack ? "share.pack" : "share.export");
        this.parent = parent;
        this.pack = pack;
        this.source = DiscShare.copy(DiscLibrary.config());
        if (!DiscLibrary.remoteEditing()) libraries.add("global");
        libraries.addAll(source.world_libraries.keySet());
        for (String id : libraries) {
            select(id);
            if (pack) break;
        }
    }

    private void select(String id) {
        var ids = new LinkedHashSet<String>();
        for (var disc : source.library(id, null)) ids.add(disc.id);
        selected.put(id, ids);
    }

    private void arrow(String label, int x, int y, Runnable action, boolean active) {
        addRenderableWidget(Button.builder(fr.zazac1.mp3musicdiscs.Texts.literal(label), b -> {
            action.run();
            rebuildWidgets();
        }).bounds(x, y, 24, 20).build()).active = active;
    }

    @Override
    protected void init() {
        int w = Math.min(352, width - 24), x = (width - w) / 2;
        String id = libraries.get(index);
        var discs = source.library(id, null);
        int rows = Math.max(1, (height - 150) / 22);
        int pages = Math.max(1, (discs.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        String label = "global".equals(id) ? text("global_library").getString() : source.world_names.getOrDefault(id, id);
        arrow("<", x, 28, () -> { index--; page = 0; }, index > 0);
        arrow(">", x + w - 24, 28, () -> { index++; page = 0; }, index + 1 < libraries.size());
        boolean checked = selected.containsKey(id) && selected.get(id).size() == discs.size();
        var library = button("library", x + 28, 28, w - 56, () -> {
            if (pack) selected.clear();
            if (checked) selected.remove(id);
            else select(id);
            rebuildWidgets();
        });
        library.setMessage(fr.zazac1.mp3musicdiscs.Texts.literal((checked ? "[x] " : "[ ] ") + fit(label, w - 96)));
        library.setTooltip(Tooltip.create(text("share.toggle", label)));
        for (int i = page * rows; i < Math.min(discs.size(), (page + 1) * rows); i++) {
            var disc = discs.get(i);
            boolean on = selected.containsKey(id) && selected.get(id).contains(disc.id);
            var row = button("library", x, 54 + 22 * (i % rows), w, () -> {
                if (pack && !selected.containsKey(id)) selected.clear();
                var set = selected.computeIfAbsent(id, key -> new LinkedHashSet<>());
                if (!set.add(disc.id)) set.remove(disc.id);
                if (set.isEmpty()) selected.remove(id);
                rebuildWidgets();
            });
            row.setMessage(fr.zazac1.mp3musicdiscs.Texts.literal((on ? "[x] " : "[ ] ") + fit(disc.name, w - 40)));
            row.setTooltip(Tooltip.create(fr.zazac1.mp3musicdiscs.Texts.literal(disc.name + " / " + disc.id)));
        }
        int y = height - 90;
        arrow("<", x, y, () -> page--, page > 0);
        arrow(">", x + w - 24, y, () -> page++, page + 1 < pages);
        int half = (w - 60) / 2;
        button(pack ? "share.whole" : "share.all", x + 28, y, half, () -> {
            if (pack) { selected.clear(); select(id); }
            else libraries.forEach(this::select);
            rebuildWidgets();
        });
        button("share.none", x + 32 + half, y, half, () -> {
            selected.clear();
            rebuildWidgets();
        });
        var snapshot = DiscShare.selection(source, selected);
        int count = selected.values().stream().mapToInt(Set::size).sum();
        summary = text("share.estimate", count, String.format(Locale.ROOT, "%.2f",
                DiscShare.estimate(snapshot) / 1048576.0), page + 1, pages).getString();
        int bottom = height - 28;
        button("back", x, bottom, (w - 4) / 2, this::onClose);
        button("share.save", x + (w + 4) / 2, bottom, (w - 4) / 2, () -> {
            DiscLibraryConfig output = snapshot;
            if (pack && !selected.containsKey("global")) {
                output = DiscShare.oneLibrary(snapshot.world_libraries.values().iterator().next());
                for (var disc : output.global_library) {
                    disc.library_source_id = "";
                    disc.automatic_copy = false;
                }
            }
            minecraft.setScreen(parent);
            parent.chooseDestination(output, pack || selected.containsKey("global"), pack, source.revision);
        }).active = !selected.isEmpty() && (!pack || count > 0);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        heading(g);
        g.drawCenteredString(font, fit(summary, width - 12), width / 2, height - 63, MusicScreenStyle.ACCENT);
        g.drawCenteredString(font, fit(text(pack ? "share.folder" : "share.hint").getString(), width - 12),
                width / 2, height - 48, MusicScreenStyle.MUTED);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
