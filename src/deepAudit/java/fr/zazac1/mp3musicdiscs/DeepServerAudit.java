package fr.zazac1.mp3musicdiscs;

import com.google.gson.*;

import net.minecraft.util.math.BlockPos;

import net.minecraft.util.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.loot.LootContext;
import net.minecraft.loot.LootParameterSets;
import net.minecraft.loot.LootParameters;
import net.minecraft.util.math.vector.Vector3d;

import java.nio.file.*;
import java.util.*;

public final class DeepServerAudit  {
    private static final String MODE = System.getProperty("cmd.qa.mode", "core");
    private boolean done;
    private int ticks;
    private boolean networkReady;
    private int stepIndex;
    private int initialNetworkDiscs;
    private String pendingStep;
    private List<DiscDefinition> audioCases;

    @com.github.bsideup.jabel.Desugar

    private record Step(
            String name,
            String role,
            String action,
            String disc,
            boolean offhand,
            int times,
            String setup) {}

    private final List<Step> steps =
            fr.zazac1.mp3musicdiscs.Java8.list(
                    new Step("guest-command", "guest", "command", "", false, 1, "keep"),
                    new Step("operator-command", "op", "command", "", false, 1, "keep"),
                    new Step(
                            "remote-disc-selector",
                            "guest",
                            "selector",
                            "",
                            false,
                            1,
                            "blank-main"),
                    new Step(
                            "reject-client-only-id",
                            "guest",
                            "select",
                            "local-track",
                            false,
                            1,
                            "blank-main"),
                    new Step(
                            "reject-global-id",
                            "guest",
                            "select",
                            "global-track",
                            false,
                            1,
                            "blank-main"),
                    new Step(
                            "reject-other-world-id",
                            "guest",
                            "select",
                            "foreign-track",
                            false,
                            1,
                            "blank-main"),
                    new Step(
                            "reject-unknown-id",
                            "guest",
                            "select",
                            "unknown-" + fr.zazac1.mp3musicdiscs.Java8.repeat("x",56),
                            false,
                            1,
                            "blank-main"),
                    new Step(
                            "reject-empty-hand",
                            "guest",
                            "select",
                            "server-track",
                            false,
                            1,
                            "empty"),
                    new Step(
                            "reject-wrong-item",
                            "guest",
                            "select",
                            "server-track",
                            false,
                            1,
                            "stone"),
                    new Step(
                            "main-hand-selection",
                            "guest",
                            "select",
                            "server-track",
                            false,
                            1,
                            "blank-main"),
                    new Step("remote-disc-name", "guest", "probe", "", false, 1, "keep"),
                    new Step(
                            "selection-spam",
                            "guest",
                            "select",
                            "server-track",
                            false,
                            100,
                            "blank-main"),
                    new Step(
                            "off-hand-selection",
                            "guest",
                            "select",
                            "server-track",
                            true,
                            1,
                            "blank-off"),
                    new Step(
                            "reject-unready-audio",
                            "guest",
                            "select",
                            "no-audio",
                            false,
                            1,
                            "blank-main"),
                    new Step("world-paint-preview", "op", "paint-preview", "", false, 1, "keep"),
                    new Step("op-audio-cache", "op", "load-audio", "", false, 1, "keep"),
                    new Step("guest-audio-cache", "guest", "load-audio", "", false, 1, "keep"),
                    new Step("native-jukebox-insert", "op", "jukebox", "", false, 1, "custom-main"),
                    new Step("observer-hears-jukebox", "guest", "probe", "", false, 1, "keep"),
                    new Step("observer-out-of-range", "guest", "probe", "", false, 1, "far"),
                    new Step("observer-returns", "guest", "probe", "", false, 1, "near"),
                    new Step(
                            "jukebox-end-of-track", "op", "wait-audio-end", "", false, 650, "keep"),
                    new Step("restart-jukebox", "op", "jukebox", "", false, 1, "reset-custom"),
                    new Step("two-jukeboxes", "op", "jukebox-second", "", false, 1, "custom-main"),
                    new Step("native-jukebox-stop", "op", "jukebox-second", "", false, 1, "empty"),
                    new Step("operator-save", "op", "edit-save", "", false, 1, "keep"),
                    new Step("observer-catalog-refresh", "guest", "probe", "", false, 1, "keep"),
                    new Step("guest-malicious-save", "guest", "forged-save", "", false, 1, "keep"),
                    new Step("stale-revision-save", "op", "stale-save", "", false, 1, "keep"),
                    new Step("bad-transfer-checksum", "op", "bad-checksum", "", false, 1, "keep"),
                    new Step(
                            "reject-invalid-audio-upload",
                            "op",
                            "upload-invalid",
                            "",
                            false,
                            100,
                            "keep"),
                    new Step("remote-audio-upload", "op", "upload-audio", "", false, 120, "keep"),
                    new Step("remote-share-export", "op", "share-export", "", false, 120, "keep"),
                    new Step(
                            "reject-ambiguous-share",
                            "op",
                            "share-ambiguous",
                            "",
                            false,
                            100,
                            "keep"),
                    new Step("remote-share-import", "op", "share-import", "", false, 120, "keep"),
                    new Step("remote-delete", "op", "delete-upload", "", false, 1, "keep"),
                    new Step("remote-recover", "op", "recover", "", false, 1, "keep"),
                    new Step("finish-op", "op", "finish", "", false, 1, "keep"),
                    new Step("finish-guest", "guest", "finish", "", false, 1, "keep"));

    public void onInitialize() {
        String origin=Mp3MusicDiscsMod.class.getProtectionDomain().getCodeSource().getLocation().toString();
        Path modFile=net.minecraftforge.fml.ModList.get().getModFileById(Mp3MusicDiscsMod.MOD_ID).getFile().getFilePath().toAbsolutePath().normalize();
        boolean exactClass=false;
        String className="fr/zazac1/mp3musicdiscs/Mp3MusicDiscsMod.class";
        try(java.util.zip.ZipFile archive=new java.util.zip.ZipFile(modFile.toFile());
            java.io.InputStream disk=archive.getInputStream(archive.getEntry(className));
            java.io.InputStream loaded=Mp3MusicDiscsMod.class.getResourceAsStream("/"+className)) {
            exactClass=Arrays.equals(Java8.readAllBytes(disk),Java8.readAllBytes(loaded));
        } catch(Exception failure) {throw new IllegalStateException("Cannot verify the loaded mod artifact",failure);}
        QaEvidence.record("artifact-origin", origin.equals("modjar://mp3musicdiscs") && exactClass
                        && modFile.getParent().equals(net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("mods").toAbsolutePath().normalize())
                        && modFile.getFileName().toString().startsWith("custommusicdisc-") && modFile.toString().endsWith(".jar"),
                "Forge's virtual modjar resolves to the isolated release bundle; loaded main class equals its JAR entry",
                Java8.map("origin",origin,"physical_jar",modFile.toString(),"class_bytes_match",exactClass));
        if (fr.zazac1.mp3musicdiscs.Java8.set("core", "network", "null-placement", "null-table").contains(MODE)
                || MODE.startsWith("clt-")) seed();
        if (MODE.startsWith("clt-")) seedCompanion();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent event) -> {if(event.phase==net.minecraftforge.event.TickEvent.Phase.END) tick(net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer());});
        Runtime.getRuntime()
                .addShutdownHook(
                        new Thread(() ->
                                QaEvidence.record(
                                        "world-context-cleared-on-stop",
                                        fr.zazac1.mp3musicdiscs.Java8.isBlank(WorldDiscAssignments.activeWorldId()),
                                        "Empty active identity after all shutdown listeners",
                                        WorldDiscAssignments.activeWorldId())));
    }

    private void seed() {
        var c = DiscLibrary.config();
        c.global_library.clear();
        c.world_libraries.clear();
        c.world_names.clear();
        c.legacy_recovery_pending = false;
        var dir = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get();
        String id = WorldDiscAssignments.worldId(dir.resolve("qa-world"));
        var global = disc("global-track", "Global track", null, 1, 1, 1);
        global.all_worlds = true;
        c.global_library.add(global);
        c.library("foreign-world", "Other")
                .add(disc("foreign-track", "Foreign track", null, 1, 1, 1));
        var own = c.library(id, "QA world");
        own.add(disc("server-track", "QA server track", null, 1, 1, 1));
        if (MODE.equals("network")) {
            own.get(0).automatic_copy = true;
            own.get(0).library_source_id = "global-track";
        }
        var silent = disc("no-audio", "No audio", null, 1, 1, 1);
        silent.source_mp3 = "";
        silent.audio_status = "not_converted";
        own.add(silent);
        own.add(disc("light", "Light loot", "minecraft:chests/simple_dungeon", 1, 1, 1));
        own.add(disc("heavy", "Heavy loot", "minecraft:chests/simple_dungeon", 999, 3, 5));
        var disabled =
                disc("disabled", "Disabled loot", "minecraft:chests/simple_dungeon", 1, 1, 1);
        disabled.loot.get(0).enabled = false;
        own.add(disabled);
        own.add(disc("missing-table", "Missing table", "qa:does_not_exist", 1, 1, 1));
        own.add(disc("fixed1", "Fixed one", "cmd-deep-audit:fixed1", 1, 1, 1));
        own.add(disc("fixed64", "Fixed sixty-four", "cmd-deep-audit:fixed64", 1, 64, 64));
        own.add(disc("range64", "Full range", "cmd-deep-audit:range64", 1, 1, 64));
        own.add(disc("inverted", "Inverted range", "cmd-deep-audit:inverted", 0, 5, 2));
        own.add(
                disc(
                        "clamped",
                        "Clamped range",
                        "cmd-deep-audit:clamped",
                        Integer.MAX_VALUE,
                        999,
                        999));
        own.add(disc("balanced-one", "Balanced 1", "cmd-deep-audit:balanced", 1, 1, 1));
        own.add(disc("balanced-three", "Balanced 3", "cmd-deep-audit:balanced", 3, 1, 1));
        // Reuse two existing discs so catalogue and identity tests keep the same fixtures.
        var one = own.get(own.size() - 2);
        var three = own.get(own.size() - 1);
        chanceFixture(one, "single", 1, 10);
        chanceFixture(one, "mixed", 1, 20);
        chanceFixture(three, "mixed", 3, 60);
        chanceFixture(three, "single", 10000, 0);
        var off = disc("disabled-fixture", "Disabled", "cmd-deep-audit:disabled", 1, 1, 1);
        off.loot.get(0).enabled = false;
        own.add(off);
        if (MODE.equals("null-placement")) own.get(0).loot.add(null);
        if (MODE.equals("null-table")) {
            var bad = new DiscDefinition.LootPlacement();
            bad.table = null;
            own.get(0).loot.add(bad);
        }
        if (MODE.equals("network")) own.removeIf(d -> fr.zazac1.mp3musicdiscs.Java8.set("inverted", "clamped").contains(d.id));
        c.default_editor_target_id = "foreign-world";
        c.default_editor_target_name = "Other";
        QaEvidence.record("seed-write", DiscLibrary.save(), "Test fixtures saved", own.size());
    }

    private static void chanceFixture(DiscDefinition disc, String name, int weight, int percent) {
        var placement = new DiscDefinition.LootPlacement();
        placement.table = "cmd-deep-audit:" + name;
        placement.weight = weight;
        placement.chance_percent = percent;
        disc.loot.add(placement);
    }

    private static DiscDefinition disc(
            String id, String name, String table, int weight, int min, int max) {
        var d = new DiscDefinition();
        d.id = id;
        d.name = name;
        d.description = "QA server description";
        d.source_mp3 = System.getProperty("cmd.qa.tone", "server-only.mp3");
        d.audio_status = "ready";
        if (table != null) {
            var p = new DiscDefinition.LootPlacement();
            p.table = table;
            p.weight = weight;
            p.chance_percent = 100;
            p.min_count = min;
            p.max_count = max;
            d.loot.add(p);
        }
        return d;
    }

    @SuppressWarnings("unchecked")
    private void seedCompanion() {
        try {
            Object config =
                    Class.forName("fr.zazac1.customloottables.ConfigLoader")
                            .getMethod("get")
                            .invoke(null);
            String world =
                    WorldDiscAssignments.worldId(
                            net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("qa-world"));
            Object target =
                    config.getClass()
                            .getMethod("getOrCreateWorldConfig", String.class, String.class)
                            .invoke(config, world, "QA world");
            var tables = (List<Object>) target.getClass().getField("loot_tables").get(target);
            tables.clear();
            Object table =
                    Class.forName("fr.zazac1.customloottables.LootTableDefinition")
                            .getConstructor()
                            .newInstance();
            table.getClass().getField("id").set(table, "cmd-deep-audit:fixed1");
            table.getClass().getField("mode").set(table, MODE.substring(4));
            Object entry =
                    Class.forName("fr.zazac1.customloottables.LootEntryDefinition")
                            .getConstructor()
                            .newInstance();
            entry.getClass().getField("min_count").setInt(entry, 2);
            entry.getClass().getField("max_count").setInt(entry, 2);
            ((List<Object>) table.getClass().getField("entries").get(table)).add(entry);
            tables.add(table);
            Object saved =
                    Class.forName("fr.zazac1.customloottables.ConfigLoader")
                            .getMethod("saveAndInvalidate", config.getClass())
                            .invoke(null, config);
            if (Boolean.FALSE.equals(saved))
                throw new IllegalStateException("Companion fixture could not be saved");
        } catch (Exception error) {
            throw new RuntimeException(error);
        }
    }

    private void tick(MinecraftServer server) {
        if (done) return;
        if (++ticks < 140) return;
        try {
            if (MODE.equals("permissions-network")) { PermissionServerAudit.tick(server); return; }
            if (MODE.equals("permissions-restart")) { PermissionServerAudit.restart(server); return; }
            if (MODE.equals("network")) {
                network(server);
                return;
            }
            if (MODE.startsWith("audio-")) {
                audio(server);
                return;
            }
            done = true;
            if (MODE.equals("core")) core(server);
            else if (MODE.equals("codec")) codec(server);
            else if (MODE.equals("storage-bounds")) storageBounds(server);
            else storage(server);
        } catch (Throwable e) {
            QaEvidence.record("harness-exception", false, "All checks run", e.toString());
            e.printStackTrace();
            done = true;
        }
        if (done) server.halt(false);
    }

    private void core(MinecraftServer server) throws Exception {
        QaEvidence.record(
                "dedicated-start",
                server.isDedicatedServer(),
                "Dedicated server starts without client classes",
                server.isDedicatedServer());
        var active = DiscLibrary.get();
        QaEvidence.record(
                "active-world-isolation",
                active.stream()
                        .noneMatch(
                                d -> d.id.equals("global-track") || d.id.equals("foreign-track")),
                "Only the running world's discs are active",
                active.stream().map(d -> d.id).collect(java.util.stream.Collectors.toList()));
        var playableStack=DiscStacks.create(DiscLibrary.get().get(0));
        QaEvidence.record("music-disc-item-tag",net.minecraft.tags.ItemTags.MUSIC_DISCS.contains(playableStack.getItem()),"1.16.5 identifies custom records through the vanilla music_discs tag",playableStack.getItem().toString());
        var qaLevel = server.overworld();
        var qaBoxPos = new BlockPos(0, 65, 0);
        var qaTop = qaBoxPos.above(); var qaBottom = qaBoxPos.below();
        qaLevel.setBlockAndUpdate(qaBoxPos, Blocks.JUKEBOX.defaultBlockState());
        qaLevel.setBlockAndUpdate(qaTop, Blocks.HOPPER.defaultBlockState());
        qaLevel.setBlockAndUpdate(qaBottom, Blocks.HOPPER.defaultBlockState());
        var box = (net.minecraft.tileentity.JukeboxTileEntity)qaLevel.getBlockEntity(qaBoxPos);
        var topHopper = (net.minecraft.tileentity.HopperTileEntity)qaLevel.getBlockEntity(qaTop);
        var bottomHopper = (net.minecraft.tileentity.HopperTileEntity)qaLevel.getBlockEntity(qaBottom);
        topHopper.setItem(0, playableStack.copy());
        topHopper.tick();
        boolean inserted = topHopper.isEmpty() && DiscStacks.id(box.getRecord()).equals(DiscStacks.id(playableStack));
        ((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$setPlaying(false);
        bottomHopper.tick();
        boolean extracted = box.getRecord().isEmpty() && DiscStacks.id(bottomHopper.getItem(0)).equals(DiscStacks.id(playableStack));
        QaEvidence.record("hopper-jukebox-accepts-disc",inserted && extracted,
                "Actual top and bottom hoppers insert and extract the same custom record through the Forge bridge",
                fr.zazac1.mp3musicdiscs.Java8.map("inserted",inserted,"extracted",extracted));
        qaLevel.setBlockAndUpdate(qaTop,Blocks.AIR.defaultBlockState());
        qaLevel.setBlockAndUpdate(qaBottom,Blocks.AIR.defaultBlockState());
        qaLevel.setBlockAndUpdate(qaBoxPos,Blocks.AIR.defaultBlockState());
        QaEvidence.record("blank-disc-recipe-loaded",server.getRecipeManager().byKey(new ResourceLocation("mp3musicdiscs:empty_music_disc")).isPresent(),"The blank disc crafting recipe loads on 1.19.2",true);
        var commands = server.getCommands().getDispatcher().getRoot();
        var primary = commands.getChild("custommusicdisc");
        var legacy = commands.getChild("mp3musicdiscs");
        QaEvidence.record(
                "commands-registered",
                primary != null && legacy != null,
                "Both editor command names exist",
                commands.getChildren().stream()
                        .map(n -> n.getName())
                        .filter(n -> n.contains("music"))
                        .collect(java.util.stream.Collectors.toList()));
        for (int level=0; level<=4; level++) {
            var source =
                    server.createCommandSourceStack()
                            .withPermission(level);
            boolean allowed = primary.getRequirement().test(source);
            boolean expected = level >= 2;
            QaEvidence.record(
                    "permission-" + level,
                    allowed == expected,
                    "Only gamemaster or higher: " + expected,
                    allowed);
            QaEvidence.record(
                    "alias-permission-" + level,
                    legacy.getRequirement().test(source) == allowed,
                    "Alias matches primary permission",
                    legacy.getRequirement().test(source));
        }
        var key =
                new ResourceLocation("minecraft:chests/simple_dungeon");
        var table = server.getLootTables().get(key);
        var params =
                new LootContext.Builder(server.overworld())
                        .withParameter(LootParameters.ORIGIN, new Vector3d(0, 64, 0));
        int low = 0,
                high = 0,
                lowRolls = 0,
                highRolls = 0,
                disabled = 0,
                min = Integer.MAX_VALUE,
                max = 0,
                modelErrors = 0;
        for (int i = 0; i < 1000; i++) {
            int quantity = 0, lightQuantity = 0;
            for (ItemStack stack :
                    table.getRandomItems(params.withOptionalRandomSeed(((long) i + 1) * 0x9E3779B97F4A7C15L).create(LootParameterSets.CHEST))) {
                String id = DiscStacks.id(stack);
                if (id.equals("light")) {
                    low += stack.getCount();
                    lightQuantity += stack.getCount();
                }
                if (id.equals("heavy")) {
                    high += stack.getCount();
                    quantity += stack.getCount();
                }
                if (id.equals("disabled")) disabled++;
                if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(id)) {
                    var data = stack.getTag();
                    if (data == null || data.getIntArray("mp3musicdiscs:pixels").length != 256)
                        modelErrors++;
                }
            }
            if (quantity > 0) {
                highRolls++;
                min = Math.min(min, quantity);
                max = Math.max(max, quantity);
            }
            if (lightQuantity > 0) lowRolls++;
        }
        QaEvidence.record(
                "loot-disabled", disabled == 0, "Disabled placement never drops", disabled);
        QaEvidence.record(
                "loot-model-components",
                modelErrors == 0,
                "All generated discs carry 256 RGB and opacity values",
                modelErrors);
        QaEvidence.record(
                "loot-quantity-range",
                min >= 3 && max <= 5,
                "Heavy placement produces 3–5 discs per roll",
                fr.zazac1.mp3musicdiscs.Java8.map("min", min, "max", max, "samples", 1000));
        QaEvidence.record(
                "loot-weight-affects-frequency",
                highRolls > lowRolls * 10,
                "Weight 999 is substantially more likely than weight 1",
                fr.zazac1.mp3musicdiscs.Java8.map("weight1_rolls", lowRolls, "weight999_rolls", highRolls, "samples", 1000));
        for (String name :
                fr.zazac1.mp3musicdiscs.Java8.list("fixed1", "fixed64", "range64", "inverted", "clamped", "disabled")) {
            var fixture =
                    server.getLootTables()
                            .get(
                                    new ResourceLocation("cmd-deep-audit:" + name));
            int observedMin = Integer.MAX_VALUE, observedMax = 0;
            for (int seed = 0; seed < 300; seed++) {
                int total =
                        fixture
                                .getRandomItems(params.withOptionalRandomSeed(((long) seed + 1) * 0x9E3779B97F4A7C15L).create(LootParameterSets.CHEST))
                                .stream()
                                .mapToInt(ItemStack::getCount)
                                .sum();
                observedMin = Math.min(observedMin, total);
                observedMax = Math.max(observedMax, total);
            }
            int expectedMin =
                    switch (name) {
                        case "fixed64", "clamped" -> 64;
                        case "inverted" -> 5;
                        case "disabled" -> 0;
                        default -> 1;
                    };
            int expectedMax = name.equals("range64") ? 64 : expectedMin;
            boolean correct = observedMin >= expectedMin && observedMax <= expectedMax;
            if (name.equals("range64")) correct &= observedMin <= 4 && observedMax >= 60;
            QaEvidence.record(
                    "loot-boundary-" + name,
                    correct,
                    "Native total quantity " + expectedMin + ".." + expectedMax,
                    fr.zazac1.mp3musicdiscs.Java8.map("min", observedMin, "max", observedMax, "samples", 300));
        }
        for (String chanceTable : new String[] {"single", "mixed"}) {
            var chancePool =
                    server.getLootTables()
                            .get(
                                    new ResourceLocation("cmd-deep-audit:" + chanceTable));
            int oneDrops = 0, threeDrops = 0;
            for (int seed = 0; seed < 10000; seed++)
                for (var stack :
                        chancePool.getRandomItems(params.withOptionalRandomSeed(((long) seed + 1) * 0x9E3779B97F4A7C15L).create(LootParameterSets.CHEST))) {
                    if (DiscStacks.id(stack).equals("balanced-one")) oneDrops += stack.getCount();
                    if (DiscStacks.id(stack).equals("balanced-three")) threeDrops += stack.getCount();
                }
            boolean single = chanceTable.equals("single");
            QaEvidence.record(
                    "loot-chance-" + chanceTable,
                    single ? oneDrops >= 850 && oneDrops <= 1150 && threeDrops == 0
                            : oneDrops >= 390 && oneDrops <= 610 && threeDrops >= 4250 && threeDrops <= 4750,
                    single ? "10% and 0% even with a zero-chance competitor of weight 10000"
                            : "Weights 1:3 with chances 20% and 60% give 5% and 45%",
                    "10000 rolls, first=" + oneDrops + ", second=" + threeDrops);
        }
        var balanced =
                server.getLootTables()
                        .get(
                                new ResourceLocation("cmd-deep-audit:balanced"));
        int first = 0, third = 0;
        for (int seed = 0; seed < 10000; seed++)
            for (var stack :
                    balanced.getRandomItems(params.withOptionalRandomSeed(((long) seed + 1) * 0x9E3779B97F4A7C15L).create(LootParameterSets.CHEST))) {
                if (DiscStacks.id(stack).equals("balanced-one")) first += stack.getCount();
                if (DiscStacks.id(stack).equals("balanced-three")) third += stack.getCount();
            }
        QaEvidence.record(
                "loot-1-to-3-distribution",
                first + third == 10000 && first >= 2300 && first <= 2700,
                "One weighted draw per roll; weight 1 receives approximately 25%",
                fr.zazac1.mp3musicdiscs.Java8.map("weight1", first, "weight3", third, "rolls", 10000));
        for (var d : active) {
            var stack = DiscStacks.create(d);
            QaEvidence.record(
                    "stack-identity-" + d.id,
                    DiscStacks.id(stack).equals(d.id),
                    "Created stack retains selected ID",
                    DiscStacks.id(stack));
        }
        var c = DiscLibrary.config();
        int before = c.global_library.size();
        Path tmp = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("mp3musicdiscs.json.tmp");
        Files.createDirectory(tmp);
        boolean saved =
                DiscLibrary.change(config ->
                        config.global_library.add(disc("rollback", "Rollback", null, 1, 1, 1)));
        QaEvidence.record(
                "failed-write-rollback",
                !saved && DiscLibrary.config().global_library.size() == before,
                "Failed multi-world write restores in-memory state",
                fr.zazac1.mp3musicdiscs.Java8.map("save", saved, "global_size", DiscLibrary.config().global_library.size()));
        Files.delete(tmp);
        var threads = new ArrayList<Thread>();
        for (int i = 0; i < 8; i++) {
            final int n = i;
            var t =
                    new Thread(() -> {
                        for (int j = 0; j < 15; j++) {
                            final int count = j;
                            DiscLibrary.change(config ->
                                    config.global_library.add(
                                            disc(
                                                    "thread-" + n + "-" + count,
                                                    "Concurrent",
                                                    null,
                                                    1,
                                                    1,
                                                    1)));
                        }
                    });
            threads.add(t);
            t.start();
        }
        for (var t : threads) t.join();
        var disk =
                DiscLibraryConfig.read(
                        new JsonParser().parse(
                                fr.zazac1.mp3musicdiscs.Java8.readString(
                                        net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                                                .resolve("mp3musicdiscs.json"))));
        QaEvidence.record(
                "concurrent-transaction-writes",
                disk.global_library.size() == before + 120,
                "120 concurrent additions persist without JSON corruption or lost entries",
                disk.global_library.size() - before);
        Path folder = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get();
        Path lockSource = folder.resolve("qa-rename-source.txt");
        Path lockTarget = folder.resolve("qa-rename-target.txt");
        fr.zazac1.mp3musicdiscs.Java8.writeString(lockSource, "new"); fr.zazac1.mp3musicdiscs.Java8.writeString(lockTarget, "old");
        var transientLock = java.nio.channels.FileChannel.open(lockTarget,
                StandardOpenOption.READ, (java.nio.file.OpenOption) java.lang.Enum.valueOf((Class) Class.forName("com.sun.nio.file.ExtendedOpenOption"),"NOSHARE_DELETE"));
        var releaseLock = new Thread(() -> {
            try { Thread.sleep(35); transientLock.close(); }
            catch (Exception failure) { throw new RuntimeException(failure); }
        });
        releaseLock.start();
        try { DiscStorage.move(lockSource, lockTarget); }
        finally { releaseLock.join(); transientLock.close(); }
        QaEvidence.record("storage-transient-sharing-lock",
                fr.zazac1.mp3musicdiscs.Java8.readString(lockTarget).equals("new") && !Files.exists(lockSource),
                "A briefly denied Windows rename commits after bounded retries", fr.zazac1.mp3musicdiscs.Java8.readString(lockTarget));
        fr.zazac1.mp3musicdiscs.Java8.writeString(lockSource, "replacement");
        boolean denied = false;
        try (var permanentLock = java.nio.channels.FileChannel.open(lockTarget,
                StandardOpenOption.READ, (java.nio.file.OpenOption) java.lang.Enum.valueOf((Class) Class.forName("com.sun.nio.file.ExtendedOpenOption"),"NOSHARE_DELETE"))) {
            try { DiscStorage.move(lockSource, lockTarget); }
            catch (AccessDeniedException expected) { denied = true; }
        }
        QaEvidence.record("storage-permanent-sharing-lock-preserves",
                denied && fr.zazac1.mp3musicdiscs.Java8.readString(lockTarget).equals("new")
                        && fr.zazac1.mp3musicdiscs.Java8.readString(lockSource).equals("replacement"),
                "A persistent lock fails without replacing the prior destination or losing the source", denied);
        Files.delete(lockSource); Files.delete(lockTarget);
    }

    private void storage(MinecraftServer server) throws Exception {
        Path file = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("mp3musicdiscs.json");
        String before = Files.exists(file) ? fr.zazac1.mp3musicdiscs.Java8.readString(file) : "";
        boolean saved = DiscLibrary.save();
        if (MODE.equals("external-recovery")) {
            QaEvidence.record(
                    "unreadable-save-blocked",
                    !DiscLibrary.save(),
                    "Automatic writes preserve the unreadable original",
                    DiscLibrary.save());
            var imported = new DiscLibraryConfig();
            var disc = new DiscDefinition();
            disc.id = "restored-disc";
            imported.global_library.add(disc);
            Path archive = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("external-backup.zip");
            DiscShare.exportTo(imported, archive);
            boolean restored =
                    DiscLibrary.importConfiguration(
                            DiscShare.read(archive).install(DiscLibrary.audioDirectory()));
            QaEvidence.record(
                    "external-import-success",
                    restored,
                    "Confirmed portable backup can restore an unreadable configuration",
                    restored);
            QaEvidence.record(
                    "external-import-data",
                    DiscLibrary.config().global_library.stream()
                            .anyMatch(d -> d.id.equals("restored-disc")),
                    "Restored configuration contains its disc",
                    DiscLibrary.config().global_library.size());
            try (var files = Files.list(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get())) {
                QaEvidence.record(
                        "external-import-original-preserved",
                        files.anyMatch(p -> {
                            try {
                                return p.getFileName().toString().contains(".unreadable-")
                                        && fr.zazac1.mp3musicdiscs.Java8.readString(p).equals("{\"schema_version\":");
                            } catch (Exception error) {
                                return false;
                            }
                        }),
                        "Unreadable original bytes are preserved independently",
                        restored);
            }
        }
        if (MODE.equals("corrupt") || MODE.equals("future"))
            QaEvidence.record(
                    "preserve-unreadable-config",
                    !saved && fr.zazac1.mp3musicdiscs.Java8.readString(file).equals(before),
                    "Unreadable/future config never overwritten",
                    fr.zazac1.mp3musicdiscs.Java8.map("save", saved, "same_contents", fr.zazac1.mp3musicdiscs.Java8.readString(file).equals(before)));
        if (MODE.equals("restart"))
            QaEvidence.record(
                    "persist-across-restart",
                    DiscLibrary.config().global_library.size() == 121,
                    "All concurrent additions survive process restart",
                    DiscLibrary.config().global_library.size());
        if (MODE.equals("legacy"))
            QaEvidence.record(
                    "legacy-migration",
                    !DiscLibrary.config().legacy_recovery_pending
                            && DiscLibrary.get().stream().anyMatch(d -> d.id.equals("legacy-track"))
                            && Files.exists(file.resolveSibling("mp3musicdiscs.pre-worlds.json")),
                    "Legacy ID restored in active world and source backed up",
                    DiscLibrary.get().stream().map(d -> d.id).collect(java.util.stream.Collectors.toList()));
        if (MODE.startsWith("null-")) {
            var fixture =
                    server.getLootTables()
                            .get(
                                    new ResourceLocation("cmd-deep-audit:fixed1"));
            var params =
                    new LootContext.Builder(server.overworld())
                            .withParameter(LootParameters.ORIGIN, new Vector3d(0, 64, 0));
            int amount =
                    fixture.getRandomItems(params.withOptionalRandomSeed(42L).create(LootParameterSets.CHEST)).stream()
                            .mapToInt(ItemStack::getCount)
                            .sum();
            QaEvidence.record(
                    "reload-with-" + MODE,
                    amount == 1,
                    "A malformed unrelated placement must not break all loot reloads",
                    amount);
        }
        if (MODE.startsWith("clt-")) {
            var table =
                    server.getLootTables()
                            .get(
                                    new ResourceLocation("cmd-deep-audit:fixed1"));
            var params =
                    new LootContext.Builder(server.overworld())
                            .withParameter(LootParameters.ORIGIN, new Vector3d(0, 64, 0));
            var drops = table.getRandomItems(params.withOptionalRandomSeed(42L).create(LootParameterSets.CHEST));
            int discs =
                    drops.stream()
                            .filter(s -> !fr.zazac1.mp3musicdiscs.Java8.isBlank(DiscStacks.id(s)))
                            .mapToInt(ItemStack::getCount)
                            .sum();
            int diamonds =
                    drops.stream()
                            .filter(s -> s.getItem()==Items.DIAMOND)
                            .mapToInt(ItemStack::getCount)
                            .sum();
            int expectedDiscs = MODE.equals("clt-append") ? 1 : 0;
            int expectedDiamonds = MODE.equals("clt-empty") ? 0 : 2;
            QaEvidence.record(
                    "companion-" + MODE,
                    discs == expectedDiscs && diamonds == expectedDiamonds,
                    "CLT overlay preserves append or owns replace/empty semantics",
                    fr.zazac1.mp3musicdiscs.Java8.map("discs", discs, "diamonds", diamonds));
        }
        QaEvidence.record(
                "storage-server-remains-live",
                server.isRunning(),
                "Server remains responsive",
                server.isRunning());
    }

    private void network(MinecraftServer server) throws Exception {
        if (ticks > 12000) {
            QaEvidence.record(
                    "network-timeout",
                    false,
                    "Both clients complete test flow",
                    server.getPlayerList().getPlayerCount());
            done = true;
            server.halt(false);
            return;
        }
        if (!networkReady) {
            fr.zazac1.mp3musicdiscs.Java8.writeString(QaEvidence.ROOT.resolve("network-ready.json"), "{}");
            var op = server.getPlayerList().getPlayerByName("CMD_QA_OP");
            var guest = server.getPlayerList().getPlayerByName("CMD_QA_GUEST");
            if (op == null || guest == null) return;
            server.getPlayerList().op(op.getGameProfile());
            server.getPlayerList().deop(guest.getGameProfile());
            for (int x = -4; x <= 4; x++)
                for (int z = -4; z <= 4; z++)
                    server.overworld()
                            .setBlockAndUpdate(
                                    new BlockPos(x, 64, z), Blocks.STONE.defaultBlockState());
            server.overworld()
                    .setBlockAndUpdate(new BlockPos(0, 65, 0), Blocks.JUKEBOX.defaultBlockState());
            for (var p : fr.zazac1.mp3musicdiscs.Java8.list(op, guest))
                server.getCommands()
                        .performCommand(
                                server.createCommandSourceStack().withSuppressedOutput(),
                                "gamemode creative " + p.getScoreboardName());
            for (var p : fr.zazac1.mp3musicdiscs.Java8.list(op, guest))
                server.getCommands()
                        .performCommand(
                                server.createCommandSourceStack().withSuppressedOutput(),
                                "tp " + p.getScoreboardName() + " 0.5 65 2.5");
            QaEvidence.record(
                    "actors-alive",
                    op.isAlive() && guest.isAlive(),
                    "Both QA players start alive",
                    fr.zazac1.mp3musicdiscs.Java8.list(op.getHealth(), guest.getHealth()));
            networkReady = true;
            initialNetworkDiscs = DiscLibrary.get().size();
            QaEvidence.record(
                    "two-native-clients-connected",
                    true,
                    "Two separate NeoForge clients connect over localhost",
                    server.getPlayerList().getPlayerCount());
        }
        if (stepIndex >= steps.size()) {
            done = true;
            server.halt(false);
            return;
        }
        Step step = steps.get(stepIndex);
        var player =
                server.getPlayerList()
                        .getPlayerByName(step.role.equals("op") ? "CMD_QA_OP" : "CMD_QA_GUEST");
        if (pendingStep == null) {
            if (player == null) return;
            switch (step.setup) {
                case "blank-main" -> {
                    player.setItemInHand(
                            Hand.MAIN_HAND,
                            new ItemStack(Mp3MusicDiscsMod.EMPTY_MUSIC_DISC.get()));
                    player.setItemInHand(Hand.OFF_HAND, ItemStack.EMPTY);
                }
                case "blank-off" -> {
                    player.setItemInHand(Hand.MAIN_HAND, new ItemStack(Items.STONE));
                    player.setItemInHand(
                            Hand.OFF_HAND,
                            new ItemStack(Mp3MusicDiscsMod.EMPTY_MUSIC_DISC.get()));
                }
                case "empty" -> player.setItemInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
                case "far" ->
                        server.getCommands()
                                .performCommand(
                                        server.createCommandSourceStack().withSuppressedOutput(),
                                        "tp " + player.getScoreboardName() + " 120.5 65 0.5");
                case "near" ->
                        server.getCommands()
                                .performCommand(
                                        server.createCommandSourceStack().withSuppressedOutput(),
                                        "tp " + player.getScoreboardName() + " 0.5 65 2.5");
                case "stone" ->
                        player.setItemInHand(Hand.MAIN_HAND, new ItemStack(Items.STONE));
                case "custom-main" ->
                        player.setItemInHand(
                                Hand.MAIN_HAND,
                                DiscStacks.create(DiscLibrary.find("server-track")));
                case "reset-custom" -> {
                    server.overworld()
                            .setBlockAndUpdate(
                                    new BlockPos(0, 65, 0), Blocks.AIR.defaultBlockState());
                    server.overworld()
                            .setBlockAndUpdate(
                                    new BlockPos(0, 65, 0), Blocks.JUKEBOX.defaultBlockState());
                    player.setItemInHand(
                            Hand.MAIN_HAND,
                            DiscStacks.create(DiscLibrary.find("server-track")));
                }
            }
            if (step.name.equals("two-jukeboxes"))
                server.overworld()
                        .setBlockAndUpdate(
                                new BlockPos(1, 65, 0), Blocks.JUKEBOX.defaultBlockState());
            player.containerMenu.broadcastChanges();
            pendingStep = String.valueOf(stepIndex);
            var action = new JsonObject();
            action.addProperty("revision", DiscLibrary.config().revision);
            action.addProperty("world", WorldDiscAssignments.activeWorldId());
            action.addProperty("id", pendingStep);
            action.addProperty("action", step.action);
            action.addProperty("disc", step.disc);
            action.addProperty("offhand", step.offhand);
            action.addProperty("times", step.times);
            Path path = QaEvidence.ROOT.resolve(step.role + "-action-" + pendingStep + ".json");
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            fr.zazac1.mp3musicdiscs.Java8.writeString(temp, action.toString());
            Files.move(
                    temp,
                    path,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            return;
        }
        Path response = QaEvidence.ROOT.resolve(step.role + "-response-" + pendingStep + ".json");
        if (!Files.exists(response)) return;
        var observed = new JsonParser().parse(fr.zazac1.mp3musicdiscs.Java8.readString(response)).getAsJsonObject();
        boolean ok = true;
        String expected = "Native action completes successfully";
        if (!observed.get("error").getAsString().isEmpty()) {
            ok = false;
            expected = "Action completes without a client exception";
        } else
            switch (step.name) {
                case "observer-out-of-range" -> {
                    ok = !observed.get("audio_player_active").getAsBoolean();
                    expected = "Leaving playback range stops the remote sound";
                }
                case "observer-returns" -> {
                    ok = observed.get("audio_player_active").getAsBoolean();
                    expected = "Returning listener resumes the current track";
                }
                case "world-paint-preview" -> {
                    ok =
                            observed.has("preview_has_jukebox_defaults")
                                    && observed.get("preview_has_jukebox_defaults").getAsBoolean()
                                    && observed.get("preview_has_painted_model").getAsBoolean();
                    expected =
                            "After a cold preview and server join, painter stacks use fully bound"
                                + " gameplay components";
                }
                case "operator-save" -> {
                    ok =
                            DiscLibrary.find("server-track").name.equals("Edited on server")
                                    && DiscLibrary.get().size() == initialNetworkDiscs;
                    expected = "Operator changes are committed by the dedicated server";
                }
                case "observer-catalog-refresh" -> {
                    ok = observed.get("runtime_name").getAsString().equals("Edited on server");
                    expected = "Other connected clients receive the edited catalogue";
                }
                case "guest-malicious-save", "stale-revision-save", "bad-transfer-checksum" -> {
                    ok =
                            DiscLibrary.find("server-track").name.equals("Edited on server")
                                    && DiscLibrary.get().size() == initialNetworkDiscs;
                    expected = "Unauthorized, stale and corrupt writes leave server data intact";
                }
                case "reject-invalid-audio-upload" -> {
                    ok =
                            DiscLibrary.get().size() == initialNetworkDiscs
                                    && DiscLibrary.get().stream()
                                            .noneMatch(d -> d.name.equals("invalid"));
                    expected = "Invalid remote audio is rejected before configuration replacement";
                }
                case "remote-audio-upload" -> {
                    ok =
                            DiscLibrary.get().stream()
                                    .anyMatch(d ->
                                            d.name.equals("tone")
                                                    && d.isPlayable()
                                                    && Files.isRegularFile(java.nio.file.Paths.get(d.source_mp3)));
                    expected = "Remote MP3 upload is stored and playable on the dedicated server";
                }
                case "remote-share-export" -> {
                    Path archive = QaEvidence.ROOT.resolve("operator-share.zip");
                    try (var prepared = DiscShare.read(archive)) {
                        ok = prepared.count() == DiscLibrary.get().size();
                    }
                    expected = "Operator exports the current server library and bundled audio";
                }
                case "reject-ambiguous-share" -> {
                    ok =
                            DiscLibrary.find("server-track").name.equals("Edited on server")
                                    && DiscLibrary.get().stream()
                                            .anyMatch(d -> d.name.equals("tone"));
                    expected =
                            "Ambiguous multi-world archives cannot replace server data with an"
                                    + " empty library";
                }
                case "remote-share-import" -> {
                    ok = DiscLibrary.find("server-track").name.equals("Imported share track");
                    expected = "Validated portable archive replaces the server-world configuration";
                }
                case "remote-delete" -> {
                    ok = DiscLibrary.get().stream().noneMatch(d -> d.name.equals("tone"));
                    expected = "Remote deletion commits without deleting audio needed by backups";
                }
                case "remote-recover" -> {
                    ok =
                            DiscLibrary.get().stream()
                                            .anyMatch(d ->
                                                    d.name.equals("tone")
                                                            && Files.isRegularFile(
                                                                    java.nio.file.Paths.get(d.source_mp3)))
                                    && DiscLibrary.find("server-track")
                                            .name
                                            .equals("Imported share track");
                    expected =
                            "Recover missing discs preserves current edits and restores playable"
                                    + " audio";
                }
                case "guest-command" -> {
                    ok = !observed.get("screen").getAsString().equals("MusicDiscsScreen");
                    expected = "A non-operator cannot open the server editor";
                }
                case "operator-command" -> {
                    QaEvidence.record(
                            "operator-command-opens",
                            observed.get("screen").getAsString().equals("MusicDiscsScreen"),
                            "Operator command opens editor",
                            observed);
                    ok =
                            observed.has("target")
                                    && observed.get("target")
                                            .getAsString()
                                            .equals(WorldDiscAssignments.activeWorldId());
                    expected =
                            "Remote editor targets the server world, not the client's global"
                                    + " library";
                    QaEvidence.record(
                            "remote-loot-editor-enabled",
                            observed.has("loot_allowed")
                                    && observed.get("loot_allowed").getAsBoolean(),
                            "Operator can configure server loot",
                            observed);
                }
                case "remote-disc-selector" -> {
                    ok =
                            observed.has("selector_ids")
                                    && java.util.stream.StreamSupport.stream(observed.getAsJsonArray("selector_ids").spliterator(),false)
                                            .anyMatch(v -> v.getAsString().equals("server-track"));
                    expected = "Blank-disc selector lists the server's active tracks";
                }
                case "reject-client-only-id",
                        "reject-global-id",
                        "reject-other-world-id",
                        "reject-unknown-id",
                        "reject-unready-audio" -> {
                    ok = player.getMainHandItem().getItem()==Mp3MusicDiscsMod.EMPTY_MUSIC_DISC.get();
                    expected = "Invalid or unavailable track preserves the held blank";
                }
                case "reject-empty-hand" -> {
                    ok = player.getMainHandItem().isEmpty();
                    expected = "Packet cannot create a disc from an empty hand";
                }
                case "reject-wrong-item" -> {
                    ok = player.getMainHandItem().getItem()==Items.STONE;
                    expected = "Packet cannot replace an unrelated held item";
                }
                case "main-hand-selection", "selection-spam" -> {
                    ok =
                            DiscStacks.id(player.getMainHandItem()).equals("server-track")
                                    && player.getMainHandItem().getCount() == 1;
                    expected = "Valid selection creates exactly one server-authoritative disc";
                }
                case "off-hand-selection" -> {
                    ok =
                            DiscStacks.id(player.getOffhandItem()).equals("server-track")
                                    && player.getMainHandItem().getItem()==Items.STONE;
                    expected = "Only the requested offhand blank is replaced";
                }
                case "remote-disc-name" -> {
                    ok = observed.get("main_name").getAsString().equals("QA server track");
                    expected = "Server disc name is visible on a client without local metadata";
                }
                case "native-jukebox-insert" -> {
                    QaEvidence.record(
                            "native-positional-mono-decoder",
                            observed.get("decoded_channels").getAsInt() == 1
                                    && observed.get("decoded_pcm_bytes").getAsInt() > 0,
                            "Stereo MP3 decodes to native positional mono PCM",
                            observed.get("decoded_channels"));
                    boolean inserted =
                            server.overworld()
                                    .getBlockState(new BlockPos(0, 65, 0))
                                    .getValue(
                                            net.minecraft.block.JukeboxBlock
                                                    .HAS_RECORD);
                    QaEvidence.record(
                            "jukebox-server-insertion",
                            inserted,
                            "Native item use inserts the disc into server jukebox",
                            inserted);
                    ok = observed.get("audio_player_active").getAsBoolean();
                    expected = "Interacting client starts its cached MP3";
                }
                case "observer-hears-jukebox" -> {
                    ok = observed.get("audio_player_active").getAsBoolean();
                    expected =
                            "A second nearby client with the same audio cache hears the custom"
                                    + " disc";
                }
                case "jukebox-end-of-track" -> {
                    var box =
                            (net.minecraft.tileentity.JukeboxTileEntity)
                                    server.overworld().getBlockEntity(new BlockPos(0, 65, 0));
                    boolean playing = ((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$isPlaying();
                    observed.addProperty("server_song_playing", playing);
                    observed.addProperty(
                            "server_song_ticks", (((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$ticks()-((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$start()));
                    ok = !playing && !observed.get("audio_player_active").getAsBoolean();
                    expected =
                            "After the 25-second source ends, native jukebox playback also"
                                    + " finishes";
                }
                case "two-jukeboxes" -> {
                    ok = observed.get("audio_playback_threads").getAsInt() >= 2;
                    expected = "Two inserted local jukeboxes can play concurrently";
                }
                case "native-jukebox-stop" -> {
                    ok = observed.get("audio_playback_threads").getAsInt() == 1;
                    expected =
                            "Removing one disc stops that source and leaves the other jukebox"
                                    + " playing";
                }
            }
        if (player != null) {
            observed.addProperty("server_alive", player.isAlive());
            observed.addProperty("server_position", player.position().toString());
            observed.addProperty("server_main", DiscStacks.id(player.getMainHandItem()));
            observed.addProperty("server_off", DiscStacks.id(player.getOffhandItem()));
        }
        QaEvidence.record(step.name, ok, expected, observed);
        stepIndex++;
        pendingStep = null;
    }

    private void storageBounds(MinecraftServer server) throws Exception {
        DiscLibrary.change(config -> {
            config.global_library.clear();
            config.global_library.add(new DiscDefinition());
        });
        Path file = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("mp3musicdiscs.json");
        byte[] original = Files.readAllBytes(file);
        long revision = DiscLibrary.config().revision;
        var disc = DiscLibrary.config().global_library.get(0);
        disc.description = fr.zazac1.mp3musicdiscs.Java8.repeat("x",DiscStorage.MAX_BYTES + 1);
        boolean saved = DiscLibrary.save();
        disc.description = "";
        QaEvidence.record(
                "oversized-save-rejected",
                !saved,
                "Oversized drafts fail without throwing or committing",
                saved);
        QaEvidence.record(
                "oversized-save-preserves-bytes",
                java.util.Arrays.equals(original, Files.readAllBytes(file)),
                "Previous valid configuration is unchanged",
                Files.size(file));
        QaEvidence.record(
                "oversized-save-preserves-revision",
                DiscLibrary.config().revision == revision,
                "Failed save restores its revision",
                DiscLibrary.config().revision);
        QaEvidence.record(
                "oversized-save-server-live",
                server.isRunning(),
                "Server remains responsive",
                server.isRunning());
    }

    private void codec(MinecraftServer server) {
        for (String id :
                fr.zazac1.mp3musicdiscs.Java8.list("", fr.zazac1.mp3musicdiscs.Java8.repeat("a",64), fr.zazac1.mp3musicdiscs.Java8.repeat("é",64), fr.zazac1.mp3musicdiscs.Java8.repeat("日",64), fr.zazac1.mp3musicdiscs.Java8.repeat("🙂",32))) {
            var buffer =
                    new net.minecraft.network.PacketBuffer(
                            io.netty.buffer.Unpooled.buffer());
            try {
                var original = new DiscSelectionPayload(id, true);
                DiscSelectionPayload.CODEC.encode(buffer, original);
                var decoded = DiscSelectionPayload.CODEC.decode(buffer);
                QaEvidence.record(
                        "codec-roundtrip-"
                                + id.length()
                                + "-"
                                + id.codePoints().findFirst().orElse(0),
                        original.equals(decoded),
                        "Bounded Unicode ID and hand round-trip",
                        decoded.discId().length());
            } finally {
                buffer.release();
            }
        }
        for (String mode : fr.zazac1.mp3musicdiscs.Java8.list("encode-overlong", "decode-overlong", "truncated-flag")) {
            var buffer =
                    new net.minecraft.network.PacketBuffer(
                            io.netty.buffer.Unpooled.buffer());
            boolean rejected = false;
            String observed = "Accepted";
            try {
                if (mode.equals("encode-overlong"))
                    DiscSelectionPayload.CODEC.encode(
                            buffer, new DiscSelectionPayload(fr.zazac1.mp3musicdiscs.Java8.repeat("x",65), false));
                else {
                    buffer.writeUtf(mode.equals("decode-overlong") ? fr.zazac1.mp3musicdiscs.Java8.repeat("x",65) : "valid");
                    if (mode.equals("decode-overlong")) buffer.writeBoolean(false);
                    DiscSelectionPayload.CODEC.decode(buffer);
                }
            } catch (Exception e) {
                rejected = true;
                observed = e.getClass().getSimpleName();
            } finally {
                buffer.release();
            }
            QaEvidence.record("codec-" + mode, rejected, "Malformed packet is rejected", observed);
        }
    }

    private void audio(MinecraftServer server) throws Exception {
        if (audioCases == null) {
            Path source = java.nio.file.Paths.get(System.getProperty("cmd.qa.tone"));
            Path folder = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("inputs");
            Files.createDirectories(folder);
            Path unicode = folder.resolve("Été_日本語 music.mp3");
            Files.copy(source, unicode, StandardCopyOption.REPLACE_EXISTING);
            Path invalid = folder.resolve("invalid.mp3");
            fr.zazac1.mp3musicdiscs.Java8.writeString(invalid, "This is not an MP3 file.");
            audioCases = new ArrayList<>();
            for (String name : fr.zazac1.mp3musicdiscs.Java8.list("valid", "parallel", "missing", "invalid")) {
                var d = new DiscDefinition();
                d.id = "audio-" + name;
                audioCases.add(d);
                DiscLibrary.config().global_library.add(d);
            }
            AudioConversion.importAndConvert(audioCases.get(0), unicode);
            AudioConversion.importAndConvert(audioCases.get(1), unicode);
            AudioConversion.importAndConvert(audioCases.get(2), folder.resolve("missing.mp3"));
            AudioConversion.importAndConvert(audioCases.get(3), invalid);
            return;
        }
        if (audioCases.stream().anyMatch(d -> d.audio_status.equals("converting"))) {
            if (ticks > 1400) throw new AssertionError("Audio worker timeout");
            return;
        }
        String expected = MODE.equals("audio-encoder") ? "ready" : "mp3_fallback";
        for (int index = 0; index < 2; index++) {
            var disc = audioCases.get(index);
            boolean copied =
                    java.util.Arrays.equals(
                            Files.readAllBytes(java.nio.file.Paths.get(disc.source_mp3)),
                            Files.readAllBytes(java.nio.file.Paths.get(System.getProperty("cmd.qa.tone"))));
            QaEvidence.record(
                    "audio-" + (index == 0 ? "unicode-path" : "parallel-import"),
                    disc.audio_status.equals(expected) && copied,
                    "Copied source preserved; status " + expected,
                    fr.zazac1.mp3musicdiscs.Java8.map(
                            "status",
                            disc.audio_status,
                            "source_intact",
                            copied,
                            "ogg_exists",
                            Files.isRegularFile(java.nio.file.Paths.get(disc.audio_ogg))));
        }
        QaEvidence.record(
                "audio-missing-source",
                audioCases.get(2).audio_status.equals("import_failed"),
                "Missing input reports import_failed",
                audioCases.get(2).audio_status);
        QaEvidence.record(
                "audio-invalid-source",
                fr.zazac1.mp3musicdiscs.Java8.set("import_failed", "conversion_failed")
                        .contains(audioCases.get(3).audio_status),
                "An undecodable source is reported as invalid, not playable fallback",
                audioCases.get(3).audio_status);
        try (var input = Files.newInputStream(java.nio.file.Paths.get(audioCases.get(0).source_mp3))) {
            final int[] samples = {0};
            var device =
                    new javazoom.jl.player.AudioDevice() {
                        public void open(javazoom.jl.decoder.Decoder decoder) {}

                        public boolean isOpen() {
                            return true;
                        }

                        public void write(short[] data, int offset, int length) {
                            samples[0] += length;
                        }

                        public void close() {}

                        public void flush() {}

                        public int getPosition() {
                            return 0;
                        }
                    };
            var player = new javazoom.jl.player.Player(input, device);
            player.play();
            player.close();
            QaEvidence.record(
                    "embedded-mp3-decoder",
                    samples[0] > 0,
                    "Bundled decoder decodes the entire test MP3 without an audio device",
                    samples[0]);
        }
        done = true;
        server.halt(false);
    }
}
