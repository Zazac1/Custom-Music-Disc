package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.AudioConversion;
import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscLibrary;

import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import net.minecraft.client.gui.screen.Screen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

final class Mp3ImportScreen extends MusicFormScreen {
    private final Screen parent;
    private final boolean allowLoot;
    private final DiscTarget target;
    private EditBox path;
    private String value = "";

    Mp3ImportScreen(Screen parent, boolean allowLoot) {
        this(
                parent,
                allowLoot,
                parent instanceof MusicDiscsScreen home
                        ? home.target
                        : parent instanceof DiscLibraryScreen library
                                ? library.target()
                                : DiscTarget.GLOBAL);
    }

    Mp3ImportScreen(Screen parent, boolean allowLoot, DiscTarget target) {
        super(parent, "import", 164);
        this.parent = parent;
        this.allowLoot = allowLoot;
        this.target = target;
    }

    @Override
    protected void init() {
        path = new EditBox(font, fieldX(), panelY() + 65, fieldW(), 20, text("file_path"));
        path.setMaxLength(4096);
        path.setHint(fr.zazac1.mp3musicdiscs.Texts.literal("C:/Music/track.mp3"));
        path.setValue(value);
        path.setResponder(v -> {
            value = v;
            error = "";
        });
        addRenderableWidget(path);
        setInitialFocus(path);
        footer("cancel", MusicSprites.REJECT, false, this::cancelModal);
        footer("import_action", MusicSprites.ADD, true, this::importFile);
    }

    @Override
    protected void drawForm(fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics g, int mx, int my) {
        int x = fieldX(), y = panelY();
        g.drawString(
                font,
                fit(target.displayName(), fieldW()),
                x,
                y + 31,
                MusicScreenStyle.ACCENT,
                false);
        g.drawString(font, text("file_path"), x, y + 54, MusicScreenStyle.MUTED, true);
        g.drawString(
                font,
                fit(text("import_hint").getString(), fieldW()),
                x,
                y + 96,
                MusicScreenStyle.MUTED,
                false);
    }

    private void importFile() {
        String input = value.trim();
        if (input.length() >= 2 && input.startsWith("\"") && input.endsWith("\""))
            input = input.substring(1, input.length() - 1).trim();
        if (fr.zazac1.mp3musicdiscs.Java8.isBlank(input)) {
            error = text("import_no_path").getString();
            return;
        }
        try {
            Path selected = java.nio.file.Paths.get(input).toAbsolutePath().normalize();
            if (!Files.isRegularFile(selected)) {
                error = text("import_not_found").getString();
                return;
            }
            String filename = selected.getFileName().toString().toLowerCase(Locale.ROOT);
            if (!filename.endsWith(".mp3") && !filename.endsWith(".ogg")) {
                error = text("import_not_mp3").getString();
                return;
            }
            DiscDefinition disc = new DiscDefinition();
            if (fr.zazac1.mp3musicdiscs.DiscLibrary.remoteEditing()) {
                ClientMusicNetwork.importFile(selected, parent);
                return;
            }
            disc.name = selected.getFileName().toString().replaceFirst("(?i)\\.(?:mp3|ogg)$", "");
            target.discs().add(disc);
            if (!DiscLibrary.save()) {
                target.discs().remove(disc);
                error = text("save_failed").getString();
                return;
            }
            AudioConversion.importAndConvert(disc, selected);
            if (fr.zazac1.mp3musicdiscs.Java8.isBlank(disc.source_mp3)) {
                target.discs().remove(disc);
                DiscLibrary.save();
                error = text("import_failed").getString();
                return;
            }
            minecraft.setScreen(new DiscEditorScreen(parent, disc, allowLoot));
        } catch (java.nio.file.InvalidPathException ex) {
            error = text("import_invalid").getString();
        } catch (Exception ex) {
            error = text("import_failed").getString();
        }
    }
}
