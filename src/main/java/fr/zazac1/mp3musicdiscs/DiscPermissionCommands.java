package fr.zazac1.mp3musicdiscs;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Operator/world-owner commands; grants require an online client with the music protocol. */
public final class DiscPermissionCommands {
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("permissions")
                .requires(DiscEditorPermissions::administratorSource)
                .executes(context -> list(context.getSource()))
                .then(Commands.literal("list").executes(context -> list(context.getSource())))
                .then(Commands.literal("grant")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> grant(context.getSource(), EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("revoke")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    List<String> names = new ArrayList<String>();
                                    try {
                                        for (Map.Entry<UUID, String> value : DiscEditorPermissions.creators(context.getSource().getServer()).entrySet()) {
                                            names.add(value.getValue());
                                            names.add(value.getKey().toString());
                                        }
                                    } catch (IOException ignored) {
                                    }
                                    return SharedSuggestionProvider.suggest(names, builder);
                                })
                                .executes(context -> revoke(context.getSource(), StringArgumentType.getString(context, "player")))));
    }

    private static int grant(CommandSourceStack source, ServerPlayer player) {
        if (!MusicServerNetwork.supported(player)) {
            source.sendFailure(Component.literal("The player must also have Custom Music Disc installed."));
            return 0;
        }
        try {
            boolean changed = DiscEditorPermissions.current(source.getServer()).grant(player.getUUID(), player.getScoreboardName());
            if (changed) refresh(player);
            source.sendSuccess(() -> Component.literal("Music disc library access " + (changed ? "granted to " : "already granted to ") + player.getScoreboardName() + "."), true);
            return 1;
        } catch (IOException failure) {
            return failed(source, failure);
        }
    }

    private static int revoke(CommandSourceStack source, String value) {
        try {
            Map<UUID, String> entries = DiscEditorPermissions.creators(source.getServer());
            UUID selected = null;
            try {
                UUID id = UUID.fromString(value);
                if (entries.containsKey(id)) selected = id;
            } catch (IllegalArgumentException ignored) {
            }
            if (selected == null) {
                for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
                    if (online.getScoreboardName().equalsIgnoreCase(value)
                            && entries.containsKey(online.getUUID())) {
                        selected = online.getUUID();
                        break;
                    }
                }
            }
            if (selected == null) {
                for (Map.Entry<UUID, String> entry : entries.entrySet()) {
                    if (!entry.getValue().equalsIgnoreCase(value)) continue;
                    if (selected != null) {
                        source.sendFailure(Component.literal("Several saved players have that name; use the UUID instead."));
                        return 0;
                    }
                    selected = entry.getKey();
                }
            }
            if (selected == null) {
                source.sendFailure(Component.literal("No music disc library grant was found for " + value + "."));
                return 0;
            }
            String name = entries.get(selected);
            DiscEditorPermissions.current(source.getServer()).revoke(selected);
            ServerPlayer player = source.getServer().getPlayerList().getPlayer(selected);
            if (player != null) refresh(player);
            source.sendSuccess(() -> Component.literal("Music disc library access revoked for " + name + ". Operators and the world owner keep their normal access."), true);
            return 1;
        } catch (IOException failure) {
            return failed(source, failure);
        }
    }

    private static void refresh(ServerPlayer player) {
        player.level().getServer().getCommands().sendCommands(player);
        MusicServerNetwork.permissionsChanged(player);
    }

    private static int list(CommandSourceStack source) {
        try {
            Map<UUID, String> entries = DiscEditorPermissions.creators(source.getServer());
            List<String> names = new ArrayList<String>();
            for (Map.Entry<UUID, String> entry : entries.entrySet()) {
                if (names.size() == 50) break;
                names.add(entry.getValue() + " (" + entry.getKey() + ")");
            }
            String text = "Music disc library grants in this world (" + entries.size() + "): "
                    + (names.isEmpty() ? "none" : String.join(", ", names))
                    + (entries.size() > names.size() ? "; further entries omitted" : "");
            source.sendSuccess(() -> Component.literal(text), false);
            return entries.size();
        } catch (IOException failure) {
            return failed(source, failure);
        }
    }

    private static int failed(CommandSourceStack source, IOException failure) {
        Mp3MusicDiscsMod.LOGGER.error("Could not update music disc permissions", failure);
        source.sendFailure(Component.literal("Music disc permissions could not be saved or loaded; existing permissions were preserved."));
        return 0;
    }

    private DiscPermissionCommands() {}
}
