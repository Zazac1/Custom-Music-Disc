package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscSelectionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

final class DiscSelectionScreen extends DiscListScreen {
    private final Screen parent;
    private final InteractionHand hand;
    private Button select;

    DiscSelectionScreen(Screen parent, Player player, InteractionHand hand) {
        super("choose_track", true);
        this.parent = parent;
        this.hand = hand;
    }

    @Override
    protected void addActions() {
        int w = Math.min(200, width - 2 * (Math.min(86, width / 4) + 16));
        select =
                button(
                        "select",
                        (width - w) / 2,
                        height - 26,
                        w,
                        () -> {
                            if (selected() != null) activate(selected());
                        });
        select.active = false;
        button("back", 8, height - 26, Math.min(86, width / 4), this::onClose);
    }

    @Override
    public void tick() {
        super.tick();
        select.active = selected() != null && !selected().source_mp3.isBlank();
    }

    @Override
    protected void activate(DiscDefinition disc) {
        if (disc.source_mp3.isBlank() || !ClientPlayNetworking.canSend(DiscSelectionPayload.TYPE))
            return;
        // The server validates and replaces the held blank disc; never invent a client-only stack.
        ClientPlayNetworking.send(
                new DiscSelectionPayload(disc.id, hand == InteractionHand.OFF_HAND));
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
