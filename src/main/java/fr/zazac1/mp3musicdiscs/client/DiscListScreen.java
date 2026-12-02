package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.util.InputMappings;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscLibrary;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import fr.zazac1.mp3musicdiscs.client.input.KeyEvent;
import fr.zazac1.mp3musicdiscs.client.input.MouseButtonEvent;
import net.minecraft.util.text.ITextComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reference library table: badge, search, output/status/pattern columns, row actions and
 * conditional details.
 */
abstract class DiscListScreen extends MusicScreen {
    private static final int HEADER = 52, TOP = 68, ROW = 22;
    protected String selectedId;
    private final boolean picker;
    private String query = "";
    private EditBox search;
    private int scroll;
    private boolean dragging;
    private boolean focusSearchRequested;
    private final List<RowControls> controls = new ArrayList<>();

    @com.github.bsideup.jabel.Desugar

    private record RowControls(int row, Button action, Button delete) {}

    DiscListScreen(String key) {
        this(key, false);
    }

    DiscListScreen(String key, boolean picker) {
        super(key);
        this.picker = picker;
    }

    private boolean compact() {
        return width < 520;
    }

    private int tableRight() {
        return width - 8;
    }

    private int iconRight() {
        return 8 + (compact() ? 40 : 42);
    }

    private int statusRight() {
        return iconRight() + (compact() ? 40 : 52);
    }

    private int patternRight() {
        return statusRight() + (compact() ? 0 : 66);
    }

    private int deleteX() {
        return tableRight() - 22;
    }

    private int actionX() {
        return tableRight() - (picker ? 84 : compact() ? 86 : 116);
    }

    private int scrollbarX() {
        return actionX() - 14;
    }

    private int rowsBottom() {
        return selected() == null ? height - 34 : detailsY() - 4;
    }

    protected int detailsY() {
        return height - 120;
    }

    private int visible() {
        return Math.max(0, (rowsBottom() - TOP) / ROW);
    }

    private int maxScroll() {
        return Math.max(0, rows().size() - visible());
    }

    private List<DiscDefinition> rows() {
        String q = query.toLowerCase(Locale.ROOT);
        return library().stream()
                .filter(d -> (d.name + " " + d.description).toLowerCase(Locale.ROOT).contains(q))
                .collect(java.util.stream.Collectors.toList());
    }

    protected DiscDefinition selected() {
        return rows().stream().filter(d -> d.id.equals(selectedId)).findFirst().orElse(null);
    }

    protected List<DiscDefinition> library() {
        return DiscLibrary.get();
    }

    protected DiscTarget target() {
        return null;
    }

    protected ITextComponent rowAction(DiscDefinition disc) {
        return text(picker ? "select" : allowsLoot() ? "loot_short" : "edit");
    }

    protected ITextComponent rowTooltip(DiscDefinition disc) {
        return rowAction(disc);
    }

    protected boolean allowsLoot() {
        return false;
    }

    protected void configureLoot(DiscDefinition disc) {
        activate(disc);
    }

    protected void deleteDisc(DiscDefinition disc) {}

    protected abstract void addActions();

    protected abstract void activate(DiscDefinition disc);

    @Override
    protected int errorY() {
        return height - 46;
    }

    @Override
    protected void init() {
        controls.clear();
        dragging = false;
        addLegacyRenderable(this::drawList);
        search = new EditBox(font, 8, 30, width - 36, 18, text("disc_search"));
        search.setHint(text("disc_search"));
        search.setValue(query);
        search.setResponder(v -> {
            query = v;
            scroll = 0;
            updateRows();
        });
        addRenderableWidget(search);
        addRenderableWidget(
                new MusicIconButton(
                        width - 26,
                        30,
                        18,
                        18,
                        text("clear"),
                        MusicSprites.REJECT,
                        true,
                        () -> {
                            search.setValue("");
                            focusSearchRequested = true;
                        }));
        int slots = Math.max(0, (height - 34 - TOP) / ROW);
        for (int row = 0; row < slots; row++) {
            final int slot = row;
            Button action =
                    addRenderableWidget(
                            Button.builder(
                                            text(
                                                    picker
                                                            ? "select"
                                                            : allowsLoot() ? "loot_short" : "edit"),
                                            b -> {
                                                DiscDefinition disc = rowAt(slot);
                                                if (disc == null) return;
                                                if (picker || !allowsLoot()) activate(disc);
                                                else configureLoot(disc);
                                            })
                                    .bounds(
                                            actionX(),
                                            TOP + row * ROW + 2,
                                            (picker ? tableRight() - 4 : deleteX() - 4) - actionX(),
                                            18)
                                    .build());
            Button delete = null;
            if (!picker)
                delete =
                        addRenderableWidget(
                                new MusicIconButton(
                                        deleteX(),
                                        TOP + row * ROW + 2,
                                        18,
                                        18,
                                        text("delete"),
                                        MusicSprites.REJECT,
                                        true,
                                        () -> {
                                            DiscDefinition disc = rowAt(slot);
                                            if (disc != null) deleteDisc(disc);
                                        }));
            controls.add(new RowControls(row, action, delete));
        }
        addActions();
        updateRows();
    }

    private DiscDefinition rowAt(int slot) {
        List<DiscDefinition> entries = rows();
        int i = scroll + slot;
        return slot < visible() && i >= 0 && i < entries.size() ? entries.get(i) : null;
    }

    private void updateRows() {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        for (RowControls row : controls) {
            DiscDefinition disc = rowAt(row.row);
            row.action.visible = disc != null;
            if (disc != null) {
                row.action.setMessage(rowAction(disc));
                row.action.setTooltip(Tooltip.create(rowTooltip(disc)));
            }
            row.action.active = disc != null && (!picker || !fr.zazac1.mp3musicdiscs.Java8.isBlank(disc.source_mp3));
            if (row.delete != null) row.delete.visible = disc != null;
        }
    }

    @Override
    public void tick() {
        super.tick();
        focusSearchIfRequested();
        updateRows();
    }

    private void drawList(GuiGraphics g, int mx, int my, float delta) {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        if (target() != null) DiscTargetBadge.draw(g, minecraft, target(), target().displayName());
        else {
            g.fill(8, 2, 34, 28, 0xFF535353);
            MusicSprites.draw(g, MusicSprites.DISC, 13, 7, 16, 16);
            g.drawString(font, fit(title.getString(), width - 185), 40, 10, MusicScreenStyle.INK, false);
        }
        String found = text("disc_count", rows().size()).getString();
        g.drawString(
                font,
                found,
                Math.max(40, width - 8 - font.width(found)),
                18,
                MusicScreenStyle.ACCENT,
                false);
        g.fill(8, 30, width - 8, 48, 0xFF000000);
        g.renderOutline(8, 30, width - 16, 18, MusicScreenStyle.BORDER);
        MusicScreenStyle.tablePanel(g, 8, HEADER, width - 8, rowsBottom());
        g.fill(9, HEADER + 1, width - 9, TOP, 0xAA202A24);
        for (int x :
                new int[] {
                    iconRight(),
                    statusRight(),
                    patternRight(),
                    actionX(),
                    picker ? tableRight() : deleteX() - 4
                })
            if (x > 8 && x < tableRight())
                g.vLine(x, HEADER + 1, rowsBottom() - 2, MusicScreenStyle.DIVIDER);
        g.hLine(8, tableRight() - 1, TOP, MusicScreenStyle.BORDER);
        g.drawCenteredString(
                font,
                text("disc_column"),
                (8 + iconRight()) / 2,
                HEADER + 4,
                MusicScreenStyle.MUTED);
        g.drawCenteredString(
                font,
                text("audio_column"),
                (iconRight() + statusRight()) / 2,
                HEADER + 4,
                MusicScreenStyle.MUTED);
        if (!compact())
            g.drawCenteredString(
                    font,
                    text("texture_column"),
                    (statusRight() + patternRight()) / 2,
                    HEADER + 4,
                    MusicScreenStyle.MUTED);
        label(g, "disc_title", patternRight() + 5, HEADER + 4);
        g.drawCenteredString(
                font,
                text(picker ? "select" : "actions"),
                (actionX() + (picker ? tableRight() : deleteX() - 4)) / 2,
                HEADER + 4,
                MusicScreenStyle.MUTED);
        List<DiscDefinition> entries = rows();
        for (int i = scroll; i < Math.min(entries.size(), scroll + visible()); i++) {
            DiscDefinition disc = entries.get(i);
            int y = TOP + (i - scroll) * ROW;
            boolean selected = disc.id.equals(selectedId),
                    hover = inside(mx, my, 8, y, scrollbarX() - 8, ROW);
            int colour = selected ? 0x44005533 : 0x22005500;
            if (hover) colour |= 0x22000000;
            g.fillGradient(
                    9, y, tableRight() - 1, y + ROW, colour, (colour & 0xFFFFFF) | 0x18000000);
            if (selected) g.renderOutline(9, y, width - 18, ROW, 0xFFFFFFFF);
            DiscPreview.draw(g, 8 + (iconRight() - 8 - 16) / 2, y + 3, 16, disc.appearance);
            boolean ready =
                    !fr.zazac1.mp3musicdiscs.Java8.isBlank(disc.source_mp3) && !disc.audio_status.equals("import_failed");
            MusicSprites.draw(
                    g,
                    ready ? MusicSprites.ACCEPT : MusicSprites.REJECT,
                    iconRight() + (statusRight() - iconRight() - 18) / 2,
                    y + 2,
                    18,
                    18);
            if (!compact())
                g.drawCenteredString(
                        font,
                        fit(
                                text(disc.appearance.pixels == null
                                                ? "texture.vanilla"
                                                : "texture.painted")
                                        .getString(),
                                patternRight() - statusRight() - 6),
                        (statusRight() + patternRight()) / 2,
                        y + 7,
                        MusicScreenStyle.INK);
            g.drawString(
                    font,
                    fit(disc.name, scrollbarX() - patternRight() - 10),
                    patternRight() + 5,
                    y + 7,
                    selected ? 0xFFFFEE88 : MusicScreenStyle.INK,
                    false);
            if (hover)
                drawProgressiveItemTooltip(
                        g,
                        fr.zazac1.mp3musicdiscs.Java8.list(
                                fr.zazac1.mp3musicdiscs.Texts.literal(disc.name),
                                fr.zazac1.mp3musicdiscs.Texts.literal(disc.description),
                                text("audio." + disc.audio_status)),
                        mx,
                        my);
        }
        RecipeStyleScrollBar.draw(
                g, scrollbarX(), TOP + 1, rowsBottom() - TOP - 2, scroll, maxScroll(), dragging);
        if (entries.isEmpty())
            g.drawCenteredString(
                    font,
                    text(library().isEmpty() ? "empty" : "no_discs"),
                    width / 2,
                    TOP + 16,
                    MusicScreenStyle.MUTED);
        DiscDefinition disc = selected();
        if (disc != null) {
            int y = detailsY();
            MusicScreenStyle.tablePanel(g, 8, y, width - 8, height - 34);
            g.drawString(font, text("disc_details"), 14, y + 7, MusicScreenStyle.ACCENT, false);
            DiscPreview.draw(g, 16, y + 30, 32, disc.appearance);
            g.drawString(font, fit(disc.name, width - 80), 58, y + 30, 0xFFFFEE88, false);
            g.drawString(
                    font,
                    fit(disc.description, width - 80),
                    58,
                    y + 44,
                    MusicScreenStyle.MUTED,
                    false);
            g.drawString(
                    font,
                    fit(text("audio." + disc.audio_status).getString(), width - 80),
                    58,
                    y + 59,
                    0xFF88CCFF,
                    false);
            if (inside(mx, my, 8, y, width - 16, 86) && !fr.zazac1.mp3musicdiscs.Java8.isBlank(disc.audio_error))
                tooltip(g, disc.audio_error, mx, my);
        }
        if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(error))
            g.drawCenteredString(
                    font, fit(error, width - 32), width / 2, errorY(), MusicScreenStyle.DANGER);
    }

    private void focusSearchIfRequested() {
        if (focusSearchRequested) {
            focusSearchRequested = false;
            setFocused(search);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        boolean handled = super.mouseClicked(e, twice);
        focusSearchIfRequested();
        if (handled) return true;
        if (e.button() != org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (RecipeStyleScrollBar.hit(
                e.x(), e.y(), scrollbarX(), TOP + 1, rowsBottom() - TOP - 2, maxScroll())) {
            dragging = true;
            updateScroll(e.y());
            return true;
        }
        if (inside(e.x(), e.y(), 8, TOP, scrollbarX() - 8, visible() * ROW)) {
            int i = scroll + ((int) e.y() - TOP) / ROW;
            if (i < rows().size()) {
                DiscDefinition disc = rows().get(i);
                boolean same = disc.id.equals(selectedId);
                selectedId = disc.id;
                setFocused((net.minecraft.client.gui.IGuiEventListener) null);
                updateRows();
                if (twice && same) activate(disc);
                return true;
            }
        }
        return false;
    }

    private void updateScroll(double y) {
        scroll =
                RecipeStyleScrollBar.valueFromMouse(
                        y, TOP + 1, rowsBottom() - TOP - 2, maxScroll());
        updateRows();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging) {
            updateScroll(e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        boolean old = dragging;
        dragging = false;
        return super.mouseReleased(e) || old;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (inside(mx, my, 8, TOP, width - 16, rowsBottom() - TOP) && v != 0) {
            scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(v)));
            updateRows();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (search.isFocused()) return super.keyPressed(e);
        List<DiscDefinition> entries = rows();
        if ((e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN || e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_UP)
                && !entries.isEmpty()) {
            int i = -1;
            for (int k = 0; k < entries.size(); k++)
                if (entries.get(k).id.equals(selectedId)) i = k;
            i =
                    Math.max(
                            0,
                            Math.min(
                                    entries.size() - 1,
                                    i + (e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN ? 1 : -1)));
            selectedId = entries.get(i).id;
            scroll =
                    Math.max(
                            0,
                            Math.min(
                                    maxScroll(),
                                    i < scroll
                                            ? i
                                            : i >= scroll + visible()
                                                    ? i - visible() + 1
                                                    : scroll));
            updateRows();
            return true;
        }
        if (e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && getFocused() == null && selected() != null) {
            activate(selected());
            return true;
        }
        boolean handled = super.keyPressed(e);
        focusSearchIfRequested();
        return handled;
    }
}
