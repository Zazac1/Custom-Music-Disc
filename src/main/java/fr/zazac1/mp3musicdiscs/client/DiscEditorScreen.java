package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscLibrary;

import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import net.minecraft.client.gui.screen.Screen;

final class DiscEditorScreen extends MusicScreen {
    private final Screen parent;
    private final DiscDefinition original, draft;
    private final String initial;
    private final boolean allowLoot;
    private boolean openLoot;

    DiscEditorScreen(Screen parent, DiscDefinition disc, boolean allowLoot) {
        this(parent, disc, allowLoot, false);
    }

    DiscEditorScreen(Screen parent, DiscDefinition disc, boolean allowLoot, boolean openLoot) {
        super("editor");
        this.parent = parent;
        original = disc;
        draft = DiscDraft.copy(disc);
        initial = DiscDraft.state(draft);
        this.allowLoot = allowLoot;
        this.openLoot = openLoot;
    }

    @Override
    protected int errorY() {
        return 25;
    }

    @Override
    protected void init() {
        int x = 12, top = 38, bottom = height - 36;
        int leftW = Math.max(112, Math.min(280, (width - 36) * 2 / 5));
        int right = x + leftW + 12, rightW = width - right - 12;
        int lootY = bottom - 28, paintY = allowLoot ? lootY - 26 : lootY;
        addLegacyRenderable((g, mx, my, d) -> {
            heading(g);
            MusicScreenStyle.panel(g, x, top, x + leftW, bottom);
            MusicScreenStyle.panel(g, right, top, right + rightW, bottom);
            g.drawString(font, text("editor_details"), x + 6, top + 8, MusicScreenStyle.ACCENT, false);
            label(g, "disc_name", x + 6, top + 31);
            label(g, "description", x + 6, top + 70);
            label(g, "audio_column", x + 6, top + 114);
            g.drawString(
                    font,
                    fit(text("audio." + original.audio_status).getString(), leftW - 12),
                    x + 6,
                    top + 128,
                    0xFF88CCFF,
                    false);
            g.drawString(
                    font,
                    fit(text("loot_sources_count", draft.loot.size()).getString(), leftW - 12),
                    x + 6,
                    top + 150,
                    MusicScreenStyle.MUTED,
                    false);
            if (inside(mx, my, x + 6, top + 150, leftW - 12, 10)
                    && font.width(text("loot_sources_count", draft.loot.size())) > leftW - 12)
                tooltip(g, text("loot_sources_count", draft.loot.size()).getString(), mx, my);
            if (inside(mx, my, x + 4, top + 112, leftW - 8, 36) && !fr.zazac1.mp3musicdiscs.Java8.isBlank(original.audio_error))
                tooltip(g, original.audio_error, mx, my);
            g.drawString(font, text("preview"), right + 6, top + 8, MusicScreenStyle.ACCENT, false);
            int previewTop = top + 26, previewBottom = paintY - 10;
            int size =
                    Math.max(16, Math.min(128, Math.min(rightW - 24, previewBottom - previewTop)));
            DiscPreview.draw(
                    g,
                    right + (rightW - size) / 2,
                    previewTop + Math.max(0, (previewBottom - previewTop - size) / 2),
                    size,
                    draft.appearance);
        });
        EditBox name = new EditBox(font, x + 6, top + 42, leftW - 12, 20, text("disc_name"));
        name.setMaxLength(128);
        name.setValue(draft.name);
        name.setResponder(v -> draft.name = v);
        addRenderableWidget(name);
        setInitialFocus(name);
        EditBox description =
                new EditBox(font, x + 6, top + 81, leftW - 12, 20, text("description"));
        description.setMaxLength(120);
        description.setValue(draft.description);
        description.moveCursorToStart();
        description.setResponder(v -> draft.description = v);
        addRenderableWidget(description);
        button(
                "paint.open",
                right + 6,
                paintY,
                rightW - 12,
                () -> minecraft.setScreen(new DiscPaintScreen(this, draft.appearance)));
        if (allowLoot)
            button(
                    "loot",
                    right + 6,
                    lootY,
                    rightW - 12,
                    () -> minecraft.setScreen(new LootConfigurationScreen(this, draft)));
        iconButton(
                "cancel",
                MusicSprites.REJECT,
                width / 2 - 104,
                height - 28,
                100,
                20,
                this::onClose);
        iconButton(
                "save",
                MusicSprites.ACCEPT,
                width / 2 + 4,
                height - 28,
                100,
                20,
                this::saveAndClose);
        if (openLoot) {
            openLoot = false;
            minecraft.setScreen(new LootConfigurationScreen(this, draft));
        }
    }

    private void saveAndClose() {
        if (draft.name.trim().isEmpty()) {
            error = text("name_required").getString();
            minecraft.setScreen(this);
            return;
        }
        draft.name = draft.name.trim();
        draft.description = draft.description.trim();
        DiscDefinition backup = DiscDraft.copy(original);
        DiscDraft.apply(draft, original);
        if (!DiscLibrary.save()) {
            DiscDraft.apply(backup, original);
            error = text("save_failed").getString();
            minecraft.setScreen(this);
            return;
        }
        Mp3MusicDiscsClient.refreshInventoryAppearance(original);
        fr.zazac1.mp3musicdiscs.WorldDiscAssignments.reload();
        minecraft.setScreen(parent);
    }

    @Override
    public void onClose() {
        if (initial.equals(DiscDraft.state(draft))) minecraft.setScreen(parent);
        else
            minecraft.setScreen(
                    MusicConfirmationScreen.unsaved(
                            this, this::saveAndClose, () -> minecraft.setScreen(parent)));
    }
}
