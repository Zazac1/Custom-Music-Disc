package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;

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
        boolean cancel = ClientMusicNetwork.canCancel(operation);
        back.active = cancel || operation.answered && !operation.success;
        back.setMessage(text(cancel ? "cancel" : "back"));
    }

    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float delta = g.partialTicks();
        super.extractRenderState(g);
        heading(g);
        String message =
                operation.answered && !operation.success
                        ? text("remote.error." + operation.code, ClientMusicNetwork.shareLimit() / 1048576).getString()
                        : operation.verifying ? text("share.working").getString()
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
            g.centeredText(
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
        else ClientMusicNetwork.cancel(operation);
    }
}
