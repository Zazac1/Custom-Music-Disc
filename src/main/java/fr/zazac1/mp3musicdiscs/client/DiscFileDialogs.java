package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Native backup archive chooser using Minecraft's bundled LWJGL runtime. */
final class DiscFileDialogs {
    static void openZip(Consumer<Path> selected, Consumer<String> failed) {
        run(
                I18n.get("mp3musicdiscs.file_dialog.open_title"),
                initialDirectory(),
                false,
                selected,
                failed);
    }

    static void saveJson(String filename, Consumer<Path> selected, Consumer<String> failed) {
        run(
                I18n.get("mp3musicdiscs.file_dialog.save_title"),
                Path.of(initialDirectory(), filename).toString(),
                true,
                "*.zip",
                I18n.get("mp3musicdiscs.file_dialog.filter"),
                selected,
                failed);
    }

    static void saveZip(String filename, Consumer<Path> selected, Consumer<String> failed) {
        run(
                I18n.get("mp3musicdiscs.file_dialog.datapack_title"),
                Path.of(initialDirectory(), filename).toString(),
                true,
                "*.zip",
                I18n.get("mp3musicdiscs.file_dialog.zip_filter"),
                selected,
                failed);
    }

    private static void run(
            String title,
            String defaultPath,
            boolean save,
            Consumer<Path> selected,
            Consumer<String> failed) {
        run(
                title,
                defaultPath,
                save,
                "*.zip",
                I18n.get("mp3musicdiscs.file_dialog.filter"),
                selected,
                failed);
    }

    private static void run(
            String title,
            String defaultPath,
            boolean save,
            String pattern,
            String filterDescription,
            Consumer<Path> selected,
            Consumer<String> failed) {
        // A chooser result belongs to the screen that requested it, including its access rights.
        final Object origin = Minecraft.getInstance().gui.screen();
        Thread thread =
                new Thread(
                        () -> {
                            try (MemoryStack stack = MemoryStack.stackPush()) {
                                PointerBuffer filters = stack.pointers(stack.UTF8(pattern));
                                String result =
                                        save
                                                ? TinyFileDialogs.tinyfd_saveFileDialog(
                                                        title,
                                                        defaultPath,
                                                        filters,
                                                        filterDescription)
                                                : TinyFileDialogs.tinyfd_openFileDialog(
                                                        title,
                                                        defaultPath,
                                                        filters,
                                                        filterDescription,
                                                        false);
                                Minecraft.getInstance()
                                        .execute(() -> {
                                            if (origin == null || Minecraft.getInstance().gui.screen() != origin) return;
                                            focusGame();
                                            if (result != null && !result.isBlank())
                                                selected.accept(Path.of(result));
                                        });
                            } catch (Throwable error) {
                                Mp3MusicDiscsMod.LOGGER.error("Native file chooser failed", error);
                                Minecraft.getInstance()
                                        .execute(() -> {
                                            if (origin == null || Minecraft.getInstance().gui.screen() != origin) return;
                                            focusGame();
                                            failed.accept(
                                                    "Could not open the file chooser: "
                                                            + error.getMessage());
                                        });
                            }
                        },
                        "CustomMusicDisc-NativeFileDialog");
        thread.setDaemon(true);
        thread.start();
    }

    private static String initialDirectory() {
        Path home = Path.of(System.getProperty("user.home"));
        Path documents = home.resolve("Documents");
        return Files.isDirectory(documents) ? documents.toString() : home.toString();
    }

    private static void focusGame() {
        try {
            Minecraft client = Minecraft.getInstance();
            if (client != null && client.getWindow() != null) {
                SDLVideo.SDL_ShowWindow(client.getWindow().handle());
                SDLVideo.SDL_RaiseWindow(client.getWindow().handle());
            }
        } catch (Throwable ignored) {
            // Focus restoration must not turn a successful import/export into an error.
        }
    }

    private DiscFileDialogs() {}
}
