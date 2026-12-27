package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;

import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Numeric fields and draft application adapted from LootEntryEditorScreen. */
final class LootPlacementScreen extends MusicFormScreen {
    private final Screen parent;
    private final DiscDefinition.LootPlacement original;
    private String weight, min, max, chance;
    private final String initial;
    private boolean enabled;

    LootPlacementScreen(Screen parent, DiscDefinition.LootPlacement p) {
        super(parent, "placement", 202);
        this.parent = parent;
        original = p;
        weight = "" + p.weight;
        chance = "" + p.chance_percent;
        min = "" + p.min_count;
        max = "" + p.max_count;
        enabled = p.enabled;
        initial = state();
    }

    private String state() {
        return chance + ":" + weight + ":" + min + ":" + max + ":" + enabled;
    }

    @Override
    protected void init() {
        int w = fieldW(), x = fieldX(), y = panelY() + 26, nw = (w - 24) / 4;
        addRenderableWidget(
                Button.builder(
                                text(enabled ? "enabled" : "disabled"),
                                b -> {
                                    enabled = !enabled;
                                    b.setMessage(text(enabled ? "enabled" : "disabled"));
                                })
                        .bounds(x, y + 24, w, 20)
                        .build());
        field("weight", x, y + 67, nw, weight, v -> weight = v);
        field("minimum", x + nw + 8, y + 67, nw, min, v -> min = v);
        field("maximum", x + (nw + 8) * 2, y + 67, nw, max, v -> max = v);
        footer("cancel", MusicSprites.REJECT, false, this::cancelForm);
        field("chance_percent", x + (nw + 8) * 3, y + 67, nw, chance, v -> chance = v);
        footer("apply", MusicSprites.ACCEPT, true, this::applyAndClose);
    }

    @Override
    protected void drawForm(fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics g, int mx, int my) {
        int x = fieldX(), y = panelY() + 26, w = fieldW(), nw = (w - 24) / 4;
        g.drawString(font, fit(original.table, w), x, y + 5, MusicScreenStyle.ACCENT, false);
        g.drawString(font, text("weight"), x, y + 56, MusicScreenStyle.MUTED, true);
        g.drawString(font, text("minimum"), x + nw + 8, y + 56, MusicScreenStyle.MUTED, true);
        g.drawString(font, text("maximum"), x + (nw + 8) * 2, y + 56, MusicScreenStyle.MUTED, true);
        g.drawString(font, text("chance_percent"), x + (nw + 8) * 3, y + 56, MusicScreenStyle.MUTED, true);
        int lineY = y + 99;
        for (var line : font.split(text("placement_hint"), w)) {
            g.drawString(font, line, x, lineY, MusicScreenStyle.MUTED, false);
            lineY += 10;
        }
    }

    private void field(
            String key,
            int x,
            int y,
            int w,
            String value,
            java.util.function.Consumer<String> change) {
        EditBox box = new EditBox(font, x, y, w, 20, text(key));
        box.setMaxLength(5);
        box.setValue(value);
        box.setResponder(change);
        addRenderableWidget(box);
    }

    private void applyAndClose() {
        try {
            int a = Integer.parseInt(weight), b = Integer.parseInt(min), c = Integer.parseInt(max);
            int percent = Integer.parseInt(chance);
            if (percent < 0 || percent > 100 || a < 1 || a > 10000 || b < 1 || c < b || c > 64)
                throw new IllegalArgumentException();
            original.weight = a;
            original.chance_percent = percent;
            original.min_count = b;
            original.max_count = c;
            original.enabled = enabled;
            minecraft.setScreen(parent);
        } catch (IllegalArgumentException ex) {
            error = text("invalid_numbers").getString();
            minecraft.setScreen(this);
        }
    }

    @Override
    protected void cancelModal() {
        cancelForm();
    }

    private void cancelForm() {
        if (initial.equals(state())) minecraft.setScreen(parent);
        else
            minecraft.setScreen(
                    MusicConfirmationScreen.unsaved(
                            this, this::applyAndClose, () -> minecraft.setScreen(parent)));
    }
}
