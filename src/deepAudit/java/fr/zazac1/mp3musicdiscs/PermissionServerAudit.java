package fr.zazac1.mp3musicdiscs;

import com.google.gson.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Finite, isolated two-client tests of the shipped permission implementation. */
public final class PermissionServerAudit {
    public static volatile boolean completed;
    private static boolean seeded, ready, restarted;
    private static int index, ticks;
    private static String pending;
    private static int uploadedCount;
    private static final String[][] STEPS = {
        {"initial-deny", "guest", "command", ""},
        {"initial-forged-save", "guest", "forged-save", ""},
        {"grant", "op", "permission-command", "custommusicdisc permissions grant CMD_QA_GUEST"},
        {"delegated-editor", "guest", "command", ""},
        {"delegated-edit-existing", "guest", "edit-save", ""},
        {"delegated-upload", "guest", "upload-audio", ""},
        {"delegate-cannot-grant", "guest", "permission-command", "custommusicdisc permissions grant CMD_QA_OP"},
        {"partial-upload", "guest", "permission-stage", ""},
        {"editor-before-revoke", "guest", "command", ""},
        {"revoke", "op", "permission-command", "custommusicdisc permissions revoke CMD_QA_GUEST"},
        {"revoked-editor-closed", "guest", "permission-state", ""},
        {"revoked-upload-rejected", "guest", "permission-rest", ""},
        {"revoked-save-rejected", "guest", "forged-save", ""},
        {"regrant", "op", "permission-command", "custommusicdisc permissions grant CMD_QA_GUEST"},
        {"regranted-editor", "guest", "command", ""},
        {"modal-before-revoke", "guest", "permission-modal", ""},
        {"modal-revoke", "op", "permission-command", "custommusicdisc permissions revoke CMD_QA_GUEST"},
        {"revoked-modal-closed", "guest", "permission-state", ""},
        {"final-regrant", "op", "permission-command", "custommusicdisc permissions grant CMD_QA_GUEST"},
        {"async-preview", "guest", "permission-async-preview", ""},
        {"async-revoke", "op", "permission-command", "custommusicdisc permissions revoke CMD_QA_GUEST"},
        {"revoked-async-callback", "guest", "permission-async-release", ""},
        {"async-regrant", "op", "permission-command", "custommusicdisc permissions grant CMD_QA_GUEST"},
        {"list", "op", "permission-command", "custommusicdisc permissions list"},
        {"finish-guest", "guest", "finish", ""},
        {"finish-op", "op", "finish", ""}
    };

    private static int command(MinecraftServer server, String value) throws Exception {
        int[] result = {0};
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput().withCallback((success, valueResult) -> result[0] = success ? valueResult : 0), value);
        return result[0];
    }

    public static void tick(MinecraftServer server) throws Exception {
        if (++ticks > 12000) throw new AssertionError("Permission network scenario timed out at " + index);
        if (!seeded) {
            final DiscDefinition disc = new DiscDefinition();
            disc.id = "server-track";
            disc.name = "QA server track";
            disc.source_mp3 = System.getProperty("cmd.qa.tone");
            disc.audio_status = "mp3_fallback";
            AudioConversion.AudioInfo info = AudioConversion.inspect(Paths.get(disc.source_mp3));
            disc.audio_hash = info.hash();
            disc.audio_size = info.size();
            disc.duration_seconds = info.seconds();
            DiscLibrary.change(config -> {
                config.library(WorldDiscAssignments.activeWorldId(), "QA world").clear();
                config.library(WorldDiscAssignments.activeWorldId(), "QA world").add(disc);
            });
            Files.write(QaEvidence.ROOT.resolve("network-ready.json"), "{}".getBytes(StandardCharsets.UTF_8));
            seeded = true;
        }
        ServerPlayer op = server.getPlayerList().getPlayerByName("CMD_QA_OP");
        ServerPlayer guest = server.getPlayerList().getPlayerByName("CMD_QA_GUEST");
        if (!ready) {
            if (op == null || guest == null || !MusicServerNetwork.supported(op) || !MusicServerNetwork.supported(guest)) return;
            if (server.isDedicatedServer()) {
                if (!op.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) command(server, "op CMD_QA_OP");
            } else {
                QaEvidence.record("integrated-owner-without-cheats", DiscEditorPermissions.isAdministrator(op) && !op.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) && !server.getWorldData().isAllowCommands(), "Actual solo owner can delegate with cheats disabled", op.permissions().toString());
            }
            if (guest.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) command(server, "deop CMD_QA_GUEST");
            DiscEditorPermissions.current(server).revoke(guest.getUUID());
            MusicServerNetwork.permissionsChanged(guest);
            if (!op.isCreative()) command(server, "gamemode creative CMD_QA_OP");
            if (!guest.isCreative()) command(server, "gamemode creative CMD_QA_GUEST");
            QaEvidence.record("two-modded-clients", true, "Two actual clients advertise both music channels", server.getPlayerList().getPlayerCount());
            ready = true;
        }
        if (index >= STEPS.length) { completed = true; if (server.isDedicatedServer()) server.halt(false); return; }
        String[] step = STEPS[index];
        ServerPlayer actor = step[1].equals("op") ? op : guest;
        if (pending == null) {
            if (actor == null) return;
            pending = String.valueOf(index);
            JsonObject action = new JsonObject();
            action.addProperty("id", pending);
            action.addProperty("action", step[2]);
            action.addProperty("disc", step[3]);
            action.addProperty("times", step[2].equals("upload-audio") ? 120 : 45);
            action.addProperty("world", WorldDiscAssignments.activeWorldId());
            action.addProperty("revision", DiscLibrary.config().revision);
            Path file = QaEvidence.ROOT.resolve(step[1] + "-action-" + pending + ".json");
            Files.write(file, action.toString().getBytes(StandardCharsets.UTF_8));
            return;
        }
        Path response = QaEvidence.ROOT.resolve(step[1] + "-response-" + pending + ".json");
        if (!Files.isRegularFile(response)) return;
        JsonObject observed = new JsonParser().parse(new String(Files.readAllBytes(response), StandardCharsets.UTF_8)).getAsJsonObject();
        boolean ok = observed.get("error").getAsString().isEmpty();
        boolean canEdit = guest != null && MusicServerNetwork.canManage(guest);
        boolean nativeOperator = guest != null && guest.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        observed.addProperty("guest_can_edit", canEdit);
        observed.addProperty("guest_vanilla_operator", nativeOperator);
        observed.addProperty("server_disc_count", DiscLibrary.get().size());
        String name = DiscLibrary.find("server-track").name;
        switch (step[0]) {
            case "initial-deny": ok &= !canEdit && !observed.get("editor_access").getAsBoolean() && !observed.get("screen").getAsString().equals("MusicDiscsScreen"); break;
            case "initial-forged-save": ok &= name.equals("QA server track"); break;
            case "grant": case "regrant": case "final-regrant": case "async-regrant": ok &= canEdit && !nativeOperator && DiscEditorPermissions.current(server).contains(guest.getUUID()); break;
            case "delegated-editor": case "editor-before-revoke": case "regranted-editor":
                ok &= canEdit && !nativeOperator && observed.get("screen").getAsString().equals("MusicDiscsScreen") && observed.get("loot_allowed").getAsBoolean() && observed.get("target").getAsString().equals(WorldDiscAssignments.activeWorldId()); break;
            case "delegated-edit-existing": ok &= name.equals("Edited on server") && !nativeOperator; break;
            case "delegated-upload":
                ok &= DiscLibrary.get().size() == 2;
                for (DiscDefinition d : DiscLibrary.get()) if (!d.id.equals("server-track")) ok &= d.isPlayable() && Files.isRegularFile(Paths.get(d.source_mp3));
                uploadedCount = DiscLibrary.get().size(); break;
            case "delegate-cannot-grant": ok &= !DiscEditorPermissions.current(server).contains(op.getUUID()) && !nativeOperator; break;
            case "partial-upload": ok &= incoming(guest) != null && DiscLibrary.get().size() == uploadedCount; break;
            case "revoke": case "modal-revoke": case "async-revoke": ok &= !canEdit && !DiscEditorPermissions.current(server).contains(guest.getUUID()) && incoming(guest) == null; break;
            case "async-preview": ok &= observed.get("screen").getAsString().equals("DiscSharingScreen"); break;
            case "modal-before-revoke": ok &= observed.get("screen").getAsString().equals("MusicConfirmationScreen"); break;
            case "revoked-editor-closed": case "revoked-modal-closed": case "revoked-async-callback": ok &= !observed.get("editor_access").getAsBoolean() && !observed.get("editor_editing").getAsBoolean() && observed.get("screen").getAsString().equals("world"); break;
            case "revoked-upload-rejected": ok &= DiscLibrary.get().size() == uploadedCount && incoming(guest) == null; break;
            case "revoked-save-rejected": ok &= name.equals("Edited on server") && DiscLibrary.get().size() == uploadedCount; break;
            case "list": ok &= DiscEditorPermissions.creators(server).size() == 1; break;
            default: break;
        }
        QaEvidence.record("permissions-" + step[0], ok, "World library grant/revoke works without vanilla operator escalation", observed);
        pending = null;
        index++;
    }

    private static Object incoming(ServerPlayer player) throws Exception {
        java.lang.reflect.Field field = MusicServerNetwork.class.getDeclaredField("PEERS");
        field.setAccessible(true);
        Object peer = ((Map<?, ?>) field.get(null)).get(player.getUUID());
        return peer == null ? null : QaEvidence.field(peer, "incoming");
    }

    public static void restart(MinecraftServer server) throws Exception {
        if (restarted) return;
        restarted = true;
        UUID guest = UUID.nameUUIDFromBytes("OfflinePlayer:CMD_QA_GUEST".getBytes(StandardCharsets.UTF_8));
        QaEvidence.record("grant-survives-server-restart", DiscEditorPermissions.current(server).contains(guest), "UUID grant reloads from the actual world save", DiscEditorPermissions.creators(server));
        int result = command(server, "custommusicdisc permissions revoke CMD_QA_GUEST");
        QaEvidence.record("offline-revoke", result == 1 && !DiscEditorPermissions.current(server).contains(guest), "Offline guest can be revoked by saved name", result);
        java.lang.reflect.Field field = DiscCreationPermissionStore.class.getDeclaredField("file");
        field.setAccessible(true);
        Path file = (Path) field.get(DiscEditorPermissions.current(server));
        QaEvidence.record("offline-revoke-durable", !DiscCreationPermissionStore.load(file).contains(guest), "Reloading the file does not restore the revoked UUID", file.toString());
        server.halt(false);
    }
    private PermissionServerAudit() {}
}
