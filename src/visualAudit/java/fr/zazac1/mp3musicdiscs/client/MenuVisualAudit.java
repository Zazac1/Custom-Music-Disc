package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.*;

import fr.zazac1.mp3musicdiscs.*;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Hand;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/**
 * Real-client capture runner adapted from Custom Recipe's MenuSmokeValidation and
 * VisualValidationRunner. Loads every concrete screen using disposable fixtures; normal builds
 * never include this source set.
 */
public final class MenuVisualAudit implements ClientModInitializer {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final List<Scenario> scenarios = new ArrayList<>();
    private final JsonArray records = new JsonArray();
    private final JsonArray interactionChecks = new JsonArray();
    private Path output;
    private int ticks, stable, index, settle;
    private boolean prepared, opened, requested;
    private volatile boolean captured;
    private volatile String captureError = "";
    private long requestAt;
    private Screen current;
    private final boolean painting =
            System.getProperty("mp3.audit.output", "before").endsWith("-paint");
    private final boolean polish =
            System.getProperty("mp3.audit.output", "before").endsWith("polish-after") || painting;
    private final boolean after =
            !System.getProperty("mp3.audit.output", "before").equals("before");

    @com.github.bsideup.jabel.Desugar

    private record Scenario(String name, Supplier<Screen> screen) {}

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        try {
            if (++ticks > 24000) throw new IllegalStateException("Capture watchdog exceeded");
            if (!prepared) {
                if (client.gui.screen() == null || client.gui.overlay() != null) {
                    stable = 0;
                    return;
                }
                if (++stable < 40) return;
                output =
                        client.gameDirectory
                                .toPath()
                                .resolve(
                                        System.getProperty("mp3.audit.output", "").contains("1-1-1")
                                                ? "../../menu-audit/2026-11-30/"
                                                : "../../menu-audit/2026-11-29/")
                                .resolve(System.getProperty("mp3.audit.output", "before"))
                                .normalize()
                                .toAbsolutePath();
                Files.createDirectories(output);
                client.options.guiScale().set(3);
                client.resizeGui();
                // Disable each reference mod's automatic scale adjustment for a strictly matched
                // viewport.
                for (String base : fr.zazac1.mp3musicdiscs.Java8.list("customrecipe", "customloottables")) {
                    Object config =
                            Class.forName("fr.zazac1." + base + ".ConfigLoader")
                                    .getMethod("get")
                                    .invoke(null);
                    setField(config, "automatic_gui_scale", false);
                    setField(
                            config,
                            "preload_"
                                    + (base.equals("customrecipe") ? "recipes" : "loot_tables")
                                    + "_on_startup",
                            false);
                }
                if (!after) {
                    scenarios.addAll(recipeScenarios());
                    addLootScenarios();
                }
                addMusicScenarios();
                prepared = true;
                return;
            }
            if (index >= scenarios.size()) {
                finish(client);
                return;
            }
            Scenario scenario = scenarios.get(index);
            if (!opened) {
                if (polish) {
                    boolean compact = scenario.name.contains("compact");
                    int windowW = compact ? 960 : 1920, windowH = compact ? 720 : 1080;
                    if (client.getWindow().getScreenWidth() != windowW
                            || client.getWindow().getScreenHeight() != windowH) {
                        client.getWindow().setWindowed(windowW, windowH);
                        return;
                    }
                    client.resizeGui();
                }
                current = scenario.screen.get();
                prepareParents(current, client);
                client.gui.setScreen(current);
                if (after) verifyCurrent(client, scenario.name);
                if (polish && scenario.name.equals("mp3-26-delete-focus")) {
                    current.setFocused(
                            buttons(current).stream()
                                    .filter(b ->
                                            b.getMessage()
                                                    .getString()
                                                    .equals(MusicScreen.text("delete").getString()))
                                    .findFirst()
                                    .orElseThrow());
                }
                opened = true;
                settle = 18;
                System.out.println("[MENU AUDIT] OPEN " + scenario.name);
                return;
            }
            if (polish) {
                double px = -1000, py = -1000;
                if (scenario.name.equals("mp3-25-clear-hover")) {
                    px = (current.width - 17) * 3;
                    py = 39 * 3;
                }
                setField(client.mouseHandler, "xpos", px);
                setField(client.mouseHandler, "ypos", py);
            }
            if (settle-- > 0) return;
            if (!requested) {
                if (client.gui.screen() != current)
                    throw new IllegalStateException(
                            "Unexpected active screen " + client.gui.screen());
                requested = true;
                captured = false;
                captureError = "";
                requestAt = System.nanoTime();
                String name = scenario.name + ".png";
                Path file = client.gameDirectory.toPath().resolve("screenshots").resolve(name);
                Files.createDirectories(file.getParent());
                Files.deleteIfExists(file);
                ScreenShotHelper.grab(
                        client.gameDirectory,
                        name,
                        client.gameRenderer.mainRenderTarget(),
                        1,
                        message -> {
                            try {
                                Files.copy(
                                        file,
                                        output.resolve(name),
                                        StandardCopyOption.REPLACE_EXISTING);
                                captured = true;
                            } catch (Exception e) {
                                captureError = e.toString();
                            }
                        });
                return;
            }
            if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(captureError)) throw new IllegalStateException(captureError);
            if (!captured) {
                if (System.nanoTime() - requestAt > 30_000_000_000L)
                    throw new IllegalStateException("ScreenShotHelper timeout");
                return;
            }
            JsonObject record = new JsonObject();
            record.addProperty("name", scenario.name);
            record.addProperty("screen", current.getClass().getName());
            record.addProperty("title", current.getTitle().getString());
            record.addProperty("width", current.width);
            record.addProperty("height", current.height);
            JsonArray widgets = new JsonArray();
            for (var child : current.children())
                if (child instanceof Widget w && w.visible) {
                    JsonObject j = new JsonObject();
                    j.addProperty("label", w.getMessage().getString());
                    j.addProperty("x", w.getX());
                    j.addProperty("y", w.getY());
                    j.addProperty("width", w.getWidth());
                    j.addProperty("height", w.getHeight());
                    j.addProperty("active", w.active);
                    j.addProperty("focused", w.isFocused());
                    if (w instanceof MusicIconButton iconButton)
                        j.add("content", JSON.toJsonTree(iconButton.content()));
                    widgets.add(j);
                }
            record.add("widgets", widgets);
            records.add(record);
            writeManifest();
            System.out.println("[MENU AUDIT] CAPTURE " + scenario.name);
            index++;
            opened = false;
            requested = false;
        } catch (Throwable e) {
            try {
                JsonObject failure = new JsonObject();
                failure.addProperty(
                        "name",
                        index < scenarios.size() ? scenarios.get(index).name : "preparation");
                failure.addProperty("error", e.toString());
                records.add(failure);
                writeManifest();
            } catch (Exception ignored) {
            }
            e.printStackTrace();
            if (!prepared) {
                client.stop();
                return;
            }
            index++;
            opened = false;
            requested = false;
        }
    }

    private static void prepareParents(Screen screen, Minecraft client) {
        if (screen instanceof ModalConfirmationScreen modal) {
            prepareParents(modal.returnScreen, client);
            client.gui.setScreen(modal.returnScreen);
        }
    }

    private void writeManifest() throws Exception {
        fr.zazac1.mp3musicdiscs.Java8.writeString(output.resolve("manifest.json"), JSON.toJson(records));
    }

    private void finish(Minecraft client) throws Exception {
        writeManifest();
        fr.zazac1.mp3musicdiscs.Java8.writeString(
                output.resolve("interaction-checks.json"), JSON.toJson(interactionChecks));
        System.out.println("[MENU AUDIT] COMPLETE " + records.size() + " -> " + output);
        client.stop();
    }

    private void passed(String name) {
        interactionChecks.add(name);
    }

    private static void press(fr.zazac1.mp3musicdiscs.client.compat.Button button) {
        button.onPress(
                new net.minecraft.client.input.InputWithModifiers() {
                    public int input() {
                        return 0;
                    }

                    public int modifiers() {
                        return 0;
                    }
                });
    }

    private static List<fr.zazac1.mp3musicdiscs.client.compat.Button> buttons(Screen screen) {
        return screen.children().stream()
                .filter(fr.zazac1.mp3musicdiscs.client.compat.Button.class::isInstance)
                .map(fr.zazac1.mp3musicdiscs.client.compat.Button.class::cast)
                .filter(w -> w.visible)
                .collect(java.util.stream.Collectors.toList());
    }

    private static fr.zazac1.mp3musicdiscs.client.compat.EditBox firstField(Screen screen) {
        return screen.children().stream()
                .filter(fr.zazac1.mp3musicdiscs.client.compat.EditBox.class::isInstance)
                .map(fr.zazac1.mp3musicdiscs.client.compat.EditBox.class::cast)
                .findFirst()
                .orElseThrow();
    }

    private void verifyCurrent(Minecraft client, String name) throws Exception {
        int width = current.width, height = current.height;
        if (current instanceof MusicScreen music
                && !music.fit("A very long music disc name for truncation", 30)
                        .endsWith(Character.toString((char)0x2026)))
            throw new AssertionError("Long names must end with a real ellipsis");
        for (int[] viewport : new int[][] {{320, 240}, {480, 270}, {640, 360}}) {
            current.resize(viewport[0], viewport[1]);
            for (var child : current.children())
                if (child instanceof Widget w && w.visible) {
                    if (w.getX() < 0
                            || w.getY() < 0
                            || w.getX() + w.getWidth() > current.width
                            || w.getY() + w.getHeight() > current.height)
                        throw new AssertionError(
                                name
                                        + " widget outside "
                                        + current.width
                                        + "x"
                                        + current.height
                                        + ": "
                                        + w.getMessage().getString());
                }
        }
        current.resize(width, height);
        if (polish) verifyPolish(name);
        passed(name + ": visible controls fit 320x240, 480x270 and 640x360");
        if (name.equals("mp3-02-library")) {
            DiscLibraryScreen library = (DiscLibraryScreen) current;
            firstField(library).setValue("Home");
            var actions =
                    buttons(library).stream()
                            .filter(b ->
                                    b.getMessage()
                                            .getString()
                                            .equals(MusicScreen.text("loot_short").getString()))
                            .collect(java.util.stream.Collectors.toList());
            if (actions.size() != 1)
                throw new AssertionError("Search must leave exactly one visible row action");
            press(actions.get(0));
            if (!(client.gui.screen() instanceof LootConfigurationScreen target)
                    || !((DiscDefinition) member(target, "target")).id.equals("audit-disc-11"))
                throw new AssertionError("Filtered row action opened the wrong music disc");
            client.gui.setScreen(library);
            firstField(library).setValue("");
            library.mouseClicked(
                    new net.minecraft.client.input.MouseButtonEvent(
                            200, 72, new net.minecraft.client.input.MouseButtonInfo(1, 0)),
                    false);
            if (library.selected() == null || !library.selected().id.equals("audit-disc-0"))
                throw new AssertionError("Left click must select the first disc");
            library.selectedId = null;
            library.tick();
            passed(
                    "Library search, filtered row action and SDL left click target the correct"
                            + " disc");
        }
        if (name.equals("mp3-07-colour-picker")) {
            var before = firstField(current).getValue();
            press(buttons(current).get(0));
            if (client.gui.screen() != current || firstField(current).getValue().equals(before))
                throw new AssertionError("Palette choices must remain staged until Apply");
            firstField(current).setValue(before);
            if (!current.mouseClicked(
                            new net.minecraft.client.input.MouseButtonEvent(
                                    0, 0, new net.minecraft.client.input.MouseButtonInfo(1, 0)),
                            false)
                    || client.gui.screen() != current)
                throw new AssertionError("Colour form leaked a background click");
            passed("Colour palette stages changes, and modal captures background input");
        }
        if (name.equals("mp3-15-pause-home")) {
            if (buttons(current).get(0).active
                    || !((MusicDiscsScreen) current)
                            .target
                            .id()
                            .equals(WorldDiscAssignments.activeWorldId()))
                throw new AssertionError("Pause menu must lock the current world");
            passed("Pause entry locks the running world even when Mod Menu prefers global");
        }
        if (name.equals("mp3-14-world-selector")) {
            firstField(current).setValue("Creative");
            current.mouseClicked(
                    new net.minecraft.client.input.MouseButtonEvent(
                            current.width / 2,
                            90,
                            new net.minecraft.client.input.MouseButtonInfo(1, 0)),
                    false);
            if (!(client.gui.screen() instanceof MusicDiscsScreen chosen)
                    || !chosen.target.name().equals("Creative Workshop"))
                throw new AssertionError("World search/click picked the wrong world");
            if (DiscLibrary.get().size() != 13
                    || !WorldDiscAssignments.activeWorldName().equals("Moonlight Survival"))
                throw new AssertionError(
                        "Selecting an editor target changed the running world's discs");
            client.gui.setScreen(current);
            firstField(current).setValue("");
            passed("World search opens the selected save without changing the running world");
        }
        if (name.equals("mp3-13-global-library")) {
            var row =
                    buttons(current).stream()
                            .filter(b ->
                                    b.getMessage()
                                            .getString()
                                            .equals(MusicScreen.text("all_worlds_on").getString()))
                            .findFirst()
                            .orElseThrow();
            int count = DiscLibrary.get().size();
            press(row);
            if (DiscLibrary.get().size() != count - 1
                    || DiscLibrary.config().global_library.get(0).all_worlds)
                throw new AssertionError("All Worlds OFF did not remove its automatic world copy");
            press(row);
            if (DiscLibrary.get().size() != count
                    || !DiscLibrary.config().global_library.get(0).all_worlds)
                throw new AssertionError("All Worlds ON did not restore the automatic copy");
            current.tick();
            passed("All Worlds row toggle updates and persists automatic copies");
        }
        if (name.equals("mp3-16-import-confirmation")) {
            var source = (DiscLibraryScreen) ((MusicConfirmationScreen) current).returnScreen;
            var home = (MusicDiscsScreen) member(source, "parent");
            var world = home.target.discs();
            var backup = new ArrayList<>(world);
            int added = DiscLibrary.config().importable(home.target.id());
            press(buttons(current).get(0));
            if (!(client.gui.screen() instanceof DiscLibraryScreen result)
                    || !result.target().id().equals(home.target.id())
                    || world.size() != backup.size() + added)
                throw new AssertionError(
                        "Confirmed library import did not populate the chosen world");
            world.clear();
            world.addAll(backup);
            DiscLibrary.save();
            client.gui.setScreen(current);
            passed("Confirming global import adds independent copies to the chosen world");
        }
        if (name.equals("mp3-17-export-confirmation")) {
            int before = DiscLibrary.config().global_library.size();
            press(buttons(current).get(0));
            var global = DiscLibrary.config().global_library;
            if (global.size() != before + 1 || global.getLast().id.equals("audit-disc-0"))
                throw new AssertionError("World export must create a fresh global template");
            global.removeLast();
            DiscLibrary.save();
            client.gui.setScreen(current);
            passed("Confirmed world export creates a separate global template");
        }
        if (name.equals("mp3-09-loot-placement")) {
            var original = (DiscDefinition.LootPlacement) member(current, "original");
            String before = firstField(current).getValue();
            firstField(current).setValue("0");
            press(buttons(current).getLast());
            if (original.weight != Integer.parseInt(before)
                    || ((MusicFormScreen) current).fr.zazac1.mp3musicdiscs.Java8.isBlank(error))
                throw new AssertionError(
                        "Invalid weight must stay in the form without changing the placement");
            firstField(current).setValue(before);
            ((MusicFormScreen) current).error = "";
            passed("Invalid loot weights leave the saved placement untouched");
        }
        if (painting && name.equals("mp3-27-paint")) verifyPainting(client);
        if (name.equals("mp3-06-disc-editor")) {
            DiscDefinition draft = (DiscDefinition) member(current, "draft"),
                    original = (DiscDefinition) member(current, "original");
            firstField(current).setValue("Audit unsaved name");
            press(
                    buttons(current).stream()
                            .filter(b ->
                                    b.getMessage()
                                            .getString()
                                            .equals(MusicScreen.text("paint.open").getString()))
                            .findFirst()
                            .orElseThrow());
            if (!(client.gui.screen() instanceof DiscPaintScreen))
                throw new AssertionError("Paint action must open pixel editor");
            client.gui.screen().onClose();
            if (client.gui.screen() != current
                    || !firstField(current).getValue().equals("Audit unsaved name"))
                throw new AssertionError("Paint navigation lost the name");
            current.onClose();
            if (!(client.gui.screen() instanceof MusicConfirmationScreen modal))
                throw new AssertionError("Unsaved exit requires a modal");
            if (!modal.mouseClicked(
                            new net.minecraft.client.input.MouseButtonEvent(
                                    0, 0, new net.minecraft.client.input.MouseButtonInfo(1, 0)),
                            false)
                    || client.gui.screen() != modal)
                throw new AssertionError("Modal leaked a background click");
            modal.onClose();
            if (client.gui.screen() != current)
                throw new AssertionError("Cancel must restore the editor");
            DiscDraft.apply(original, draft);
            client.gui.setScreen(current);
            passed(
                    "Paint navigation preserves text; unsaved exit is modal; cancel"
                            + " preserves the draft");
        }
    }

    private void verifyPainting(Minecraft client) throws Exception {
        var screen = (DiscPaintScreen) current;
        var canvas = (DiscPaintCanvas) member(screen, "canvas");
        var target = (DiscDefinition.Appearance) member(screen, "target");
        int[] original = DiscPixels.copy(target);
        int x = (int) member(screen, "boardX"),
                y = (int) member(screen, "boardY"),
                cell = (int) member(screen, "cell");
        var down =
                new net.minecraft.client.input.MouseButtonEvent(
                        x + cell / 2,
                        y + cell / 2,
                        new net.minecraft.client.input.MouseButtonInfo(1, 0));
        screen.mouseClicked(down, false);
        screen.mouseDragged(
                new net.minecraft.client.input.MouseButtonEvent(
                        x + cell * 15 + cell / 2,
                        y + cell * 15 + cell / 2,
                        new net.minecraft.client.input.MouseButtonInfo(1, 0)),
                cell * 15,
                cell * 15);
        screen.mouseReleased(down);
        for (int i = 0; i < 16; i++)
            if (canvas.colour(i, i) != 0xFFF9FFFE)
                throw new AssertionError("Native drag lost pixels");
        if (!Arrays.equals(original, DiscPixels.copy(target)))
            throw new AssertionError("Painting changed parent before Apply");
        click(
                screen,
                buttons(screen).stream()
                        .filter(b ->
                                b.getMessage()
                                        .getString()
                                        .equals(MusicScreen.text("paint.undo").getString()))
                        .findFirst()
                        .orElseThrow());
        if (!Arrays.equals(original, canvas.copy()))
            throw new AssertionError("Undo must undo whole stroke");
        passed(
                "Native pencil drag interpolates pixels; one Undo reverts the stroke without"
                        + " changing parent");
        screen.mouseClicked(down, false);
        screen.mouseReleased(down);
        var colourButton =
                buttons(screen).stream()
                        .filter(b -> b.getMessage().getString().startsWith("#"))
                        .findFirst()
                        .orElseThrow();
        click(screen, colourButton);
        client.gui.screen().onClose();
        if (client.gui.screen() != screen || canvas.colour(0, 0) != 0xFFF9FFFE)
            throw new AssertionError("Colour navigation lost painted pixels");
        screen.onClose();
        if (!(client.gui.screen() instanceof MusicConfirmationScreen))
            throw new AssertionError("Dirty painting must prompt on Cancel");
        client.gui.screen().onClose();
        if (client.gui.screen() != screen)
            throw new AssertionError("Cancel unsaved dialog must return to painting");
        passed("Colour picker and dirty-exit modal preserve the painted draft");
        click(
                screen,
                buttons(screen).stream()
                        .filter(b ->
                                b.getMessage()
                                        .getString()
                                        .equals(MusicScreen.text("apply").getString()))
                        .findFirst()
                        .orElseThrow());
        if (target.pixels == null || target.pixels[0] != 0xFFF9FFFE)
            throw new AssertionError("Apply did not transfer pixels");
        target.pixels = original;
        client.gui.setScreen(screen);
        canvas.replace(original); // restore the capture fixture
        passed("Apply transfers an independent painted image to the parent draft");
    }

    private static int[] demoPixels() {
        int[] pixels = DiscPixels.base();
        for (int y = 5; y <= 10; y++) for (int x = 5; x <= 10; x++) pixels[y * 16 + x] = 0xFF3AB3DA;
        for (int i = 0; i < 3; i++) {
            pixels[(1 + i) * 16 + 1] = 0xFFFF0000;
            pixels[(1 + i) * 16 + 14] = 0xFF00FF00;
        }
        return pixels;
    }

    private static final class ItemRenderProbe extends MusicScreen {
        ItemRenderProbe() {
            this(false);
        }

        private final boolean existing;

        ItemRenderProbe(boolean existing) {
            super("paint.title");
            this.existing = existing;
        }

        @Override
        protected void init() {
            var disc = new DiscDefinition();
            if (!existing) disc.appearance.pixels = demoPixels();
            var stack = DiscStacks.create(disc);
            if (existing) {
                disc.appearance.pixels = demoPixels();
                DiscLibrary.get().add(disc);
                var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
                var encoded =
                        net.minecraft.world.item.component.CustomModelData.CODEC
                                .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, data)
                                .getOrThrow();
                var decoded =
                        net.minecraft.world.item.component.CustomModelData.CODEC
                                .parse(com.mojang.serialization.JsonOps.INSTANCE, encoded)
                                .getOrThrow();
                if (decoded.colors().size() != 256 || decoded.flags().size() != 256)
                    throw new AssertionError("Texture metadata must survive the item codec");
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, decoded);
            }
            addRenderableOnly((g, mx, my, d) -> {
                heading(g);
                g.fill(0, 30, width, height, 0xFF303030);
                g.text(font, "Pixels", 80, 55, 0xFFFFFFFF, false);
                g.text(font, "Item model", 360, 55, 0xFFFFFFFF, false);
                DiscPreview.draw(g, 80, 80, 128, disc.appearance);
                g.pose().pushMatrix();
                g.pose().translate(360, 80);
                g.pose().scale(8, 8);
                g.item(stack, 0, 0);
                g.pose().popMatrix();
            });
        }
    }

    private static void click(Screen screen, fr.zazac1.mp3musicdiscs.client.compat.Button button) {
        var e =
                new net.minecraft.client.input.MouseButtonEvent(
                        button.getX() + button.getWidth() / 2,
                        button.getY() + button.getHeight() / 2,
                        new net.minecraft.client.input.MouseButtonInfo(1, 0));
        if (!screen.mouseClicked(e, false))
            throw new AssertionError("Button did not capture its click");
        screen.mouseReleased(e);
    }

    private void verifyPolish(String name) throws Exception {
        for (int[] viewport : new int[][] {{320, 240}, {480, 270}, {640, 360}}) {
            current.resize(viewport[0], viewport[1]);
            var widgets =
                    current.children().stream()
                            .filter(Widget.class::isInstance)
                            .map(Widget.class::cast)
                            .filter(w -> w.visible)
                            .collect(java.util.stream.Collectors.toList());
            for (int i = 0; i < widgets.size(); i++) {
                var a = widgets.get(i);
                for (int j = i + 1; j < widgets.size(); j++) {
                    var b = widgets.get(j);
                    if (a.getX() < b.getX() + b.getWidth()
                            && b.getX() < a.getX() + a.getWidth()
                            && a.getY() < b.getY() + b.getHeight()
                            && b.getY() < a.getY() + a.getHeight())
                        throw new AssertionError(
                                name
                                        + " overlapping controls: "
                                        + a.getMessage().getString()
                                        + " / "
                                        + b.getMessage().getString());
                }
                if (a instanceof MusicIconButton button) {
                    var c = button.content();
                    int right =
                            c.label().isEmpty()
                                    ? c.iconX() + c.iconSize()
                                    : c.textX() + Minecraft.getInstance().font.width(c.label());
                    if (Math.abs(c.iconX() + right - (2 * a.getX() + a.getWidth())) > 1)
                        throw new AssertionError("Icon/text group not horizontally centered");
                    if (Math.abs(2 * c.iconY() + c.iconSize() - (2 * a.getY() + a.getHeight())) > 1)
                        throw new AssertionError("Icon not vertically centered");
                    if (c.iconX() < a.getX() || right > a.getX() + a.getWidth())
                        throw new AssertionError("Icon/text exceeds native button");
                }
                if (current instanceof MusicConfirmationScreen
                        && a instanceof fr.zazac1.mp3musicdiscs.client.compat.Button
                        && Minecraft.getInstance().font.width(a.getMessage()) > a.getWidth() - 8)
                    throw new AssertionError(
                            "Confirmation label clipped: " + a.getMessage().getString());
            }
        }
        // Restore the real viewport before interaction checks and the native screenshot.
        current.resize(
                Minecraft.getInstance().getWindow().getGuiScaledWidth(),
                Minecraft.getInstance().getWindow().getGuiScaledHeight());
        passed(
                name
                        + ": controls do not overlap; icon/text contents are centered and bounded"
                        + " at all three sizes");
        if (name.equals("mp3-06-disc-editor") || name.equals("mp3-20-compact-editor")) {
            var fields =
                    current.children().stream()
                            .filter(fr.zazac1.mp3musicdiscs.client.compat.EditBox.class::isInstance)
                            .map(fr.zazac1.mp3musicdiscs.client.compat.EditBox.class::cast)
                            .collect(java.util.stream.Collectors.toList());
            if (!fields.get(1).getHighlighted().isEmpty() || fields.get(1).getCursorPosition() != 0)
                throw new AssertionError(
                        "Unfocused description must show its beginning without selecting text");
            passed(name + ": description starts at the beginning without unwanted selection");
        }
        if (name.equals("mp3-01-home")) {
            click(current, buttons(current).get(1));
            if (!(Minecraft.getInstance().gui.screen() instanceof DiscLibraryScreen))
                throw new AssertionError("Home library action");
            Minecraft.getInstance().gui.setScreen(current);
            click(current, buttons(current).get(2));
            if (!(Minecraft.getInstance().gui.screen() instanceof Mp3ImportScreen))
                throw new AssertionError("Home import action");
            Minecraft.getInstance().gui.screen().onClose();
            if (Minecraft.getInstance().gui.screen() != current)
                throw new AssertionError("Import cancel must return home");
            passed("Native home clicks open the library/import and Cancel returns home");
        }
        if (name.equals("mp3-26-delete-focus")) {
            var button =
                    buttons(current).stream()
                            .filter(b ->
                                    b.getMessage()
                                            .getString()
                                            .equals(MusicScreen.text("delete").getString()))
                            .findFirst()
                            .orElseThrow();
            current.setFocused(button);
            if (!current.keyPressed(
                            new net.minecraft.client.input.KeyEvent(
                                    org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0))
                    || !(Minecraft.getInstance().gui.screen() instanceof MusicConfirmationScreen))
                throw new AssertionError("Keyboard Enter did not activate the focused cross");
            Minecraft.getInstance()
                    .gui
                    .screen()
                    .keyPressed(
                            new net.minecraft.client.input.KeyEvent(
                                    org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0));
            if (Minecraft.getInstance().gui.screen() != current)
                throw new AssertionError("Escape must return to the library");
            passed("Keyboard focus and Enter activate the delete cross; Escape cancels safely");
        }
        if (name.equals("mp3-02-library")) {
            firstField(current).setValue("Home");
            var delete =
                    buttons(current).stream()
                            .filter(b ->
                                    b.getMessage()
                                            .getString()
                                            .equals(MusicScreen.text("delete").getString()))
                            .findFirst()
                            .orElseThrow();
            click(current, delete);
            if (!(Minecraft.getInstance().gui.screen() instanceof MusicConfirmationScreen modal)
                    || !((net.minecraft.util.text.ITextComponent) member(modal, "message"))
                            .getString()
                            .contains("Home again"))
                throw new AssertionError("Filtered delete cross targets the wrong disc");
            Minecraft.getInstance().gui.screen().onClose();
            var clear =
                    buttons(current).stream()
                            .filter(b ->
                                    b.getMessage()
                                            .getString()
                                            .equals(MusicScreen.text("clear").getString()))
                            .findFirst()
                            .orElseThrow();
            click(current, clear);
            if (!firstField(current).getValue().isEmpty() || !firstField(current).isFocused())
                throw new AssertionError("Clear cross must reset and focus search");
            passed(
                    "Native delete/clear cross clicks target the filtered disc, preserve Cancel and"
                            + " refocus search");
        }
    }

    private static Scenario scenario(String name, Object screen) {
        return new Scenario("cr-" + name, () -> (Screen) screen);
    }

    private void add(String name, Object screen) {
        scenarios.add(new Scenario(name, () -> (Screen) screen));
    }

    private void lazy(String name, Supplier<Screen> screen) {
        scenarios.add(new Scenario(name, screen));
    }

    @SuppressWarnings("unchecked")
    private static List<Scenario> recipeScenarios() throws Exception {
        Object root = construct("fr.zazac1.customrecipe.client.ConfigScreen", new Object[] {null});
        Object config = member(root, "baseConfig");
        if (config == null) throw new IllegalStateException("ConfigScreen config is unavailable");

        Object recipe =
                Class.forName("fr.zazac1.customrecipe.CustomRecipeEntry")
                        .getConstructor()
                        .newInstance();
        setField(recipe, "id", "menu_smoke_recipe");
        setField(recipe, "type", "shapeless");
        setField(recipe, "result", "minecraft:diamond");
        setField(recipe, "count", 1);
        ((List<String>) member(recipe, "ingredients")).add("minecraft:stone");
        ((List<List<String>>) member(recipe, "ingredient_alternatives"))
                .add(new ArrayList<>(Arrays.asList("minecraft:cobblestone", "minecraft:andesite")));
        ((List<Integer>) member(recipe, "ingredient_counts")).add(1);
        ((List<Boolean>) member(recipe, "ingredient_distinct")).add(false);
        ((List<Object>) member(root, "recipes")).add(recipe);

        Object item =
                Class.forName("fr.zazac1.customrecipe.CustomItemEntry")
                        .getConstructor()
                        .newInstance();
        setField(item, "id", "menu_smoke_item");
        setField(item, "name", "Menu Smoke Item");
        setField(item, "item_id", "minecraft:stone");
        ((List<Object>) member(root, "customItems")).add(item);

        Object recipes = construct("fr.zazac1.customrecipe.client.CustomRecipesScreen", root);
        Object builder =
                construct("fr.zazac1.customrecipe.client.RecipeBuilderScreen", root, recipe, 0);
        Object recipeWorlds =
                construct("fr.zazac1.customrecipe.client.RecipeWorldsScreen", root, recipes, 0);
        Object customItems = construct("fr.zazac1.customrecipe.client.CustomItemsScreen", root);
        Object vanillaRecipes =
                construct("fr.zazac1.customrecipe.client.VanillaRecipesScreen", root, true);
        Object vanillaInfo =
                construct(
                        "fr.zazac1.customrecipe.VanillaRecipePage$VanillaRecipeInfo",
                        "minecraft:stonecutting",
                        "minecraft:stone",
                        Arrays.asList("minecraft:cobblestone"),
                        1,
                        1,
                        true,
                        false);

        List<Scenario> scenarios = new ArrayList<>();
        scenarios.add(scenario("01-config", root));
        scenarios.add(
                scenario(
                        "02-mod-settings",
                        construct("fr.zazac1.customrecipe.client.ModSettingsScreen", root)));
        scenarios.add(scenario("03-custom-recipes", recipes));
        scenarios.add(scenario("04-recipe-builder", builder));
        scenarios.add(
                scenario(
                        "05-ingredient-alternatives",
                        construct(
                                "fr.zazac1.customrecipe.client.IngredientAlternativesScreen",
                                builder,
                                "minecraft:stone",
                                new ArrayList<>(Arrays.asList("minecraft:cobblestone")))));
        scenarios.add(
                scenario(
                        "06-recipe-target-select",
                        construct("fr.zazac1.customrecipe.client.RecipeTargetSelectScreen", root)));
        scenarios.add(scenario("07-recipe-worlds", recipeWorlds));
        scenarios.add(scenario("08-world-recipes", worldRecipesScreen(root, recipeWorlds)));
        scenarios.add(scenario("09-custom-items", customItems));
        scenarios.add(
                scenario(
                        "10-rename-custom-item",
                        construct(
                                "fr.zazac1.customrecipe.client.RenameCustomItemScreen",
                                customItems,
                                item)));
        scenarios.add(scenario("11-vanilla-recipes", vanillaRecipes));
        scenarios.add(
                scenario(
                        "12-vanilla-recipe-details",
                        construct(
                                "fr.zazac1.customrecipe.client.VanillaRecipeDetailsScreen",
                                vanillaRecipes,
                                vanillaInfo)));
        scenarios.add(
                scenario(
                        "13-server-json",
                        construct("fr.zazac1.customrecipe.client.ServerJsonScreen", root, config)));
        scenarios.add(
                scenario(
                        "14-export-format",
                        construct("fr.zazac1.customrecipe.client.ExportFormatScreen", root)));
        scenarios.add(
                scenario(
                        "15-datapack-export",
                        construct(
                                "fr.zazac1.customrecipe.client.DatapackExportScreen", root, root)));
        Object imported =
                Class.forName("fr.zazac1.customrecipe.ModConfig").getConstructor().newInstance();
        scenarios.add(
                scenario(
                        "16-import-configuration",
                        construct(
                                "fr.zazac1.customrecipe.client.ImportConfigurationScreen",
                                root,
                                imported,
                                1,
                                1)));
        scenarios.add(
                scenario(
                        "17-import-global-library",
                        construct(
                                "fr.zazac1.customrecipe.client.ImportGlobalLibraryScreen",
                                root,
                                recipes,
                                1)));
        Runnable noOp = () -> {};
        scenarios.add(
                scenario(
                        "18-save-changes",
                        construct(
                                "fr.zazac1.customrecipe.client.SaveChangesScreen",
                                root,
                                noOp,
                                noOp)));
        Object selectedLibrary =
                construct("fr.zazac1.customrecipe.client.CustomRecipesScreen", root);
        setField(selectedLibrary, "selectedRecipe", 0);
        scenarios.add(scenario("19-library-selected", selectedLibrary));
        return scenarios;
    }

    private static Object worldRecipesScreen(Object root, Object recipeWorlds) throws Exception {
        String className = "fr.zazac1.customrecipe.client.WorldRecipesScreen";
        try {
            return construct(className, root, recipeWorlds, null);
        } catch (NoSuchMethodException ignored) {
            return construct(className, root, recipeWorlds, "menu-smoke-world", "Menu Smoke World");
        }
    }

    @SuppressWarnings("unchecked")
    private void addLootScenarios() throws Exception {
        String b = "fr.zazac1.customloottables.", c = b + "client.";
        Object config = construct(b + "ModConfig");
        setField(config, "automatic_gui_scale", false);
        setField(config, "preload_loot_tables_on_startup", false);
        Object table = construct(b + "LootTableDefinition");
        setField(table, "id", "minecraft:chests/simple_dungeon");
        Object entry = construct(b + "LootEntryDefinition");
        setField(entry, "item_id", "minecraft:diamond");
        setField(entry, "max_count", 3);
        ((List<Object>) member(table, "entries")).add(entry);
        ((List<Object>) member(member(config, "global_config"), "loot_tables")).add(table);
        Object root =
                construct(
                        c + "ConfigScreen",
                        null,
                        config,
                        fr.zazac1.mp3musicdiscs.Java8.list("minecraft:chests/simple_dungeon", "minecraft:chests/ancient_city"),
                        false,
                        "",
                        "");
        Object library = construct(c + "LootTablesScreen", root);
        Object editor = construct(c + "LootTableEditorScreen", root, root, table);
        Object pool = construct(b + "LootPoolDefinition");
        ((List<Object>) member(pool, "entries")).add(entry);
        Object map = construct(b + "LootEntryDefinition");
        setField(map, "item_id", "minecraft:map");
        Runnable noop = () -> {};
        add("clt-01-home", root);
        add("clt-02-mod-settings", construct(c + "ModSettingsScreen", root));
        add("clt-03-library", library);
        Object selected = construct(c + "LootTablesScreen", root);
        setField(selected, "selectedId", "minecraft:chests/simple_dungeon");
        add("clt-04-library-selected", selected);
        add("clt-05-create-table", construct(c + "LootTableEditorScreen", root, root, null));
        add("clt-06-edit-table", editor);
        add("clt-07-default-tables", construct(c + "LoadedLootTablesScreen", root));
        add("clt-08-bulk-changes", construct(c + "BulkLootChangesScreen", root));
        add("clt-09-target-select", construct(c + "LootTargetSelectScreen", root));
        add("clt-10-entries", construct(c + "LootEntriesScreen", root, table));
        add("clt-11-entry-editor", construct(c + "LootEntryEditorScreen", root, table, entry));
        add("clt-12-conditions", construct(c + "LootConditionsEditorScreen", editor, pool, entry));
        add("clt-13-enchantments", construct(c + "EnchantmentEditorScreen", editor, entry));
        add("clt-14-enchantment-warning", construct(c + "EnchantmentWarningScreen", editor, entry));
        add("clt-15-map-generation", construct(c + "MapGenerationEditorScreen", editor, map));
        add("clt-16-preview", construct(c + "LootPreviewScreen", editor, table));
        add("clt-17-export-format", construct(c + "ExportFormatScreen", root));
        add("clt-18-datapack-export", construct(c + "DatapackExportScreen", root));
        add(
                "clt-19-import-configuration",
                construct(c + "ImportConfigurationScreen", root, config));
        add(
                "clt-20-import-global",
                construct(c + "ImportGlobalLootLibraryScreen", root, library, 1));
        add("clt-21-reset-table", construct(c + "ResetLootTableScreen", editor, true, noop));
        add("clt-22-save-changes", construct(c + "SaveChangesScreen", root, noop, noop));
    }

    private void addMusicScenarios() throws Exception {
        // Metadata-only worlds are confined to the disposable capture profile.
        var client = Minecraft.getInstance();
        Path saves = client.getLevelSource().getBaseDir();
        for (int i = 0; i < 2; i++) {
            Path folder = saves.resolve(i == 0 ? "audit-survival" : "audit-creative");
            Files.createDirectories(folder);
            var root = new net.minecraft.nbt.CompoundNBT();
            var data = new net.minecraft.nbt.CompoundNBT();
            data.putString("LevelName", i == 0 ? "Moonlight Survival" : "Creative Workshop");
            data.putLong("LastPlayed", 1795942800000L - i * 100000L);
            data.putInt("GameType", i);
            root.put("Data", data);
            net.minecraft.nbt.CompressedStreamTools.writeCompressed(root, folder.resolve("level.dat"));
        }
        String worldId = WorldDiscAssignments.worldId(saves.resolve("audit-survival"));
        Field activeId = WorldDiscAssignments.class.getDeclaredField("activeWorldId");
        activeId.setAccessible(true);
        activeId.set(null, worldId);
        Field activeName = WorldDiscAssignments.class.getDeclaredField("activeWorldName");
        activeName.setAccessible(true);
        activeName.set(null, "Moonlight Survival");
        DiscLibrary.config().world_libraries.clear();
        DiscLibrary.config().global_library.clear();
        DiscLibrary.config().legacy_recovery_pending = false;
        DiscLibrary.config().default_editor_target_id = worldId;
        DiscLibrary.config().default_editor_target_name = "Moonlight Survival";
        DiscLibrary.get().clear();
        String[] names = {
            "Moonlight voyage",
            "Crystal forest",
            "Quiet sunrise",
            "Ocean echoes",
            "Mountain breeze",
            "Redstone rhythm",
            "The End",
            "Golden hour",
            "Rain on the roof",
            "Starlight",
            "Overworld",
            "Home again"
        };
        for (int i = 0; i < names.length; i++) {
            DiscDefinition d = new DiscDefinition();
            d.id = "audit-disc-" + i;
            d.name = names[i];
            d.description = "A custom MP3 music disc";
            d.source_mp3 = "audit-fixture.mp3";
            d.audio_status = "ready";
            d.appearance.pattern = i % 2 == 0 ? "rings" : "checker";
            d.appearance.label_color = 0xFF65B8B0 + i * 0x040202;
            DiscLibrary.get().add(d);
            var template = DiscDraft.copy(d);
            template.id = "audit-template-" + i;
            template.all_worlds = i == 0;
            DiscLibrary.config().global_library.add(template);
        }
        MusicDiscsScreen home = MusicDiscsScreen.fromModMenu(null);
        DiscDefinition disc = DiscLibrary.get().get(0);
        var placement = new DiscDefinition.LootPlacement();
        placement.table = "minecraft:chests/simple_dungeon";
        disc.loot.add(placement);
        DiscLibraryScreen library = new DiscLibraryScreen(home);
        DiscLibraryScreen selected = new DiscLibraryScreen(home);
        selected.selectedId = disc.id;
        DiscEditorScreen editor = new DiscEditorScreen(selected, disc, true);
        if (painting) add("mp3-00-item-render", new ItemRenderProbe());
        add("mp3-01-home", home);
        add("mp3-02-library", library);
        add("mp3-03-library-selected", selected);
        add("mp3-04-import", new Mp3ImportScreen(home, true));
        add(
                "mp3-05-track-selection",
                new DiscSelectionScreen(home, null, Hand.MAIN_HAND));
        add("mp3-06-disc-editor", editor);
        add(
                "mp3-07-colour-picker",
                new DiscColourScreen(
                        new DiscPaintScreen(editor, disc.appearance), 0xFFFFFFFF, v -> {}));
        add("mp3-08-loot-sources", new LootConfigurationScreen(editor, DiscDraft.copy(disc)));
        add("mp3-09-loot-placement", new LootPlacementScreen(editor, placement));
        add(
                "mp3-10-save-confirmation",
                MusicConfirmationScreen.unsaved(editor, () -> {}, () -> {}));
        add(
                "mp3-11-delete-confirmation",
                new MusicConfirmationScreen(
                        selected,
                        MusicScreen.text("delete.title"),
                        MusicScreen.text("delete.message", disc.name),
                        () -> {},
                        () -> {},
                        false));
        if (System.getProperty("mp3.audit.output", "before").startsWith("worlds")) {
            var globalHome = home.createTargetScreen(DiscTarget.GLOBAL);
            var globalLibrary = new DiscLibraryScreen(home, true);
            globalLibrary.selectedId = DiscLibrary.config().global_library.get(0).id;
            add("mp3-12-global-home", globalHome);
            add("mp3-13-global-library", globalLibrary);
            add("mp3-14-world-selector", new DiscTargetSelectScreen(home));
            add("mp3-15-pause-home", MusicDiscsScreen.fromPauseMenu(null));
            lazy(
                    "mp3-16-import-confirmation",
                    () -> {
                        client.gui.setScreen(globalLibrary);
                        press(
                                buttons(globalLibrary).stream()
                                        .filter(b ->
                                                b.getMessage()
                                                        .getString()
                                                        .equals(
                                                                MusicScreen.text("add_from_library")
                                                                        .getString()))
                                        .findFirst()
                                        .orElseThrow());
                        return client.gui.screen();
                    });
            lazy(
                    "mp3-17-export-confirmation",
                    () -> {
                        client.gui.setScreen(selected);
                        press(
                                buttons(selected).stream()
                                        .filter(b ->
                                                b.getMessage()
                                                        .getString()
                                                        .equals(
                                                                MusicScreen.text("export_library")
                                                                        .getString()))
                                        .findFirst()
                                        .orElseThrow());
                        return client.gui.screen();
                    });
            lazy(
                    "mp3-18-import-error",
                    () -> {
                        var form = new Mp3ImportScreen(home, true);
                        client.gui.setScreen(home);
                        client.gui.setScreen(form);
                        press(buttons(form).getLast());
                        return form;
                    });
        }
        if (polish) {
            add("mp3-19-compact-library", new DiscLibraryScreen(home));
            add("mp3-20-compact-editor", new DiscEditorScreen(selected, disc, true));
            add(
                    "mp3-21-compact-colour",
                    new DiscColourScreen(
                            new DiscPaintScreen(editor, disc.appearance), 0xFFFFFFFF, v -> {}));
            add(
                    "mp3-22-compact-unsaved",
                    MusicConfirmationScreen.unsaved(editor, () -> {}, () -> {}));
            add("mp3-23-compact-loot", new LootConfigurationScreen(editor, DiscDraft.copy(disc)));
            add("mp3-24-compact-worlds", new DiscTargetSelectScreen(home));
            add("mp3-25-clear-hover", new DiscLibraryScreen(home));
            lazy(
                    "mp3-26-delete-focus",
                    () -> {
                        var list = new DiscLibraryScreen(home);
                        client.gui.setScreen(list);
                        list.setFocused(
                                buttons(list).stream()
                                        .filter(b ->
                                                b.getMessage()
                                                        .getString()
                                                        .equals(
                                                                MusicScreen.text("delete")
                                                                        .getString()))
                                        .findFirst()
                                        .orElseThrow());
                        return list;
                    });
        }
        if (System.getProperty("mp3.audit.output", "").contains("1-1-1")) {
            var sharing = new DiscSharingScreen(home);
            add("mp3-31-sharing", sharing);
            add("mp3-32-compact-sharing", new DiscSharingScreen(home));
            add(
                    "mp3-33-import-backup-confirmation",
                    new MusicConfirmationScreen(
                            sharing,
                            MusicScreen.text("share.import"),
                            MusicScreen.text("share.import_confirm", 12),
                            () -> {},
                            () -> {},
                            false));
        }
        if (painting) {
            add("mp3-27-paint", new DiscPaintScreen(editor, DiscDraft.copy(disc).appearance));
            add(
                    "mp3-28-compact-paint",
                    new DiscPaintScreen(editor, DiscDraft.copy(disc).appearance));
            var painted = new DiscDefinition.Appearance();
            painted.pixels = demoPixels();
            add("mp3-29-painted", new DiscPaintScreen(editor, painted));
            add("mp3-30-existing-stack", new ItemRenderProbe(true));
        }
    }

    private static Object construct(String name, Object... args) throws Exception {
        for (Constructor<?> c : Class.forName(name).getDeclaredConstructors()) {
            if (c.getParameterCount() != args.length) continue;
            boolean match = true;
            Class<?>[] types = c.getParameterTypes();
            for (int i = 0; i < args.length; i++)
                if (!compatible(types[i], args[i])) {
                    match = false;
                    break;
                }
            if (match) {
                c.setAccessible(true);
                try {
                    return c.newInstance(args);
                } catch (InvocationTargetException e) {
                    throw new RuntimeException(name, e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(name + " with " + args.length + " arguments");
    }

    private static boolean compatible(Class<?> t, Object v) {
        return v == null
                ? !t.isPrimitive()
                : t.isInstance(v)
                        || (t == int.class && v instanceof Integer)
                        || (t == boolean.class && v instanceof Boolean);
    }

    private static Object member(Object target, String name) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass())
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
            }
        Method m = target.getClass().getDeclaredMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass())
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
            }
        throw new NoSuchFieldException(target.getClass() + "." + name);
    }
}
