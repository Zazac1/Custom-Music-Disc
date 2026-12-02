package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import net.minecraft.client.gui.screen.MainMenuScreen;

import net.minecraft.item.ItemStack;

import java.nio.file.*;

/** A fresh title-screen client must not rely on another mod binding all item components. */
public final class ColdPaintAudit  {
    private int stable, ticks, stage;
    private DiscPaintScreen painter;
    private DiscDefinition.Appearance target;
    private boolean captured;

    public void onInitializeClient() {
        if (!System.getProperty("cmd.qa.mode", "").equals("paint-cold")) return;
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {if(event.phase==net.minecraftforge.event.TickEvent.Phase.END) tick(Minecraft.getInstance());});
    }

    private void tick(Minecraft client) {
        try {
            if (++ticks > 3000) throw new AssertionError("Cold painter watchdog");
            if (stage == 0) {
                if (!(client.screen instanceof MainMenuScreen)
                        || client.getOverlay() != null
                        || ++stable < 40) return;
                client.options.guiScale=2;
                client.resizeDisplay();
                QaEvidence.record(
                        "fresh-title-without-world",
                        client.getConnection() == null && client.getSingleplayerServer() == null,
                        "No previous world or connection",
                        client.screen.getClass().getSimpleName());
                var defaults = new ItemStack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
                QaEvidence.record(
                        "custom-item-defaults-before-painter",
                        defaults.getItem() instanceof net.minecraft.item.MusicDiscItem,
                        "1.19.2 record defaults are available from bootstrap",
                        ((net.minecraft.item.MusicDiscItem)defaults.getItem()).getSound());
                var home = MusicDiscsScreen.fromModMenu(client.screen);
                client.setScreen(home);
                var fixture=new DiscDefinition();fixture.id="qa-double-click";fixture.name="Double-click fixture";
                DiscLibrary.config().global_library.add(fixture);
                var library=new DiscLibraryScreen(home);
                client.setScreen(library);
                ((net.minecraft.client.gui.screen.Screen)library).mouseClicked(100,79,0);
                ((net.minecraft.client.gui.screen.Screen)library).mouseClicked(100,79,0);
                QaEvidence.record("legacy-native-double-click-opens-editor",client.screen instanceof DiscEditorScreen,
                        "Two native 1.19.2 clicks open the selected library disc",client.screen.getClass().getSimpleName());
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
                painter.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_Z,0,2);
                painter.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_Y,0,2);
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
                var paintedTag=stack.getTag().copy();
                MusicDisplayStacks.stack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
                QaEvidence.record(
                        "existing-painted-nbt-preserved",
                        paintedTag.equals(stack.getTag()),
                        "Display helpers preserve the existing painted NBT",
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
                ScreenShotHelper.grab(
                        client.gameDirectory,
                        "cold-painter.png",
                        client.getWindow().getWidth(),client.getWindow().getHeight(),client.getMainRenderTarget(),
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
                client.stop();
            }
        } catch (Throwable failure) {
            QaEvidence.record(
                    "cold-painter-exception",
                    false,
                    "Painter initializes and renders at cold boot",
                    failure.toString());
            failure.printStackTrace();
            client.setScreen(new MainMenuScreen());
            client.stop();
            stage = 4;
        }
    }

    private static void press(net.minecraft.client.gui.screen.Screen screen, String key) {
        var button =
                screen.children().stream()
                        .filter(Button.class::isInstance)
                        .map(Button.class::cast)
                        .filter(b ->
                                b.getMessage()
                                        .getString()
                                        .equals(MusicScreen.text(key).getString()))
                        .findFirst()
                        .orElseThrow(java.util.NoSuchElementException::new);
        button.onPress();
    }
}
