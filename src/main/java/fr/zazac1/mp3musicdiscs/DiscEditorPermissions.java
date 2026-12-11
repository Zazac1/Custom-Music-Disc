package fr.zazac1.mp3musicdiscs;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;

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

    public static boolean isAdministrator(ServerPlayer player) {
        if (player == null) return false;
        MinecraftServer server = player.level().getServer();
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                || server != null && !server.isDedicatedServer()
                && server.isSingleplayerOwner(new NameAndId(player.getUUID(), player.getScoreboardName()));
    }

    public static boolean canEdit(ServerPlayer player) {
        return isAdministrator(player) || player != null && store != null
                && player.level().getServer() == activeServer && store.contains(player.getUUID());
    }

    public static boolean administratorSource(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer
                ? isAdministrator((ServerPlayer) source.getEntity())
                : source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static boolean editorSource(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer
                ? canEdit((ServerPlayer) source.getEntity()) : administratorSource(source);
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
