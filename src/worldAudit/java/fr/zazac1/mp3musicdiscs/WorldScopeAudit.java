package fr.zazac1.mp3musicdiscs;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RegistryKey;
import net.minecraft.loot.LootTable;

import java.nio.file.Files;
import java.nio.file.Path;

/** Two real dedicated-server starts, using one disposable config and two separate saves. */
public final class WorldScopeAudit implements ModInitializer {
    private boolean finished;
    private int ticks;

    @Override
    public void onInitialize() {
        Path directory = FabricLoader.getInstance().getGameDir();
        String expected = System.getProperty("mp3.audit.world", "audit-a");
        if (!DiscLibrary.get().isEmpty())
            throw new AssertionError("Global templates leaked before world startup");
        var config = DiscLibrary.config();
        config.global_library.clear();
        config.world_libraries.clear();
        config.legacy_recovery_pending = false;
        var global = disc("global-only");
        global.all_worlds = true;
        config.global_library.add(global);
        for (String world : new String[] {"audit-a", "audit-b"})
            config.library(WorldDiscAssignments.worldId(directory.resolve(world)), world)
                    .add(disc(world + "-only"));
        config.default_editor_target_id =
                WorldDiscAssignments.worldId(
                        directory.resolve(expected.equals("audit-a") ? "audit-b" : "audit-a"));
        if (!DiscLibrary.save()) throw new AssertionError("Fixture could not be saved");

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (finished || ++ticks < 100) return;
            finished = true;
            JsonObject result = new JsonObject();
            try {
                var commandRoot = server.getCommands().getDispatcher().getRoot();
                var primaryCommand = commandRoot.getChild("custommusicdisc");
                var legacyCommand = commandRoot.getChild("mp3musicdiscs");
                if (primaryCommand == null
                        || legacyCommand == null
                        || legacyCommand.getRedirect() != primaryCommand
                        || legacyCommand.getCommand() != primaryCommand.getCommand()
                        || legacyCommand.getRequirement() != primaryCommand.getRequirement())
                    throw new AssertionError(
                            "Renamed command or compatibility alias lost its action/permission");
                result.addProperty("command_alias_valid", true);
                String expectedId = WorldDiscAssignments.worldId(directory.resolve(expected));
                if (!WorldDiscAssignments.activeWorldId().equals(expectedId))
                    throw new AssertionError("Wrong running save identity");
                var discs = DiscLibrary.get();
                if (discs.size() != 1 || !discs.get(0).id.equals(expected + "-only"))
                    throw new AssertionError(
                            "Runtime library leaked another target: "
                                    + discs.stream().map(d -> d.id).collect(java.util.stream.Collectors.toList()));
                var tableKey =
                        RegistryKey.create(
                                Registries.LOOT_TABLE,
                                Identifier.parse("minecraft:chests/simple_dungeon"));
                var table = server.reloadableRegistries().getLootTable(tableKey);
                var ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
                String json =
                        LootTable.DIRECT_CODEC.encodeStart(ops, table).getOrThrow().toString();
                if (!json.contains(expected + "-only")
                        || json.contains("global-only")
                        || json.contains(
                                (expected.equals("audit-a") ? "audit-b" : "audit-a") + "-only"))
                    throw new AssertionError("Reloaded loot table did not respect world isolation");
                result.addProperty("passed", true);
                result.addProperty("world", expected);
                result.addProperty("world_id", expectedId);
                result.addProperty("runtime_disc", discs.get(0).id);
                result.addProperty("editor_target", config.default_editor_target_id);
                result.addProperty("loot_table", json);
            } catch (Throwable failure) {
                result.addProperty("passed", false);
                result.addProperty("error", failure.toString());
                failure.printStackTrace();
            }
            try {
                fr.zazac1.mp3musicdiscs.Java8.writeString(
                        directory.resolve(expected + "-result.json"),
                        new GsonBuilder().setPrettyPrinting().create().toJson(result));
            } catch (Exception failure) {
                throw new RuntimeException(failure);
            }
            server.halt(false);
        });
    }

    private static DiscDefinition disc(String id) {
        var disc = new DiscDefinition();
        disc.id = id;
        var loot = new DiscDefinition.LootPlacement();
        loot.table = "minecraft:chests/simple_dungeon";
        disc.loot.add(loot);
        return disc;
    }
}
