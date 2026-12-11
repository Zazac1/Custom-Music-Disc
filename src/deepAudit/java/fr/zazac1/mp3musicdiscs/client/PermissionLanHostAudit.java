package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.QaEvidence;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Opens only the copied QA world, then publishes an isolated LAN session without cheats. */
public final class PermissionLanHostAudit {
    private static boolean opening, published;
    private static int settle;
    public static boolean ready(Minecraft client) throws Exception {
        if (!opening) {
            if (client.gui.screen() == null || client.gui.overlay() != null || ++settle < 45) return false;
            Path file = client.gameDirectory.toPath().resolve("saves/permissions-world/level.dat");
            var root = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            var data = root.getCompoundOrEmpty("Data");
            data.putBoolean("allowCommands", false);
            data.putByte("Difficulty", (byte) 0);
            data.putInt("GameType", 1);
            var player = data.getCompoundOrEmpty("Player");
            if (!player.isEmpty()) {
                player.putFloat("Health", 20f);
                player.putInt("playerGameType", 1);
                data.put("Player", player);
            }
            root.put("Data", data);
            net.minecraft.nbt.NbtIo.writeCompressed(root, file);
            client.createWorldOpenFlows().openWorld("permissions-world", () -> { throw new AssertionError("QA world cancelled"); });
            opening = true;
            return false;
        }
        if (client.player == null || client.getSingleplayerServer() == null || client.gui.overlay() != null) return false;
        if (!published) {
            var server = client.getSingleplayerServer();
            int port = Integer.getInteger("cmd.qa.lan.port");
            // These are synthetic accounts in an explicitly disposable QA world only.
            server.setUsesAuthentication(false);
            if (!server.publishServer(MinecraftServer.MultiplayerScope.LAN, false, port)) throw new AssertionError("LAN publish failed");
            Files.write(QaEvidence.ROOT.resolve("lan-ready.json"), ("{\"port\":" + port + "}").getBytes(StandardCharsets.UTF_8));
            published = true;
        }
        return true;
    }
    private PermissionLanHostAudit() {}
}
