package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscLibrary;
import fr.zazac1.mp3musicdiscs.WorldDiscAssignments;

import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

/** Target selector and home entries follow Custom Recipe's ConfigScreen. */
public final class MusicDiscsScreen extends MusicScreen {
    private final Screen parent;
    private boolean demonstration;

    static MusicDiscsScreen demonstration(Screen parent) {
        var screen = new MusicDiscsScreen(parent, true, false, DiscTarget.GLOBAL);
        screen.demonstration = true;
        return screen;
    }
    final boolean allowLootConfiguration;
    private final boolean targetLocked;
    final DiscTarget target;

    private MusicDiscsScreen(Screen parent, boolean allowLoot, boolean locked, DiscTarget target) {
        super("title");
        this.parent = parent;
        allowLootConfiguration = allowLoot;
        targetLocked = locked;
        this.target = target;
        if (target.isWorld() && !DiscLibrary.remoteEditing()) {
            var world = target.discs();
            var backup = new java.util.ArrayList<>(world);
            if (DiscLibrary.config().synchronizeAutomatic(target.id(), target.name())
                    && !DiscLibrary.save()) {
                world.clear();
                world.addAll(backup);
                error = text("save_failed").getString();
            }
        }
    }

    public static MusicDiscsScreen fromModMenu(Screen parent) {
        ClientMusicNetwork.endEditing();
        var config = DiscLibrary.config();
        DiscTarget target =
                config.default_editor_target_id.equals("global")
                        ? DiscTarget.GLOBAL
                        : new DiscTarget(
                                config.default_editor_target_id, config.default_editor_target_name);
        return new MusicDiscsScreen(parent, true, false, target);
    }

    public static MusicDiscsScreen fromPauseMenu(Screen parent) {
        if (ClientMusicNetwork.canOpenEditor()) return ClientMusicNetwork.editor(parent);
        return new MusicDiscsScreen(parent, true, true, currentTarget());
    }

    public static MusicDiscsScreen fromServerCommand(Screen parent) {
        if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(WorldDiscAssignments.activeWorldId())) return fromPauseMenu(parent);
        return ClientMusicNetwork.editor(parent);
    }

    static MusicDiscsScreen server(Screen parent, DiscTarget target) {
        return new MusicDiscsScreen(parent, true, true, target);
    }

    private static DiscTarget currentTarget() {
        return fr.zazac1.mp3musicdiscs.Java8.isBlank(WorldDiscAssignments.activeWorldId())
                ? DiscTarget.GLOBAL
                : new DiscTarget(
                        WorldDiscAssignments.activeWorldId(),
                        WorldDiscAssignments.activeWorldName());
    }

    MusicDiscsScreen createTargetScreen(DiscTarget next) {
        var config = DiscLibrary.config();
        String oldId = config.default_editor_target_id, oldName = config.default_editor_target_name;
        config.default_editor_target_id = next.id();
        config.default_editor_target_name = next.name();
        if (!DiscLibrary.save()) {
            config.default_editor_target_id = oldId;
            config.default_editor_target_name = oldName;
            error = text("save_failed").getString();
            return this;
        }
        return new MusicDiscsScreen(parent, allowLootConfiguration, targetLocked, next);
    }

    @Override
    protected void init() {
        int w = Math.min(260, width - 32), x = (width - w) / 2;
        int top = Math.max(36, (height - 168) / 2);
        addLegacyRenderable((g, mx, my, d) -> {
            g.drawCenteredString(font, title, width / 2, top - 27, MusicScreenStyle.INK);
            if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(error))
                g.drawCenteredString(
                        font,
                        fit(error, width - 24),
                        width / 2,
                        height - 17,
                        MusicScreenStyle.DANGER);
        });
        Button select =
                homeEntry(
                        x,
                        top,
                        w,
                        "select_target",
                        target.displayName(),
                        Items.MAP,
                        () -> minecraft.setScreen(new DiscTargetSelectScreen(this)));
        select.active = !targetLocked;
        if (targetLocked) select.setTooltip(Tooltip.create(text("current_world_locked")));
        homeEntry(
                x,
                top + 36,
                w,
                "library",
                text("disc_count", demonstration ? 1 : target.discs().size()).getString(),
                Items.BOOKSHELF,
                () -> minecraft.setScreen(new DiscLibraryScreen(this)));
        homeEntry(
                x,
                top + 72,
                w,
                "import",
                null,
                null,
                () ->
                        minecraft.setScreen(
                                new Mp3ImportScreen(this, allowLootConfiguration, target)));
        homeEntry(
                x,
                top + 108,
                w,
                "share.title",
                null,
                Items.CHEST,
                () -> minecraft.setScreen(new DiscSharingScreen(this)));
        button("back", x, top + 148, w, this::onClose);
        addRenderableWidget(Button.builder(fr.zazac1.mp3musicdiscs.Texts.literal("?"),
                        b -> minecraft.setScreen(new GuideScreen(this)))
                .tooltip(Tooltip.create(text("guide.help")))
                .createNarration(s -> text("guide.help"))
                .bounds(width - 28, 6, 20, 20).build());
    }

    private Button homeEntry(
            int x, int y, int w, String label, String subtitle, Item icon, Runnable action) {
        Button result =
                addRenderableWidget(
                        Button.builder(fr.zazac1.mp3musicdiscs.Texts.empty(), b -> action.run())
                                .createNarration(s -> text(label))
                                .bounds(x, y, w, 28)
                                .build());
        addLegacyRenderable((g, mx, my, d) -> {
            g.pose().translate(0, 0, 1);
            if (icon == null) MusicSprites.draw(g, MusicSprites.DISC, x + 12, y + 6, 16, 16);
            else g.renderItem(MusicDisplayStacks.stack(icon), x + 12, y + 6);
            g.drawCenteredString(
                    font,
                    fit(text(label).getString(), w - 64),
                    width / 2,
                    y + (subtitle == null ? 10 : 4),
                    result.active ? MusicScreenStyle.INK : MusicScreenStyle.DIM);
            if (subtitle != null)
                g.drawCenteredString(
                        font,
                        fit(subtitle, w - 64),
                        width / 2,
                        y + 15,
                        result.active ? MusicScreenStyle.MUTED : MusicScreenStyle.DIM);
        });
        return result;
    }

    @Override
    public void onClose() {
        ClientMusicNetwork.endEditing();
        minecraft.setScreen(parent);
    }
}
