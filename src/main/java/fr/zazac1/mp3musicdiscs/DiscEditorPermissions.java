package fr.zazac1.mp3musicdiscs;

import net.minecraft.command.CommandSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.ServerPlayerEntity;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/** Custom editor access never grants vanilla operator permissions. */
public final class DiscEditorPermissions {
    private static MinecraftServer activeServer;
    private static DiscCreationPermissionStore store;

    public static void start(MinecraftServer server, Path world) {
        activeServer = server;
        store = null;
        try {
            store = DiscCreationPermissionStore.load(world.resolve("data/custommusicdisc-permissions.json"));
        } catch (IOException failure) {
            Mp3MusicDiscsMod.LOGGER.error("Could not load music disc permissions; delegated access is disabled", failure);
        }
    }

    public static void stop() {
        store = null;
        activeServer = null;
    }

    public static boolean isAdministrator(ServerPlayerEntity player) {
        if (player == null) return false;
        MinecraftServer server = player.level.getServer();
        return player.hasPermissions(2)
                || server != null && !server.isDedicatedServer()
                && server.isSingleplayerOwner(player.getGameProfile());
    }

    public static boolean canEdit(ServerPlayerEntity player) {
        return isAdministrator(player) || player != null && store != null
                && player.level.getServer() == activeServer && store.contains(player.getUUID());
    }

    public static boolean administratorSource(CommandSource source) {
        return source.getEntity() instanceof ServerPlayerEntity
                ? isAdministrator((ServerPlayerEntity) source.getEntity())
                : source.hasPermission(2);
    }

    public static boolean editorSource(CommandSource source) {
        return source.getEntity() instanceof ServerPlayerEntity
                ? canEdit((ServerPlayerEntity) source.getEntity()) : administratorSource(source);
    }

    static DiscCreationPermissionStore current(MinecraftServer server) throws IOException {
        if (server != activeServer || store == null)
            throw new IOException("Music disc permission file is unavailable; existing data is preserved");
        return store;
    }

    static Map<UUID, String> creators(MinecraftServer server) throws IOException {
        return current(server).entries();
    }

    private DiscEditorPermissions() {}
}
