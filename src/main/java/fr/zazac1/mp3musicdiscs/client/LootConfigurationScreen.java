package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.util.InputMappings;

import fr.zazac1.mp3musicdiscs.DiscDefinition;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import net.minecraft.client.gui.screen.Screen;
import fr.zazac1.mp3musicdiscs.client.input.MouseButtonEvent;
import net.minecraft.util.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** Dual source picker following the reference libraries, operating on an editor draft. */
final class LootConfigurationScreen extends MusicScreen {
    private static final int TOP = 78, ROW = 22;
    private static final List<String> VANILLA_SOURCES =
            fr.zazac1.mp3musicdiscs.Java8.list(
                    "minecraft:chests/abandoned_mineshaft",
                    "minecraft:chests/ancient_city",
                    "minecraft:chests/ancient_city_ice_box",
                    "minecraft:chests/bastion_bridge",
                    "minecraft:chests/bastion_hoglin_stable",
                    "minecraft:chests/bastion_other",
                    "minecraft:chests/bastion_treasure",
                    "minecraft:chests/buried_treasure",
                    "minecraft:chests/desert_pyramid",
                    "minecraft:chests/end_city_treasure",
                    "minecraft:chests/igloo_chest",
                    "minecraft:chests/jungle_temple",
                    "minecraft:chests/nether_bridge",
                    "minecraft:chests/pillager_outpost",
                    "minecraft:chests/ruined_portal",
                    "minecraft:chests/shipwreck_map",
                    "minecraft:chests/shipwreck_supply",
                    "minecraft:chests/shipwreck_treasure",
                    "minecraft:chests/simple_dungeon",
                    "minecraft:chests/spawn_bonus_chest",
                    "minecraft:chests/stronghold_corridor",
                    "minecraft:chests/stronghold_crossing",
                    "minecraft:chests/stronghold_library",
                    "minecraft:chests/trial_chambers/corridor",
                    "minecraft:chests/trial_chambers/intersection",
                    "minecraft:chests/trial_chambers/reward_common",
                    "minecraft:chests/trial_chambers/reward_ominous",
                    "minecraft:chests/trial_chambers/reward_rare",
                    "minecraft:chests/trial_chambers/reward_unique",
                    "minecraft:chests/underwater_ruin_big",
                    "minecraft:chests/underwater_ruin_small",
                    "minecraft:chests/village/village_armorer",
                    "minecraft:chests/village/village_butcher",
                    "minecraft:chests/village/village_cartographer",
                    "minecraft:chests/village/village_desert_house",
                    "minecraft:chests/village/village_fisher",
                    "minecraft:chests/village/village_mason",
                    "minecraft:chests/village/village_plains_house",
                    "minecraft:chests/village/village_savanna_house",
                    "minecraft:chests/village/village_snowy_house",
                    "minecraft:chests/village/village_taiga_house",
                    "minecraft:chests/village/village_tannery",
                    "minecraft:chests/village/village_temple",
                    "minecraft:chests/village/village_toolsmith",
                    "minecraft:chests/village/village_weaponsmith",
                    "minecraft:chests/woodland_mansion",
                    "minecraft:archaeology/desert_pyramid",
                    "minecraft:archaeology/desert_well",
                    "minecraft:archaeology/ocean_ruin_cold",
                    "minecraft:archaeology/ocean_ruin_warm",
                    "minecraft:archaeology/trail_ruins_common",
                    "minecraft:archaeology/trail_ruins_rare",
                    "minecraft:entities/creeper",
                    "minecraft:entities/drowned",
                    "minecraft:entities/ender_dragon",
                    "minecraft:entities/enderman",
                    "minecraft:entities/evoker",
                    "minecraft:entities/husk",
                    "minecraft:entities/piglin",
                    "minecraft:entities/pillager",
                    "minecraft:entities/ravager",
                    "minecraft:entities/skeleton",
                    "minecraft:entities/stray",
                    "minecraft:entities/vex",
                    "minecraft:entities/vindicator",
                    "minecraft:entities/witch",
                    "minecraft:entities/wither",
                    "minecraft:entities/wither_skeleton",
                    "minecraft:entities/zombie",
                    "minecraft:entities/zombie_villager");
    private final Screen parent;
    private final DiscDefinition target, draft;
    private final String initial;
    private List<String> catalog = fr.zazac1.mp3musicdiscs.Java8.list();
    private String query = "", selectedId;
    private int sourceScroll, selectedScroll, drag = -1;
    private Button edit, remove;

    LootConfigurationScreen(Screen parent, DiscDefinition disc) {
        super("loot");
        this.parent = parent;
        target = disc;
        draft = DiscDraft.copy(disc);
        initial = DiscDraft.state(draft);
    }

    @Override
    protected int errorY() {
        return height - 37;
    }

    private int panelWidth() {
        return (width - 24) / 2;
    }

    private int rightX() {
        return width / 2 + 4;
    }

    private int bottom() {
        return height - 90;
    }

    private int visible() {
        return Math.max(0, (bottom() - TOP) / ROW);
    }

    private boolean matches(String id) {
        return id.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
    }

    private List<String> sources() {
        return catalog.stream().filter(this::matches).collect(java.util.stream.Collectors.toList());
    }

    private List<DiscDefinition.LootPlacement> placements() {
        return draft.loot.stream().filter(p -> matches(p.table)).collect(java.util.stream.Collectors.toList());
    }

    private int maxScroll(boolean right) {
        return Math.max(0, (right ? placements().size() : sources().size()) - visible());
    }

    private DiscDefinition.LootPlacement selected() {
        return placements().stream()
                .filter(p -> p.table.equals(selectedId))
                .findFirst()
                .orElse(null);
    }

    @Override
    protected void init() {
        drag = -1;
        TreeSet<String> ids =
                new TreeSet<>(
                        !(parent instanceof TutorialScreen) && fr.zazac1.mp3musicdiscs.DiscLibrary.remoteEditing()
                                ? ClientMusicNetwork.lootTables()
                                : VANILLA_SOURCES);
        draft.loot.forEach(p -> ids.add(p.table));
        catalog = fr.zazac1.mp3musicdiscs.Java8.listCopy(ids);
        addLegacyRenderable(this::drawTables);
        EditBox search = new EditBox(font, 8, 30, width - 120, 22, text("search"));
        search.setHint(text("search"));
        search.setMaxLength(256);
        search.setValue(query);
        search.setResponder(v -> {
            query = v;
            sourceScroll = 0;
            selectedScroll = 0;
        });
        addRenderableWidget(search);
        button("add_table", width - 108, 31, 100, this::addTypedTable);
        int bw = Math.min(100, (width - 28) / 2);
        edit = button("edit", width / 2 - bw - 2, height - 62, bw, this::editSelected);
        remove = button("remove", width / 2 + 2, height - 62, bw, this::removeSelected);
        button("back", 8, height - 28, Math.min(86, width / 4), this::onClose);
        int doneW = Math.min(200, width - 2 * (Math.min(86, width / 4) + 16));
        iconButton(
                "apply",
                MusicSprites.ACCEPT,
                (width - doneW) / 2,
                height - 28,
                doneW,
                20,
                this::applyAndClose);
        updateActions();
    }

    private void addTypedTable() {
        ResourceLocation id = ResourceLocation.tryParse(query.trim());
        if (id == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(query)) {
            error = text("invalid_table").getString();
            return;
        }
        addTable(id.toString());
        query = "";
        clearWidgets(); init();
    }

    private void addTable(String id) {
        if (draft.loot.stream().noneMatch(p -> p.table.equals(id))) {
            var p = new DiscDefinition.LootPlacement();
            p.table = id;
            draft.loot.add(p);
        }
        selectedId = id;
        error = "";
        TreeSet<String> ids = new TreeSet<>(catalog);
        ids.add(id);
        catalog = fr.zazac1.mp3musicdiscs.Java8.listCopy(ids);
        int index = 0;
        List<DiscDefinition.LootPlacement> entries = placements();
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).table.equals(id)) index = i;
        selectedScroll = Math.max(0, Math.min(maxScroll(true), index - visible() + 1));
    }

    private void drawTables(GuiGraphics g, int mx, int my, float d) {
        heading(g);
        g.fill(8, 30, width - 112, 52, 0xFF000000);
        g.renderOutline(8, 30, width - 120, 22, MusicScreenStyle.BORDER);
        sourceScroll = Math.max(0, Math.min(sourceScroll, maxScroll(false)));
        selectedScroll = Math.max(0, Math.min(selectedScroll, maxScroll(true)));
        drawPanel(g, mx, my, false);
        drawPanel(g, mx, my, true);
        g.drawCenteredString(
                font,
                fit(text("catalog_hint").getString(), width - 16),
                width / 2,
                height - 82,
                MusicScreenStyle.MUTED);
    }

    private void drawPanel(GuiGraphics g, int mx, int my, boolean right) {
        int x = right ? rightX() : 8,
                w = panelWidth(),
                scroll = right ? selectedScroll : sourceScroll;
        MusicScreenStyle.panel(g, x, 58, x + w, bottom());
        g.fill(x + 1, 59, x + w - 1, TOP, 0xAA202A32);
        g.drawString(
                font,
                right
                        ? text("selected_tables_count", placements().size())
                        : text("available_tables"),
                x + 5,
                64,
                0xFF88CCFF,
                false);
        int count = right ? placements().size() : sources().size();
        int contentW = w - (maxScroll(right) > 0 ? 20 : 8);
        for (int i = scroll; i < Math.min(count, scroll + visible()); i++) {
            String id = right ? placements().get(i).table : sources().get(i);
            int y = TOP + (i - scroll) * ROW;
            boolean active = draft.loot.stream().anyMatch(p -> p.table.equals(id)),
                    hover = inside(mx, my, x + 2, y, contentW, ROW);
            g.fill(
                    x + 1,
                    y,
                    x + contentW + 1,
                    y + ROW - 1,
                    right && id.equals(selectedId) ? 0x99506A82 : hover ? 0x6640506A : 0x33202A32);
            if (right && id.equals(selectedId)) g.renderOutline(x + 1, y, contentW, ROW - 1, 0xFFFFFFFF);
            MusicSprites.draw(
                    g, active ? MusicSprites.ACCEPT : MusicSprites.ADD, x + 4, y + 3, 16, 16);
            int colour =
                    right && !placements().get(i).enabled
                            ? MusicScreenStyle.DIM
                            : MusicScreenStyle.INK;
            g.drawString(font, fit(id, contentW - 25), x + 24, y + 7, colour, false);
            if (hover) tooltip(g, id, mx, my);
        }
        RecipeStyleScrollBar.draw(
                g,
                x + w - 14,
                TOP + 1,
                bottom() - TOP - 2,
                scroll,
                maxScroll(right),
                drag == (right ? 1 : 0));
        if (count == 0)
            g.drawString(
                    font,
                    fit(text(right ? "no_placements" : "no_loot").getString(), w - 12),
                    x + 6,
                    TOP + 8,
                    MusicScreenStyle.MUTED,
                    false);
    }

    private void editSelected() {
        if (selected() != null) minecraft.setScreen(new LootPlacementScreen(this, selected()));
    }

    private void removeSelected() {
        var p = selected();
        if (p == null) return;
        minecraft.setScreen(
                new MusicConfirmationScreen(
                        this,
                        text("remove.title"),
                        text("remove.message", p.table),
                        () -> {
                            draft.loot.remove(p);
                            selectedId = null;
                            minecraft.setScreen(this);
                        },
                        () -> {},
                        false));
    }

    private void updateActions() {
        if (edit != null) {
            edit.active = selected() != null;
            remove.active = selected() != null;
        }
    }

    @Override
    public void tick() {
        super.tick();
        updateActions();
    }

    private void applyAndClose() {
        target.loot = DiscDraft.copy(draft).loot;
        minecraft.setScreen(parent);
    }

    @Override
    public void onClose() {
        if (initial.equals(DiscDraft.state(draft))) minecraft.setScreen(parent);
        else
            minecraft.setScreen(
                    MusicConfirmationScreen.unsaved(
                            this, this::applyAndClose, () -> minecraft.setScreen(parent)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (super.mouseClicked(e, twice)) return true;
        if (e.button() != org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        for (int side = 0; side < 2; side++) {
            boolean right = side == 1;
            int x = right ? rightX() : 8, w = panelWidth();
            if (RecipeStyleScrollBar.hit(
                    e.x(), e.y(), x + w - 14, TOP + 1, bottom() - TOP - 2, maxScroll(right))) {
                drag = side;
                updateScroll(e.y());
                return true;
            }
            if (inside(e.x(), e.y(), x + 1, TOP, w - 18, visible() * ROW)) {
                int i = (right ? selectedScroll : sourceScroll) + ((int) e.y() - TOP) / ROW;
                if (right && i < placements().size()) {
                    selectedId = placements().get(i).table;
                    if (twice) editSelected();
                    return true;
                }
                if (!right && i < sources().size()) {
                    addTable(sources().get(i));
                    return true;
                }
            }
        }
        return false;
    }

    private void updateScroll(double y) {
        int value =
                RecipeStyleScrollBar.valueFromMouse(
                        y, TOP + 1, bottom() - TOP - 2, maxScroll(drag == 1));
        if (drag == 1) selectedScroll = value;
        else sourceScroll = value;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (drag >= 0) {
            updateScroll(e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        boolean old = drag >= 0;
        drag = -1;
        return super.mouseReleased(e) || old;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        for (int side = 0; side < 2; side++) {
            boolean right = side == 1;
            int x = right ? rightX() : 8;
            if (v != 0 && inside(mx, my, x, TOP, panelWidth(), bottom() - TOP)) {
                int value =
                        Math.max(
                                0,
                                Math.min(
                                        maxScroll(right),
                                        (right ? selectedScroll : sourceScroll)
                                                - (int) Math.signum(v)));
                if (right) selectedScroll = value;
                else sourceScroll = value;
                return true;
            }
        }
        return super.mouseScrolled(mx, my, h, v);
    }
}
