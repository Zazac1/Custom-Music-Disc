package fr.zazac1.mp3musicdiscs;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.server.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.storage.FolderName;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;

/** Uses the same save identity and lifecycle as Custom Recipe and Custom Loot Tables. */
public final class WorldDiscAssignments {
    private static volatile String activeWorldId = "";
    private static volatile String activeWorldName = "";
    private static volatile MinecraftServer activeServer;

    private WorldDiscAssignments() {}

    public static void initialize() {
        MinecraftForge.EVENT_BUS.addListener((FMLServerStartingEvent event) -> {
            var server=event.getServer();
            DiscEditorPermissions.start(server, server.getWorldPath(FolderName.ROOT));
            activeWorldId = worldId(server.getWorldPath(FolderName.ROOT));
            activeWorldName = server.getWorldData().getLevelName();
            if (activeWorldName == null || fr.zazac1.mp3musicdiscs.Java8.isBlank(activeWorldName))
                activeWorldName = "Current world";
            activeServer = server;
            DiscLibraryConfig config = DiscLibrary.config();
            config.recoverLegacy(activeWorldId, activeWorldName);
            config.library(activeWorldId, activeWorldName);
            if (!server.isDedicatedServer())
                config.synchronizeAutomatic(activeWorldId, activeWorldName);
            DiscLibrary.save();
        });
        // Data packs load before SERVER_STARTING knows the save path.
        MinecraftForge.EVENT_BUS.addListener((FMLServerStartedEvent event) -> reload());
        MinecraftForge.EVENT_BUS.addListener((FMLServerStoppedEvent event) -> {
            DiscEditorPermissions.stop();
            activeServer = null;
            activeWorldId = "";
            activeWorldName = "";
        });
    }

    public static String activeWorldId() {
        return activeWorldId;
    }

    public static String activeWorldName() {
        return activeWorldName;
    }

    public static MinecraftServer server() {
        return activeServer;
    }

    public static String worldId(Path path) {
        String normalized = path.toAbsolutePath().normalize().toString();
        return "world-" + UUID.nameUUIDFromBytes(normalized.getBytes(StandardCharsets.UTF_8));
    }

    public static void reload() {
        MinecraftServer server = activeServer;
        if (server != null)
            server.execute(() -> {
                if (server != activeServer) return;
                server.getCommands()
                        .performCommand(
                                server.createCommandSourceStack().withSuppressedOutput(), "reload");
            });
    }
}
