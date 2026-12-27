package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.nio.file.*;

/** A fresh title-screen client must not rely on another mod binding all item components. */
public final class ColdPaintAudit  {
    private int stable, ticks, stage;
    private DiscPaintScreen painter;
    private DiscDefinition.Appearance target;
    private volatile boolean captured;

    public void onInitializeClient() {
        if (!System.getProperty("cmd.qa.mode", "").equals("paint-cold")) return;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
    }

    private void tick(Minecraft client) {
        try {
            if (++ticks > 3000) throw new AssertionError("Cold painter watchdog");
            if (stage == 0) {
                if (!(client.screen instanceof TitleScreen)
                        || client.getOverlay() != null
                        || ++stable < 40) return;
                client.options.guiScale().set(2);
                client.resizeDisplay();
                QaEvidence.record(
                        "fresh-title-without-world",
                        client.getConnection() == null && client.getSingleplayerServer() == null,
                        "No previous world or connection",
                        client.screen.getClass().getSimpleName());
                var defaults = new ItemStack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
                QaEvidence.record(
                        "custom-item-defaults-before-painter",
                        defaults.has(DataComponents.JUKEBOX_PLAYABLE),
                        "1.21.1 item defaults are available from bootstrap",
                        defaults.get(DataComponents.JUKEBOX_PLAYABLE));
                var home = MusicDiscsScreen.fromModMenu(client.screen);
                client.setScreen(home);
                var fixture=new DiscDefinition();fixture.id="qa-double-click";fixture.name="Double-click fixture";
                DiscLibrary.config().global_library.add(fixture);
                var library=new DiscLibraryScreen(home);
                client.setScreen(library);
                ((net.minecraft.client.gui.screens.Screen)library).mouseClicked(100,79,0);
                ((net.minecraft.client.gui.screens.Screen)library).mouseClicked(100,79,0);
                QaEvidence.record("legacy-native-double-click-opens-editor",client.screen instanceof DiscEditorScreen,
                        "Two native 1.21.1 clicks open the selected library disc",client.screen.getClass().getSimpleName());
                DiscLibrary.config().global_library.remove(fixture);
                client.setScreen(home);
                var disc = new DiscDefinition();
                target = disc.appearance;
                var editor = new DiscEditorScreen(home, disc, true);
                client.setScreen(editor);
                press(editor, "paint.open");
                painter = (DiscPaintScreen) client.screen;
                target = (DiscDefinition.Appearance) QaEvidence.field(painter, "target");
                QaEvidence.record(
                        "cold-painter-opens",
                        true,
                        "Native Paint button opens without component initialization failure",
                        painter.getClass().getSimpleName());
                stage = 1;
                stable = 0;
                return;
            }
            if (stage == 1 && ++stable > 20) {
                var stack = (ItemStack) QaEvidence.field(painter, "preview");
                QaEvidence.record(
                        "cold-preview-nonempty",
                        stack != null && !stack.isEmpty(),
                        "Native preview is a usable stack",
                        stack == null ? "null" : stack.toString());
                var canvas = (DiscPaintCanvas) QaEvidence.field(painter, "canvas");
                var colour = DiscPaintScreen.class.getDeclaredField("colour");
                colour.setAccessible(true);
                colour.setInt(painter, 0xFFFF00FF);
                var bx = DiscPaintScreen.class.getDeclaredMethod("boardX"); bx.setAccessible(true);
                var by = DiscPaintScreen.class.getDeclaredMethod("boardY"); by.setAccessible(true);
                var cell = DiscPaintScreen.class.getDeclaredMethod("cell"); cell.setAccessible(true);
                double mx=(int)bx.invoke(painter)+(int)cell.invoke(painter)*0.5;
                double my=(int)by.invoke(painter)+(int)cell.invoke(painter)*0.5;
                painter.mouseClicked(mx,my,0);
                painter.mouseDragged(mx+(int)cell.invoke(painter),my,0,1,0);
                painter.mouseReleased(mx,my,0);
                stack = (ItemStack) QaEvidence.field(painter, "preview");
                var model = DiscStacks.pixels(stack);
                QaEvidence.record(
                        "painting-updates-native-preview",
                        model != null && model[0] == 0xFFFF00FF,
                        "Painting updates the displayed model data",
                        model);
                painter.keyPressed(com.mojang.blaze3d.platform.InputConstants.KEY_Z,0,2);
                painter.keyPressed(com.mojang.blaze3d.platform.InputConstants.KEY_Y,0,2);
                QaEvidence.record(
                        "cold-paint-undo-redo",
                        canvas.colour(0, 0) == 0xFFFF00FF,
                        "Undo and redo refresh safely",
                        canvas.colour(0, 0));
                QaEvidence.record(
                        "cold-paint-draft-isolated",
                        target.pixels == null,
                        "Painting does not save the parent draft",
                        target.pixels == null);
                Object components =
                        stack.getItem().components();
                MusicDisplayStacks.stack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
                QaEvidence.record(
                        "bound-components-preserved",
                        components
                                == stack.getItem().components(),
                        "Display helpers do not replace an already bound component map",
                        true);
                painter.resize(client, 320, 240);
                painter.resize(client, 640, 360);
                client.resizeDisplay();
                QaEvidence.record(
                        "cold-paint-resize",
                        client.screen == painter,
                        "Resizing recreates the preview safely",
                        true);
                stage = 2;
                stable = 0;
                return;
            }
            if (stage == 2 && ++stable > 20) {
                Path directory = client.gameDirectory.toPath().resolve("screenshots");
                Files.createDirectories(directory);
                Screenshot.grab(
                        client.gameDirectory,
                        "cold-painter.png",
                        client.getMainRenderTarget(),
                        message -> {
                            try {
                                Files.copy(
                                        directory.resolve("cold-painter.png"),
                                        QaEvidence.ROOT.resolve("cold-painter.png"),
                                        StandardCopyOption.REPLACE_EXISTING);
                                captured = true;
                            } catch (Exception failure) {
                                throw new RuntimeException(failure);
                            }
                        });
                stage = 3;
                return;
            }
            if (stage == 3 && captured) {
                var field = DiscPaintScreen.class.getDeclaredField("preview");
                field.setAccessible(true);
                field.set(painter, ItemStack.EMPTY);
                stage = 4;
                stable = 0;
                return;
            }
            if (stage == 4 && ++stable > 20) {
                QaEvidence.record(
                        "empty-preview-fallback-renders",
                        client.screen == painter,
                        "An unavailable native item falls back to the pixel preview without"
                            + " crashing",
                        true);
                press(painter, "apply");
                QaEvidence.record(
                        "cold-paint-apply",
                        target.pixels != null && target.pixels[0] == 0xFFFF00FF,
                        "Apply transfers pixels to the editor draft",
                        target.pixels == null ? "null" : target.pixels[0]);
                stage = 5;
                if (!Boolean.getBoolean("cmd.qa.blur")) {
                    client.stop();
                    return;
                }
                client.options.menuBackgroundBlurriness().set(10);
                var home = MusicDiscsScreen.fromModMenu(new TitleScreen());
                client.setScreen(home);
                var form = new Mp3ImportScreen(home, false);
                client.setScreen(form);
                press(form, "import_action");
                QaEvidence.record("blur-empty-path", !form.error.isBlank(), "Error visible", form.error);
                stable = 0;
                captured = false;
                return;
            }
            if (stage >= 5 && stage <= 13 && stage % 2 == 1 && ++stable > 24) {
                String name = "blur-" + stage + ".png";
                Screenshot.grab(client.gameDirectory, name, client.getMainRenderTarget(), message -> {
                    try {
                        Files.copy(client.gameDirectory.toPath().resolve("screenshots").resolve(name),
                                QaEvidence.ROOT.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                        captured = true;
                    } catch (Exception failure) {
                        throw new RuntimeException(failure);
                    }
                });
                stage++;
                return;
            }
            if (stage >= 6 && stage % 2 == 0 && captured) {
                QaEvidence.record("blur-screen-" + stage,
                        client.options.menuBackgroundBlurriness().get() == 10,
                        "Maximum background blur", client.screen.getClass().getName());
                if (stage == 14) {
                    press(client.screen, "cancel");
                    var form = (LootPlacementScreen) client.screen;
                    var weight = form.children().stream()
                            .filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                            .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow();
                    QaEvidence.record("loot-cancel-retains-draft", weight.getValue().equals("0"),
                            "Cancel preserves the invalid weight", weight.getValue());
                    press(form, "cancel");
                    press(client.screen, "discard");
                    QaEvidence.record("loot-discard-returns", client.screen instanceof LootConfigurationScreen,
                            "Return to loot list", client.screen.getClass().getName());
                    stage++;
                    client.stop();
                    return;
                } else if (stage == 12) {
                    press(client.screen, "cancel");
                    QaEvidence.record("loot-confirmation", client.screen instanceof MusicConfirmationScreen,
                            "Confirmation above loot form", client.screen.getClass().getName());
                } else {
                    var home = MusicDiscsScreen.fromModMenu(new TitleScreen());
                    client.setScreen(home);
                    if (stage == 6) client.setScreen(MusicConfirmationScreen.unsaved(home, () -> {}, () -> {}));
                    else if (stage == 8) client.setScreen(new DiscTargetSelectScreen(home));
                    else {
                        var disc = new DiscDefinition();
                        var entry = new DiscDefinition.LootPlacement();
                        entry.table = "minecraft:chests/ancient_city";
                        disc.loot.add(entry);
                        var list = new LootConfigurationScreen(home, disc);
                        client.setScreen(list);
                        var form = new LootPlacementScreen(list, entry);
                        client.setScreen(form);
                        form.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                                .map(net.minecraft.client.gui.components.EditBox.class::cast)
                                .findFirst().orElseThrow().setValue("0");
                        press(form, "apply");
                        QaEvidence.record("loot-invalid-weight", !form.error.isBlank() && entry.weight != 0,
                                "Invalid weight rejected without changing entry", form.error);
                    }
                }
                stable = 0;
                captured = false;
                stage++;
            }
        } catch (Throwable failure) {
            QaEvidence.record(
                    "cold-painter-exception",
                    false,
                    "Painter initializes and renders at cold boot",
                    failure.toString());
            failure.printStackTrace();
            client.setScreen(new TitleScreen());
            client.stop();
            stage = 4;
        }
    }

    private static void press(net.minecraft.client.gui.screens.Screen screen, String key) {
        var button =
                screen.children().stream()
                        .filter(Button.class::isInstance)
                        .map(Button.class::cast)
                        .filter(b ->
                                b.getMessage()
                                        .getString()
                                        .equals(MusicScreen.text(key).getString()))
                        .findFirst()
                        .orElseThrow();
        button.onPress();
    }
}
