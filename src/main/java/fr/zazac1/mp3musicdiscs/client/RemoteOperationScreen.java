package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;

/** A server save is complete only after its result and authoritative catalogue arrive. */
final class RemoteOperationScreen extends MusicScreen {
    private final ClientMusicNetwork.Pending operation;
    private Button back;

    RemoteOperationScreen(ClientMusicNetwork.Pending operation) {
        super("remote.wait");
        this.operation = operation;
    }

    protected void init() {
        back = button("back", width / 2 - 100, height - 28, 200, this::onClose);
    }

    public void tick() {
        back.active = operation.answered && !operation.success;
    }

    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        heading(g);
        String message =
                operation.answered && !operation.success
                        ? text("remote.error." + operation.code).getString()
                        : text(
                                        "remote.progress",
                                        operation.total == 0
                                                ? 0
                                                : Math.min(
                                                        100,
                                                        operation.sent * 100L / operation.total))
                                .getString();
        int y = height / 2 - 20;
        for (var line :
                font.split(
                        net.minecraft.network.chat.Component.literal(message),
                        Math.min(360, width - 32))) {
            g.drawCenteredString(
                    font,
                    line,
                    width / 2,
                    y,
                    operation.answered && !operation.success
                            ? MusicScreenStyle.DANGER
                            : MusicScreenStyle.INK);
            y += 12;
        }
    }

    public void onClose() {
        if (operation.answered && !operation.success) ClientMusicNetwork.back(operation);
    }
}
