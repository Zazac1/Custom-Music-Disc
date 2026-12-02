package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.renderer.texture.NativeImage;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.WorldDiscAssignments;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.EditBox;
import net.minecraft.client.gui.screen.Screen;
import fr.zazac1.mp3musicdiscs.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.Items;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

/** Direct save-folder scan: no asynchronous vanilla world-list omissions. */
final class DiscTargetSelectScreen extends LegacyInputScreen {
    // Vanilla world entries are compact: 32px thumbnail and three 12px text lines.
    private static final int ROW = 42;
    private static final DateTimeFormatter LAST_PLAYED_FORMAT =
            DateTimeFormatter.ofPattern("M/d/yy, h:mm a", Locale.US)
                    .withZone(ZoneId.systemDefault());
    private final Screen parent;
    private final Function<DiscTarget, Screen> selectedScreen;
    private final List<LocalWorld> worlds = new ArrayList<>();
    private EditBox search;
    private int scroll;
    private boolean dragging;
    private String query = "";

    DiscTargetSelectScreen(MusicDiscsScreen parent) {
        this(parent, parent::createTargetScreen);
    }

    DiscTargetSelectScreen(Screen parent, Function<DiscTarget, Screen> selectedScreen) {
        super(fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.select_target"));
        this.parent = parent;
        this.selectedScreen = selectedScreen;
    }

    private void selectTarget(DiscTarget target) {
        minecraft.setScreen(selectedScreen.apply(target));
    }

    @Override
    protected void init() {
        scanWorlds();
        addRenderableWidget(
                Button.builder(
                                fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.global_library"),
                                b -> selectTarget(DiscTarget.GLOBAL))
                        .bounds(width / 2 - 110, 26, 220, 20)
                        .build());
        search =
                new EditBox(
                        font,
                        width / 2 - 100,
                        52,
                        200,
                        18,
                        fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.search_worlds"));
        search.setHint(fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.search"));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            scroll = 0;
        });
        addRenderableWidget(search);
        addRenderableWidget(
                Button.builder(
                                fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.back"),
                                b -> minecraft.setScreen(parent))
                        .bounds(width / 2 - 55, height - 28, 110, 20)
                        .build());
    }

    private void scanWorlds() {
        worlds.clear();
        try {
            Path saves = minecraft.getLevelSource().getBaseDir();
            if (saves == null || !Files.isDirectory(saves)) return;
            try (Stream<Path> entries = Files.list(saves)) {
                entries.filter(Files::isDirectory)
                        .filter(path -> Files.isRegularFile(path.resolve("level.dat")))
                        .map(this::createWorld)
                        .sorted(
                                Comparator.comparingLong(LocalWorld::lastPlayedAt)
                                        .reversed()
                                        .thenComparing(
                                                LocalWorld::name, String.CASE_INSENSITIVE_ORDER))
                        .forEach(worlds::add);
            }
        } catch (IOException | RuntimeException ignored) {
            // A save can be in use; all other valid folders still remain visible.
        }
    }

    private LocalWorld createWorld(Path directory) {
        String id = WorldDiscAssignments.worldId(directory);
        String folderName = directory.getFileName().toString();
        WorldDetails details = readWorldDetails(directory, folderName);
        String name =
                id.equals(WorldDiscAssignments.activeWorldId())
                                && !fr.zazac1.mp3musicdiscs.Java8.isBlank(WorldDiscAssignments.activeWorldName())
                        ? WorldDiscAssignments.activeWorldName()
                        : details.name;
        return new LocalWorld(
                id,
                name,
                details.lastPlayed,
                details.lastPlayedAt,
                details.description,
                loadIcon(directory, id));
    }

    /** Reads only the save metadata, never opens or locks a world. */
    private WorldDetails readWorldDetails(Path directory, String fallbackName) {
        try {
            CompoundNBT data =
                    CompressedStreamTools.readCompressed(
                                    directory.resolve("level.dat").toFile())
                            .getCompound("Data");
            String name = (data.contains("LevelName") ? data.getString("LevelName") : fallbackName);
            long lastPlayed = data.getLong("LastPlayed");
            int gameType = data.getInt("GameType");
            String mode =
                    switch (gameType) {
                        case 1 ->
                                fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.creative").getString();
                        case 2 ->
                                fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.adventure").getString();
                        case 3 ->
                                fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.spectator").getString();
                        default ->
                                fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.survival").getString();
                    };
            String commands =
                    data.getBoolean("allowCommands")
                            ? fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.commands").getString()
                            : "";
            String version = data.getCompound("Version").getString("Name");
            if (fr.zazac1.mp3musicdiscs.Java8.isBlank(version)) version = fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.unknown_version").getString();
            String played =
                    lastPlayed > 0
                            ? name
                                    + " ("
                                    + LAST_PLAYED_FORMAT.format(Instant.ofEpochMilli(lastPlayed))
                                    + ")"
                            : name;
            return new WorldDetails(
                    name,
                    played,
                    lastPlayed,
                    mode
                            + commands
                            + fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.version", version)
                                    .getString());
        } catch (IOException | RuntimeException ignored) {
            return new WorldDetails(
                    fallbackName,
                    fallbackName,
                    0L,
                    fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.world.local").getString());
        }
    }

    private WorldIcon loadIcon(Path directory, String id) {
        Path iconPath = directory.resolve("icon.png");
        if (!Files.isRegularFile(iconPath)) return null;
        try (InputStream input = Files.newInputStream(iconPath)) {
            NativeImage image = NativeImage.read(input);
            ResourceLocation textureId =
                    new ResourceLocation(
                            Mp3MusicDiscsMod.MOD_ID,
                            "dynamic/target_worlds/" + id.replaceAll("[^a-z0-9_./-]", "_"));
            WorldIcon icon = new WorldIcon(textureId, image.getWidth(), image.getHeight());
            minecraft
                    .getTextureManager()
                    .register(
                            textureId,
                            new DynamicTexture(image));
            return icon;
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private List<LocalWorld> visibleWorlds() {
        String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        return query.isEmpty()
                ? worlds
                : worlds.stream()
                        .filter(world -> world.name.toLowerCase(Locale.ROOT).contains(query))
                        .collect(java.util.stream.Collectors.toList());
    }

    private int rowsAreaTop() {
        return 78;
    }

    private int rowsBottom() {
        return height - 36;
    }

    private int visibleRows() {
        return Math.max(1, (rowsBottom() - rowsAreaTop()) / ROW);
    }

    private int shownRows() {
        return Math.min(visibleRows(), visibleWorlds().size());
    }

    private int rowsTop() {
        return rowsAreaTop();
    }

    private int listX() {
        return (width - listW()) / 2;
    }

    private int listW() {
        return Math.min(320, width - 32);
    }

    private int maxScroll() {
        return Math.max(0, visibleWorlds().size() - visibleRows());
    }

    private boolean hasScrollBar() {
        return maxScroll() > 0;
    }

    private int scrollBarX() {
        return listX() + listW() + 4;
    }

    private void setScrollFromMouse(double mouseY) {
        int max = maxScroll();
        if (max == 0) return;
        int trackHeight = rowsBottom() - rowsTop();
        int thumbHeight = Math.max(12, trackHeight * visibleRows() / visibleWorlds().size());
        int travel = trackHeight - thumbHeight;
        scroll =
                Math.max(
                        0,
                        Math.min(
                                max,
                                (int)
                                        Math.round(
                                                (mouseY - rowsTop() - thumbHeight / 2.0)
                                                        * max
                                                        / travel)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean focused) {
        if (super.mouseClicked(click, focused)) return true;
        if (click.button() != org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return false;
        if (hasScrollBar()
                && click.x() >= scrollBarX() - 2
                && click.x() <= scrollBarX() + 8
                && click.y() >= rowsTop()
                && click.y() < rowsBottom()) {
            dragging = true;
            setScrollFromMouse(click.y());
            return true;
        }
        scroll = Math.min(scroll, maxScroll());
        List<LocalWorld> shown = visibleWorlds();
        for (int row = 0; row < shownRows(); row++) {
            int index = scroll + row;
            if (index >= shown.size()) break;
            int y = rowsTop() + row * ROW;
            if (click.x() >= listX()
                    && click.x() < listX() + listW()
                    && click.y() >= y
                    && click.y() < y + ROW) {
                LocalWorld world = shown.get(index);
                selectTarget(new DiscTarget(world.id, world.name));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double dx, double dy) {
        if (dragging) {
            setScrollFromMouse(click.y());
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        boolean handled = dragging;
        dragging = false;
        return super.mouseReleased(click) || handled;
    }

    @Override
    public boolean mouseScrolled(
            double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseY < rowsTop() || mouseY >= rowsBottom())
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        scroll = Math.max(0, Math.min(scroll - (int) verticalAmount, maxScroll()));
        return true;
    }

    @Override
    public void render(
            GuiGraphics context, int mouseX, int mouseY, float delta) {
        // Draw the normal screen background before the target list.
        context.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        context.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
        scroll = Math.min(scroll, maxScroll());
        List<LocalWorld> shown = visibleWorlds();
        for (int row = 0; row < shownRows(); row++) {
            int index = scroll + row;
            if (index >= shown.size()) break;
            LocalWorld world = shown.get(index);
            int y = rowsTop() + row * ROW;
            boolean hovered =
                    mouseX >= listX()
                            && mouseX < listX() + listW()
                            && mouseY >= y
                            && mouseY < y + ROW;
            context.fill(
                    listX(), y, listX() + listW(), y + ROW - 1, hovered ? 0x77335A42 : 0x66101010);
            drawBox(context, listX(), y, listW(), ROW, hovered ? 0xFFFFFFFF : 0xFF505050);
            if (world.icon != null) {
                context.blit(

                        world.icon.id,
                        listX() + 4,
                        y + 5,
                        0,
                        0,
                        32,
                        32,
                        world.icon.width,
                        world.icon.height);
            } else {
                context.renderItem(MusicDisplayStacks.stack(Items.GRASS_BLOCK), listX() + 12, y + 13);
            }
            context.drawString(font, fit(world.name), listX() + 42, y + 4, 0xFFFFFFFF, true);
            context.drawString(font, fit(world.lastPlayed), listX() + 42, y + 16, 0xFFAAAAAA, false);
            context.drawString(font, fit(world.description), listX() + 42, y + 28, 0xFFAAAAAA, false);
        }
        if (hasScrollBar()) drawScrollBar(context);
        if (shown.isEmpty())
            context.drawCenteredString(
                    font,
                    fr.zazac1.mp3musicdiscs.Texts.translatable("mp3musicdiscs.no_worlds"),
                    width / 2,
                    rowsTop() + 12,
                    0xAAAAAA);
    }

    private String fit(String text) {
        return font.plainSubstrByWidth(text, listW() - 48);
    }

    private void drawScrollBar(GuiGraphics context) {
        int trackTop = rowsTop();
        int trackHeight = rowsBottom() - trackTop;
        int thumbHeight = Math.max(12, trackHeight * visibleRows() / visibleWorlds().size());
        int travel = trackHeight - thumbHeight;
        int thumbY = trackTop + (maxScroll() == 0 ? 0 : travel * scroll / maxScroll());
        context.fill(scrollBarX(), trackTop, scrollBarX() + 6, rowsBottom(), 0xFF5A5A5A);
        context.fill(scrollBarX(), thumbY, scrollBarX() + 6, thumbY + thumbHeight, 0xFFAAAAAA);
        drawBox(context, scrollBarX(), thumbY, 6, thumbHeight, 0xFFEEEEEE);
    }

    private void drawBox(GuiGraphics context, int x, int y, int w, int h, int color) {
        context.hLine(x, x + w - 1, y, color);
        context.hLine(x, x + w - 1, y + h - 1, color);
        context.vLine(x, y, y + h - 1, color);
        context.vLine(x + w - 1, y, y + h - 1, color);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @com.github.bsideup.jabel.Desugar

    private record WorldIcon(ResourceLocation id, int width, int height) {}

    @com.github.bsideup.jabel.Desugar

    private record WorldDetails(
            String name, String lastPlayed, long lastPlayedAt, String description) {}

    @com.github.bsideup.jabel.Desugar

    private record LocalWorld(
            String id,
            String name,
            String lastPlayed,
            long lastPlayedAt,
            String description,
            WorldIcon icon) {}
}
