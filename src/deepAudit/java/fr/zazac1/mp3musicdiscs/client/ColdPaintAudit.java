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
public final class ColdPaintAudit {
    private int stable, ticks, stage;
    private DiscPaintScreen painter;
    private DiscDefinition.Appearance target;
    private boolean captured;

    public void onInitializeClient() {
        if (!System.getProperty("cmd.qa.mode", "").equals("paint-cold")) return;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
    }

    private void tick(Minecraft client) {
        try {
            if (++ticks > 3000) throw new AssertionError("Cold painter watchdog");
            if (stage == 0) {
                if (!(client.gui.screen() instanceof TitleScreen)
                        || client.gui.overlay() != null
                        || ++stable < 40) return;
                client.options.guiScale().set(2);
                client.resizeGui();
                QaEvidence.record(
                        "fresh-title-without-world",
                        client.getConnection() == null && client.getSingleplayerServer() == null,
                        "No previous world or connection",
                        client.gui.screen().getClass().getSimpleName());
                var holder =
                        BuiltInRegistries.ITEM
                                .get(
                                        BuiltInRegistries.ITEM.getKey(
                                                Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get()))
                                .orElseThrow();
                boolean companions =
                        net.neoforged.fml.ModList.get().isLoaded("customrecipe")
                                || net.neoforged.fml.ModList.get().isLoaded("customloottables");
                QaEvidence.record(
                        "unbound-custom-item-before-painter",
                        companions || !holder.areComponentsBound(),
                        "Standalone cold boot exposes unbound components",
                        holder.areComponentsBound());
                String chooserVersion = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_getGlobalChar("tinyfd_version");
                boolean chooserFromRelease = org.lwjgl.util.tinyfd.TinyFileDialogs.class.getProtectionDomain().getCodeSource().getLocation()
                        .equals(Mp3MusicDiscsMod.class.getProtectionDomain().getCodeSource().getLocation());
                QaEvidence.record("native-archive-chooser-binding", chooserFromRelease && chooserVersion != null && !chooserVersion.isBlank(),
                        "Bundled TinyFD Java and native libraries load without opening a dialog", chooserVersion);
                var home = MusicDiscsScreen.fromModMenu(client.gui.screen());
                client.gui.setScreen(home);
                var disc = new DiscDefinition();
                target = disc.appearance;
                var editor = new DiscEditorScreen(home, disc, true);
                client.gui.setScreen(editor);
                press(editor, "paint.open");
                painter = (DiscPaintScreen) client.gui.screen();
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
                canvas.begin();
                canvas.draw(0, 0, 0xFFFF00FF, 1);
                canvas.end();
                var changed = DiscPaintScreen.class.getDeclaredMethod("changed");
                changed.setAccessible(true);
                changed.invoke(painter);
                stack = (ItemStack) QaEvidence.field(painter, "preview");
                var model = stack.get(DataComponents.CUSTOM_MODEL_DATA);
                QaEvidence.record(
                        "painting-updates-native-preview",
                        model != null && model.colors().getFirst() == 0xFF00FF,
                        "Painting updates the displayed model data",
                        model);
                press(painter, "paint.undo");
                press(painter, "paint.redo");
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
                        BuiltInRegistries.ITEM
                                .get(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                                .orElseThrow()
                                .components();
                MusicDisplayStacks.stack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
                QaEvidence.record(
                        "bound-components-preserved",
                        components
                                == BuiltInRegistries.ITEM
                                        .get(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                                        .orElseThrow()
                                        .components(),
                        "Display helpers do not replace an already bound component map",
                        true);
                painter.resize(320, 240);
                painter.resize(640, 360);
                client.resizeGui();
                QaEvidence.record(
                        "cold-paint-resize",
                        client.gui.screen() == painter,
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
                        client.gameRenderer.mainRenderTarget(),
                        1,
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
                        client.gui.screen() == painter,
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
                client.stop();
            }
        } catch (Throwable failure) {
            QaEvidence.record(
                    "cold-painter-exception",
                    false,
                    "Painter initializes and renders at cold boot",
                    failure.toString());
            failure.printStackTrace();
            client.gui.setScreen(new TitleScreen());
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
}
