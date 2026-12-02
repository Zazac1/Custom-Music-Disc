package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import fr.zazac1.mp3musicdiscs.WorldDiscAssignments;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.client.gui.widget.Widget;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import net.minecraft.client.gui.screen.IngameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.util.text.ITextComponent;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;

/** Real title, real integrated world and real pause menu in each installed mod combination. */
public final class ShortcutCompatibilityAudit implements ClientModInitializer {
    private final String combo = System.getProperty("mp3.shortcuts.case", "none");
    private final boolean withModMenu = Boolean.getBoolean("mp3.shortcuts.modmenu");
    private final boolean logoCapture = Boolean.getBoolean("mp3.shortcuts.logo");
    private final Path output =
            java.nio.file.Paths.get(System.getProperty("mp3.shortcuts.output")).toAbsolutePath();
    private final JsonArray records = new JsonArray();
    private final JsonArray checks = new JsonArray();
    private Screen screen;
    private int stage, ticks, stable, settle;
    private volatile boolean captured;
    private volatile String error = "";
    private long requested;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        try {
            if (++ticks > 9000)
                throw new AssertionError("Shortcut audit timeout at stage " + stage);
            if (stage == 0) {
                if (client.gui.screen() == null || client.gui.overlay() != null) {
                    stable = 0;
                    return;
                }
                if (++stable < 40) return;
                Files.createDirectories(output);
                assertInstalled();
                client.options.guiScale().set(3);
                client.resizeGui();
                for (String mod : fr.zazac1.mp3musicdiscs.Java8.list("customrecipe", "customloottables"))
                    if (FabricLoader.getInstance().isModLoaded(mod)) {
                        Object config =
                                Class.forName("fr.zazac1." + mod + ".ConfigLoader")
                                        .getMethod("get")
                                        .invoke(null);
                        set(config, "automatic_gui_scale", false);
                        set(
                                config,
                                "preload_"
                                        + (mod.equals("customrecipe") ? "recipes" : "loot_tables")
                                        + "_on_startup",
                                false);
                    }
                Path world =
                        client.gameDirectory.toPath().resolve("saves/shortcut-world/level.dat");
                var tag =
                        net.minecraft.nbt.CompressedStreamTools.readCompressed(
                                world, net.minecraft.nbt.NBTSizeTracker.unlimitedHeap());
                var data = tag.getCompoundOrEmpty("Data");
                data.putString("LevelName", "Compatibilit\u00e9 des mods");
                data.putInt("GameType", 1);
                tag.put("Data", data);
                net.minecraft.nbt.CompressedStreamTools.writeCompressed(tag, world);
                screen = new MainMenuScreen();
                client.gui.setScreen(screen);
                verify(client, false);
                settle = 35;
                stage = 1;
                return;
            }
            if (stage == 1 || stage == 4 || stage == 7) {
                set(client.mouseHandler, "xpos", -1000d);
                set(client.mouseHandler, "ypos", -1000d);
                if (settle-- > 0) return;
                if (requested == 0) {
                    capture(client, stage == 1 ? "title" : stage == 7 ? "modmenu" : "pause");
                    return;
                }
                if (!error.isEmpty()) throw new AssertionError(error);
                if (!captured) {
                    if (System.nanoTime() - requested > 30_000_000_000L)
                        throw new AssertionError("ScreenShotHelper timeout");
                    return;
                }
                requested = 0;
                captured = false;
                if (stage == 1) {
                    client.createWorldOpenFlows()
                            .openWorld(
                                    "shortcut-world",
                                    () -> {
                                        throw new AssertionError("World opening cancelled");
                                    });
                    stage = 2;
                    stable = 0;
                } else if (stage == 7) {
                    save();
                    client.stop();
                    stage = 6;
                } else {
                    save();
                    client.disconnectWithSavingScreen();
                    stage = 5;
                }
                return;
            }
            if (stage == 2) {
                if (client.level == null
                        || client.player == null
                        || client.getSingleplayerServer() == null
                        || client.gui.overlay() != null) {
                    stable = 0;
                    return;
                }
                if (++stable < 70) return;
                screen = new IngameMenuScreen(true);
                client.gui.setScreen(screen);
                verify(client, true);
                settle = 25;
                stage = 4;
                return;
            }
            if (stage == 5 && client.getSingleplayerServer() == null) {
                if (logoCapture && withModMenu) {
                    Class<?> modsClass = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
                    screen =
                            (Screen)
                                    modsClass
                                            .getConstructor(Screen.class)
                                            .newInstance(new MainMenuScreen());
                    client.gui.setScreen(screen);
                    ((fr.zazac1.mp3musicdiscs.client.compat.EditBox) get(screen, "searchBox"))
                            .setValue("Custom Music Disc");
                    Object list = get(screen, "modList");
                    Object entry = list.getClass().getMethod("getEntry", int.class).invoke(list, 0);
                    Class<?> entryClass =
                            Class.forName(
                                    "com.terraformersmc.modmenu.gui.widget.entries.ModListEntry");
                    list.getClass().getMethod("select", entryClass).invoke(list, entry);
                    modsClass
                            .getMethod("safelyOpenConfigScreen", String.class)
                            .invoke(screen, "mp3musicdiscs");
                    if (!(client.gui.screen() instanceof MusicDiscsScreen home))
                        throw new AssertionError("Mod Menu config button did not open the library");
                    home.onClose();
                    if (client.gui.screen() != screen)
                        throw new AssertionError("Mod Menu config did not return to its parent");
                    checks.add(
                            "Mod Menu: filtered real entry, selected icon and native config"
                                    + " open/back");
                    settle = 35;
                    stage = 7;
                    return;
                }
                save();
                client.stop();
                stage = 6;
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            try {
                var item = new JsonObject();
                item.addProperty("error", failure.toString());
                records.add(item);
                save();
            } catch (Exception ignored) {
            }
            client.stop();
            stage = 6;
        }
    }

    private void assertInstalled() {
        boolean recipes = FabricLoader.getInstance().isModLoaded("customrecipe"),
                loot = FabricLoader.getInstance().isModLoaded("customloottables");
        if (recipes != (combo.equals("recipes") || combo.equals("both"))
                || loot != (combo.equals("loot") || combo.equals("both")))
            throw new AssertionError("Wrong actual mod combination");
        if (FabricLoader.getInstance().isModLoaded("modmenu") != withModMenu)
            throw new AssertionError("Wrong Mod Menu runtime");
        checks.add("Actual Fabric-loaded mod IDs match the requested combination");
    }

    private static List<Button> shortcuts(Screen screen) {
        return screen.children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(b ->
                        b.visible
                                && b.getWidth() == 20
                                && b.getHeight() == 20
                                && b.getX() == screen.width - 28)
                .sorted(Comparator.comparingInt(Button::getY))
                .collect(java.util.stream.Collectors.toList());
    }

    private void verify(Minecraft client, boolean pause) throws Exception {
        boolean recipes = FabricLoader.getInstance().isModLoaded("customrecipe"),
                loot = FabricLoader.getInstance().isModLoaded("customloottables");
        for (int[] size : new int[][] {{320, 240}, {480, 270}, {640, 360}}) {
            screen.resize(size[0], size[1]);
            List<Button> buttons = shortcuts(screen);
            int companions = !pause && withModMenu ? 0 : (recipes ? 1 : 0) + (loot ? 1 : 0);
            if (buttons.size() != companions + 1)
                throw new AssertionError("Wrong shortcut count " + buttons.size());
            int expectedY =
                    pause
                            ? CompanionShortcutLayout.pauseY(screen.height, recipes, loot)
                            : CompanionShortcutLayout.titleY(
                                    screen.height, recipes, loot, withModMenu);
            if (buttons.get(0).getY() != expectedY
                    || !tooltip(buttons.get(0)).equals("Custom Music Disc"))
                throw new AssertionError("MP3 shortcut not above the companions");
            for (int i = 1; i < buttons.size(); i++)
                if (buttons.get(i).getY() - buttons.get(i - 1).getY() != 24)
                    throw new AssertionError("Expected four-pixel gaps");
            for (Button button : buttons)
                for (var child : screen.children())
                    if (child instanceof Widget other && other != button && other.visible) {
                        if (button.getX() < other.getX() + other.getWidth()
                                && other.getX() < button.getX() + 20
                                && button.getY() < other.getY() + other.getHeight()
                                && other.getY() < button.getY() + 20)
                            throw new AssertionError(
                                    "Shortcut overlaps " + other.getMessage().getString());
                    }
        }
        screen.resize(
                client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
        Button own = shortcuts(screen).get(0);
        var click =
                new MouseButtonEvent(own.getX() + 10, own.getY() + 10, new MouseButtonInfo(1, 0));
        if (!screen.mouseClicked(click, false))
            throw new AssertionError("Shortcut did not capture click");
        if (!(client.gui.screen() instanceof MusicDiscsScreen home))
            throw new AssertionError("Shortcut did not open MP3 editor");
        if (pause
                && (!(boolean) get(home, "targetLocked")
                        || !home.target.id().equals(WorldDiscAssignments.activeWorldId())))
            throw new AssertionError("Pause editor did not lock the loaded world");
        home.onClose();
        if (client.gui.screen() != screen)
            throw new AssertionError("Back did not restore source screen");
        checks.add(
                (pause ? "Pause" : "Title")
                        + ": 20x20 buttons, 24px pitch, no overlaps at three sizes, native"
                        + " click/back and correct editor target");
    }

    private static String tooltip(Button button) throws Exception {
        var holder =
                (net.minecraft.client.gui.components.WidgetTooltipHolder) get(button, "tooltip");
        return holder.get() == null ? "" : ((ITextComponent) get(holder.get(), "message")).getString();
    }

    private void capture(Minecraft client, String name) throws Exception {
        if (client.gui.screen() != screen)
            throw new AssertionError("Unexpected screen before capture");
        String fileName = combo + (withModMenu ? "-modmenu" : "") + "-" + name + ".png";
        var record = new JsonObject();
        record.addProperty("screen", name);
        record.addProperty("image", fileName);
        record.addProperty("width", screen.width);
        record.addProperty("height", screen.height);
        var buttons = new JsonArray();
        for (var button : shortcuts(screen)) {
            var entry = new JsonObject();
            entry.addProperty("label", tooltip(button));
            entry.addProperty("x", button.getX());
            entry.addProperty("y", button.getY());
            buttons.add(entry);
        }
        record.add("buttons", buttons);
        records.add(record);
        requested = System.nanoTime();
        Path source = client.gameDirectory.toPath().resolve("screenshots").resolve(fileName);
        Files.createDirectories(source.getParent());
        Files.deleteIfExists(source);
        ScreenShotHelper.grab(
                client.gameDirectory,
                fileName,
                client.gameRenderer.mainRenderTarget(),
                1,
                message -> {
                    try {
                        Files.copy(
                                source,
                                output.resolve(fileName),
                                StandardCopyOption.REPLACE_EXISTING);
                        captured = true;
                    } catch (Exception failure) {
                        error = failure.toString();
                    }
                });
    }

    private void save() throws Exception {
        var result = new JsonObject();
        result.addProperty("combination", combo);
        result.addProperty("modmenu", withModMenu);
        var mods = new JsonObject();
        for (String id :
                fr.zazac1.mp3musicdiscs.Java8.list(
                        "mp3musicdiscs",
                        "customrecipe",
                        "customloottables",
                        "modmenu",
                        "fabricloader"))
            FabricLoader.getInstance()
                    .getModContainer(id)
                    .ifPresent(mod ->
                            mods.addProperty(
                                    id, mod.getMetadata().getVersion().getFriendlyString()));
        result.add("loaded_mods", mods);
        result.add("screens", records);
        result.add("checks", checks);
        fr.zazac1.mp3musicdiscs.Java8.writeString(
                output.resolve(combo + (withModMenu ? "-modmenu" : "") + ".json"),
                new GsonBuilder().setPrettyPrinting().create().toJson(result));
    }

    private static Object get(Object object, String name) throws Exception {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field f = type.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(object);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void set(Object object, String name, Object value) throws Exception {
        Field f = object.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(object, value);
    }
}
