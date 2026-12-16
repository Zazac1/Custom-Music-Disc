package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscLibrary;
import fr.zazac1.mp3musicdiscs.WorldDiscAssignments;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.List;

final class DiscLibraryScreen extends DiscListScreen {
    private final MusicDiscsScreen parent;
    private final boolean globalPicker;
    private Button edit, export, libraryAction;

    DiscLibraryScreen(MusicDiscsScreen parent) {
        this(parent, false);
    }

    DiscLibraryScreen(MusicDiscsScreen parent, boolean globalPicker) {
        super("library");
        this.parent = parent;
        this.globalPicker = globalPicker;
    }

    @Override
    protected DiscTarget target() {
        return globalPicker ? DiscTarget.GLOBAL : parent.target;
    }

    @Override
    protected List<DiscDefinition> library() {
        return target().discs();
    }

    @Override
    protected void addActions() {
        button("back", 8, height - 26, Math.min(86, width / 4), this::onClose);
        int footerW = Math.min(200, width - 2 * (Math.min(86, width / 4) + 16));
        iconButton(
                "import",
                MusicSprites.ADD,
                (width - footerW) / 2,
                height - 26,
                footerW,
                20,
                () ->
                        minecraft.gui.setScreen(
                                new Mp3ImportScreen(
                                        this, parent.allowLootConfiguration, target())));
        libraryAction =
                button(
                        globalPicker && parent.target.isWorld()
                                ? "add_from_library"
                                : target().isWorld() ? "global_library" : "select_target",
                        width - 148,
                        2,
                        140,
                        this::openGlobal);
        libraryAction.setHeight(16);
        edit =
                button(
                        "edit",
                        width - 112,
                        detailsY() + 4,
                        96,
                        () -> {
                            if (selected() != null) activate(selected());
                        });
        export = button("export_library", width - 212, detailsY() + 4, 96, this::exportSelected);
        export.setTooltip(
                net.minecraft.client.gui.components.Tooltip.create(text("export_library_tooltip")));
        updateActions();
        if (DiscLibrary.remoteEditing()) {
            libraryAction.active = false;
            libraryAction.setVisible(false);
        }
    }

    private void openGlobal() {
        if (DiscLibrary.remoteEditing()) return;
        if (globalPicker && parent.target.isWorld()) {
            int count = DiscLibrary.config().importable(parent.target.id());
            minecraft.gui.setScreen(
                    new MusicConfirmationScreen(
                            this,
                            text("add_from_library"),
                            text("import_library_message", count, parent.target.displayName()),
                            () -> {
                                if (!DiscLibrary.change(
                                        config ->
                                                config.importLibrary(
                                                        parent.target.id(),
                                                        parent.target.name()))) {
                                    error = text("save_failed").getString();
                                    minecraft.gui.setScreen(this);
                                } else {
                                    WorldDiscAssignments.reload();
                                    minecraft.gui.setScreen(new DiscLibraryScreen(parent));
                                }
                            },
                            () -> {},
                            false));
        } else if (target().isWorld()) minecraft.gui.setScreen(new DiscLibraryScreen(parent, true));
        else
            minecraft.gui.setScreen(
                    new DiscTargetSelectScreen(
                            this,
                            next -> {
                                var selectedHome = parent.createTargetScreen(next);
                                return selectedHome == parent
                                        ? selectedHome
                                        : new DiscLibraryScreen(selectedHome, true);
                            }));
    }

    private void exportSelected() {
        DiscDefinition disc = selected();
        if (disc == null || !target().isWorld()) return;
        minecraft.gui.setScreen(
                new MusicConfirmationScreen(
                        this,
                        text("export_library"),
                        text("export_library_message", disc.name),
                        () -> {
                            if (!DiscLibrary.change(config -> config.exportToLibrary(disc)))
                                error = text("save_failed").getString();
                            minecraft.gui.setScreen(this);
                        },
                        () -> {},
                        false));
    }

    private void updateActions() {
        if (DiscLibrary.remoteEditing()) {
            if (libraryAction != null) {
                libraryAction.active = false;
                libraryAction.setVisible(false);
            }
            if (edit != null) {
                edit.active = selected() != null;
                edit.setVisible(edit.active);
            }
            if (export != null) {
                export.active = false;
                export.setVisible(false);
            }
            return;
        }
        if (libraryAction != null) {
            libraryAction.active =
                    !globalPicker
                            || !parent.target.isWorld()
                            || DiscLibrary.config().importable(parent.target.id()) > 0;
            libraryAction.setTooltip(
                    net.minecraft.client.gui.components.Tooltip.create(
                            libraryAction.active
                                    ? libraryAction.getMessage()
                                    : text("nothing_to_import")));
        }
        if (edit != null) {
            edit.active = selected() != null;
            edit.setVisible(edit.active);
        }
        if (export != null) {
            export.active = selected() != null && target().isWorld();
            export.setVisible(export.active);
        }
    }

    @Override
    public void tick() {
        super.tick();
        updateActions();
    }

    @Override
    protected boolean allowsLoot() {
        return parent.allowLootConfiguration;
    }

    @Override
    protected Component rowAction(DiscDefinition disc) {
        return target().isWorld() || !parent.allowLootConfiguration
                ? super.rowAction(disc)
                : text(disc.all_worlds ? "all_worlds_on" : "all_worlds_off");
    }

    @Override
    protected Component rowTooltip(DiscDefinition disc) {
        return target().isWorld() ? super.rowTooltip(disc) : text("all_worlds_hint");
    }

    @Override
    protected void configureLoot(DiscDefinition disc) {
        if (target().isWorld())
            minecraft.gui.setScreen(new DiscEditorScreen(this, disc, true, true));
        else {
            if (!DiscLibrary.change(
                    config -> {
                        disc.all_worlds = !disc.all_worlds;
                        config.synchronizeKnownWorlds();
                    })) error = text("save_failed").getString();
            else WorldDiscAssignments.reload();
        }
    }

    @Override
    protected void activate(DiscDefinition disc) {
        minecraft.gui.setScreen(new DiscEditorScreen(this, disc, parent.allowLootConfiguration));
    }

    @Override
    protected void deleteDisc(DiscDefinition disc) {
        minecraft.gui.setScreen(
                new MusicConfirmationScreen(
                        this,
                        text("delete.title"),
                        text("delete.message", disc.name),
                        () -> {
                            if (!DiscLibrary.change(
                                    config -> {
                                        config.library(target().id(), target().name())
                                                .removeIf(value -> value.id.equals(disc.id));
                                        if (!target().isWorld()) config.synchronizeKnownWorlds();
                                    })) error = text("save_failed").getString();
                            else {
                                if (disc.id.equals(selectedId)) selectedId = null;
                                WorldDiscAssignments.reload();
                            }
                            minecraft.gui.setScreen(this);
                        },
                        () -> {},
                        false));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(
                globalPicker && parent.target.isWorld() ? new DiscLibraryScreen(parent) : parent);
    }
}
