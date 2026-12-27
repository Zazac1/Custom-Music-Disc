package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.JsonObject;
import fr.zazac1.mp3musicdiscs.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import java.nio.file.*;
import java.util.*;

/** QA-only adversarial client, including an upload interrupted by server revocation. */
public final class PermissionClientAudit {
    private static MusicProtocol.Outbound staged;
    private static java.util.concurrent.CountDownLatch background;
    public static boolean act(Minecraft client, JsonObject action) throws Exception {
        String type = action.get("action").getAsString();
        if (!type.startsWith("permission-")) return false;
        if (type.equals("permission-command")) client.getConnection().sendCommand(action.get("disc").getAsString());
        else if (type.equals("permission-modal")) client.gui.setScreen(MusicConfirmationScreen.unsaved(client.gui.screen(), () -> {}, () -> {}));
        else if (type.equals("permission-async-preview")) {
            background = new java.util.concurrent.CountDownLatch(1);
            final DiscSharingScreen sharing = new DiscSharingScreen(ClientMusicNetwork.editor(client.gui.screen()));
            client.gui.setScreen(sharing);
            java.lang.reflect.Method method = DiscSharingScreen.class.getDeclaredMethod("work", fr.zazac1.mp3musicdiscs.DiscShare.Progress.class, java.util.concurrent.Callable.class, java.util.function.Consumer.class);
            method.setAccessible(true);
            method.invoke(sharing, new fr.zazac1.mp3musicdiscs.DiscShare.Progress(), (java.util.concurrent.Callable<Object>) () -> {
                if (!background.await(60, java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("Async QA release timed out");
                return null;
            }, (java.util.function.Consumer<Object>) ignored -> client.gui.setScreen(MusicConfirmationScreen.unsaved(sharing, () -> {}, () -> {})));
        } else if (type.equals("permission-async-release")) {
            if (background == null) throw new AssertionError("No background operation staged");
            background.countDown();
        }
        else if (type.equals("permission-stage")) {
            Path file = QaEvidence.ROOT.resolve("staged-upload.mp3");
            byte[] original = Files.readAllBytes(Paths.get(System.getProperty("cmd.qa.tone")));
            Files.write(file, Arrays.copyOf(original, Math.max(original.length, 256 * 1024)));
            String id = UUID.randomUUID().toString();
            String request = UUID.randomUUID().toString();
            String hash = MusicProtocol.digest(file);
            ClientPlayNetworking.send(MusicProtocol.message("import", "request", request, "id", id,
                    "name", "Interrupted delegated upload", "hash", hash, "size", Files.size(file),
                    "revision", action.get("revision").getAsLong()));
            staged = new MusicProtocol.Outbound("upload", request, id, hash, file);
            ClientPlayNetworking.send(staged.next());
        } else if (type.equals("permission-rest")) {
            if (staged == null) throw new AssertionError("No staged upload");
            for (MusicProtocol.Chunk chunk; (chunk = staged.next()) != null;) ClientPlayNetworking.send(chunk);
            staged.close(); staged = null;
        } else if (!type.equals("permission-state")) throw new IllegalArgumentException(type);
        return true;
    }
    private PermissionClientAudit() {}
}
