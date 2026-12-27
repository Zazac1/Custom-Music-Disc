package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import java.nio.file.*;

public final class GuideAudit implements ClientModInitializer {
    private int stage, ticks, delay;
    private String before;
    private volatile boolean captured = true;

    public void onInitializeClient() {
        if (System.getProperty("cmd.qa.mode", "").equals("guide"))
            ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private static void check(String id, boolean condition, Object observed) {
        QaEvidence.record(id, condition, id, observed);
        if (!condition) throw new AssertionError(id + " " + observed);
    }

    private void capture(Minecraft client, String name) throws Exception {
        Path directory = client.gameDirectory.toPath().resolve("screenshots");
        Files.createDirectories(directory);
        captured = false;
        Screenshot.grab(client.gameDirectory, name + ".png", client.gameRenderer.mainRenderTarget(), 1, message -> {
            try {
                Files.copy(directory.resolve(name + ".png"), QaEvidence.ROOT.resolve(name + ".png"),
                        StandardCopyOption.REPLACE_EXISTING);
                captured = true;
            } catch (Exception failure) { failure.printStackTrace(); }
        });
    }

    private void tick(Minecraft client) {
        if (stage < 0) return;
        try {
            if (++ticks > 2600) throw new AssertionError("guide timeout, stage " + stage);
            if (!captured || client.gui.overlay() != null || --delay > 0) return;
            var screen = client.gui.screen();
            if (screen == null) return;
            delay = 8;
            if (stage == 0) {
                if (Boolean.getBoolean("cmd.qa.update")) {
                    if (!(screen instanceof PackListScreen) || screen.children().size() < 3) return;
                    var state = GuideLauncher.state();
                    var installed = MusicProtocol.JSON.toJson(DiscLibrary.config());
                    check("updated-and-second", state.step() == 8 && state.scan(true).size() == 2, state.scan(true).size());
                    capture(client, "updated");
                    press(screen, "pack.decline");
                    press(screen, "guide.later");
                    check("deferred-only", state.scan(true).size() == 1, state.scan(true).size());
                    check("manual-list", state.scan(false).size() == 2, state.scan(false).size());
                    check("choices-preserve-discs", installed.equals(MusicProtocol.JSON.toJson(DiscLibrary.config())), installed.length());
                    stage = 20;
                    return;
                }
                if (Boolean.getBoolean("cmd.qa.restart")) {
                    if (ticks < 150 || !(screen instanceof TitleScreen)) return;
                    var state = GuideLauncher.state();
                    check("restart", state.step() == 8 && state.scan(true).isEmpty(), state.step());
                    var collection = DiscLibrary.config().global_library;
                    check("persistence", collection.size() == 2, collection.size());
                    for (var disc : collection)
                        check("verified-" + disc.id, disc.isPlayable() && MusicProtocol.digest(Path.of(disc.source_mp3))
                                .equals(disc.audio_hash), disc.audio_hash);
                    check("finished", true, stage);
                    stage = -1;
                    client.stop();
                    return;
                }
                if (!(screen instanceof GuideLauncher)) return;
                before = MusicProtocol.JSON.toJson(DiscLibrary.config());
                check("welcome", true, screen.getTitle().getString());
                capture(client, "welcome");
                press(screen, "guide.start");
            } else if (stage <= 8) {
                check("tutorial-" + stage, screen instanceof TutorialScreen && screen.children().size() == 3
                        && GuideLauncher.state().step() == stage - 1, screen.getNarrationMessage().getString());
                capture(client, "guide-" + stage);
                for (int[] size : new int[][]{{320,240},{640,360},{480,300}}) {
                    screen.resize(size[0], size[1]);
                    var target = (AbstractWidget) QaEvidence.field(screen, "focus");
                    int y = (int) QaEvidence.field(screen, "top");
                    int h = (int) QaEvidence.field(screen, "boxHeight");
                    check("bounds-" + stage + "-" + size[0], y >= 0 && y + h <= size[1]
                            && (target.getY() + target.getHeight() < y || y + h < target.getY()),
                            target.getY() + "/" + y + "/" + h);
                }
                client.resizeGui();
                if (stage == 3) {
                    press(screen, "guide.prev");
                    check("previous", GuideLauncher.state().step() == 1, GuideLauncher.state().step());
                    press(screen, "guide.next");
                }
                press(screen, stage == 8 ? "guide.finish" : "guide.next");
            } else if (stage == 9) {
                if (!(screen instanceof PackListScreen) || screen.children().size() < 3) return;
                check("no-tutorial-write", before.equals(MusicProtocol.JSON.toJson(DiscLibrary.config())), before.length());
                check("completed", GuideLauncher.state().step() == 8, GuideLauncher.state().step());
                capture(client, "packs");
                press(screen, "pack.preview");
            } else if (stage == 10) {
                if (!(screen instanceof DiscSharingScreen) || QaEvidence.field(screen, "prepared") == null) return;
                check("no-silent-import", before.equals(MusicProtocol.JSON.toJson(DiscLibrary.config())), before.length());
                capture(client, "preview");
                press(screen, "share.merge");
            } else if (stage == 11) {
                if (QaEvidence.field(screen, "progress") != null) return;
                var discs = DiscLibrary.config().global_library;
                check("installed", discs.size() == 2, discs.size());
                for (var disc : discs)
                    check("playable-" + disc.id, disc.isPlayable() && AudioConversion.inspect(Path.of(disc.source_mp3))
                            .hash().equals(disc.audio_hash), disc.audio_hash);
                check("fingerprint", GuideLauncher.state().scan(true).isEmpty(), "no prompts");
                screen.onClose();
                client.gui.screen().onClose();
                client.gui.setScreen(MusicDiscsScreen.fromModMenu(client.gui.screen()));
            } else if (stage == 12) {
                capture(client, "home");
                press(screen, "literalQuestion");
            } else if (stage == 13) {
                check("help", screen instanceof GuideScreen, screen.getClass().getName());
                capture(client, "help");
                for (String key : new String[]{"loot", "sharing", "server", "trouble"}) {
                    press(screen, "guide." + key);
                    String message = screen.getNarrationMessage().getString();
                    check("topic-" + key, message.length() > 60 && !message.contains("mp3musicdiscs.guide."), message);
                    screen.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 27, 0, false));
                }
                press(screen, "guide.discord");
                check("discord-confirm", client.gui.screen() instanceof ConfirmLinkScreen, GuideScreen.DISCORD.toString());
                client.gui.setScreen(screen);
                press(screen, "guide.replay");
                check("replay", client.gui.screen() instanceof TutorialScreen, GuideLauncher.state().step());
                var replay = client.gui.screen();
                replay.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_TAB, 9, 0, false));
                check("keyboard-tab", replay.getFocused() instanceof Button, String.valueOf(replay.getFocused()));
                replay.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 27, 0, false));
                check("escape", client.gui.screen() == screen, client.gui.screen().getClass().getName());
                GuideLauncher.remember(8);
                client.gui.setScreen(new DiscSharingScreen(screen));
            } else if (stage == 14) {
                press(screen, "share.pack");
            } else if (stage == 15) {
                check("selection", screen instanceof ShareSelectionScreen, screen.getClass().getName());
                capture(client, "selection");
                press(screen, "share.none");
                press(screen, "share.whole");
            } else {
                Path pack = QaEvidence.ROOT.resolve("candidate.zip");
                var output = DiscShare.oneLibrary(DiscLibrary.config().global_library);
                for (var disc : output.global_library)
                    disc.source_mp3 = System.getProperty(disc.source_mp3.endsWith(".ogg") ? "cmd.qa.ogg" : "cmd.qa.mp3");
                DiscShare.exportTo(output, pack);
                try (var verification = DiscShare.read(pack)) {
                    check("portable", verification.count() == 2 && verification.audio().size() == 2
                            && verification.config().global_library.stream().allMatch(d -> d.source_mp3.startsWith("audio/")),
                            verification.digest());
                }
                check("finished", true, stage);
                stage = -1;
                client.stop();
                return;
            }
            stage++;
        } catch (Throwable failure) {
            QaEvidence.record("guide-failure", false, "Guide renders and works", failure.toString());
            failure.printStackTrace();
            stage = -1;
            client.stop();
        }
    }

    private static void press(net.minecraft.client.gui.screens.Screen screen, String key) {
        var button =
                screen.children().stream()
                        .filter(Button.class::isInstance)
                        .map(Button.class::cast)
                        .filter(b ->
                                b.getMessage()
                                        .getString()
                                        .equals(key.equals("literalQuestion") ? "?" : MusicScreen.text(key).getString()))
                        .findFirst()
                        .orElseThrow();
        button.onPress(
                new net.minecraft.client.input.InputWithModifiers() {
                    public int input() {
                        return 0;
                    }

                    public int modifiers() {
                        return 0;
                    }
                });
    }
}
