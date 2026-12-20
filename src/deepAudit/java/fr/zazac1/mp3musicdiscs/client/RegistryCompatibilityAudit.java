package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

/** An actual graphical client joins a server that does not supply the mod's dynamic registry. */
public final class RegistryCompatibilityAudit implements ClientModInitializer {
    private int ticks, stable;
    private boolean connecting, finished;

    @Override
    public void onInitializeClient() {
        if (!System.getProperty("cmd.qa.mode", "").equals("registry-compat")) return;
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        if (finished) return;
        try {
            if (++ticks > 4800) throw new AssertionError("Registry connection timed out");
            if (!connecting) {
                if (client.gui.screen() == null
                        || client.gui.overlay() != null || ++stable < 40) return;
                String address = System.getProperty("cmd.qa.address");
                ConnectScreen.startConnecting(new TitleScreen(), client,
                        ServerAddress.parseString(address),
                        new ServerData("Owned registry regression", address, ServerData.Type.OTHER),
                        false, null);
                connecting = true;
                stable = 0;
                return;
            }
            if (client.gui.screen() instanceof DisconnectedScreen)
                throw new AssertionError("Disconnected before entering the world");
            if (client.player == null || client.level == null || ++stable < 40) return;
            boolean modded = Boolean.getBoolean("cmd.qa.server-modded");
            var key = ResourceKey.create(Registries.JUKEBOX_SONG,
                    Identifier.fromNamespaceAndPath("mp3musicdiscs", "custom_disc"));
            var registered = client.getConnection().registryAccess().get(key);
            QaEvidence.record("joined-world", true, "Native client enters the remote world", true);
            QaEvidence.record("server-registry-contract", registered.isPresent() == modded,
                    "Only a modded backend supplies the custom song", registered.isPresent());
            var playable = new ItemStack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC)
                    .get(DataComponents.JUKEBOX_PLAYABLE);
            QaEvidence.record("disc-default-initialized", playable != null,
                    "Disc defaults survive finish_configuration", playable != null);
            if (playable != null) {
                QaEvidence.record("song-holder-contract", modded
                                ? playable.song() == registered.orElseThrow()
                                : playable.song().unwrapKey().isEmpty(),
                        "Keep server registry holders; use an inline fallback only when missing",
                        playable.song().toString());
                QaEvidence.record("placeholder-properties",
                        playable.song().value().lengthInSeconds() == 86401.0f
                                && playable.song().value().comparatorOutput() == 1,
                        "Keep silent long-running placeholder semantics", playable.song().value().toString());
            }
            if (!modded) {
                QaEvidence.record("unsupported-backend-no-channel",
                        !ClientPlayNetworking.canSend(MusicProtocol.Message.TYPE)
                                && !ClientMusicNetwork.canOpenEditor(),
                        "A lobby does not gain access to the world editor", true);
            }
            finish(client);
        } catch (Throwable error) {
            QaEvidence.record("registry-connection-error", false,
                    "Join without a missing-registry exception", error.toString());
            finish(client);
        }
    }

    private void finish(Minecraft client) {
        finished = true;
        client.disconnectWithSavingScreen();
        client.stop();
    }
}
