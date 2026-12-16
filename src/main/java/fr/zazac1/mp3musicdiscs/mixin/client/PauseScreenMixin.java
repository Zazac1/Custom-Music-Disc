package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.client.CompanionShortcutLayout;
import fr.zazac1.mp3musicdiscs.client.MusicDiscsScreen;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Local-world shortcut, stacked above the two companion mods when present. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    private static final Identifier ICON =
            Identifier.fromNamespaceAndPath(Mp3MusicDiscsMod.MOD_ID, "textures/gui/mod_logo.png");

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mp3musicdiscs$addLibraryShortcut(CallbackInfo ci) {
        if (minecraft == null
                || minecraft.getSingleplayerServer() == null
                        && !fr.zazac1.mp3musicdiscs.client.ClientMusicNetwork.canOpenEditor())
            return;
        var loader = FabricLoader.getInstance();
        int buttonX = CompanionShortcutLayout.x(width);
        int buttonY =
                CompanionShortcutLayout.pauseY(
                        height,
                        minecraft.getSingleplayerServer() != null
                                && loader.isModLoaded("customrecipe"),
                        minecraft.getSingleplayerServer() != null
                                && loader.isModLoaded("customloottables"));
        addRenderableWidget(
                Button.builder(
                                Component.empty(),
                                button ->
                                        minecraft.gui.setScreen(
                                                MusicDiscsScreen.fromPauseMenu(
                                                        (Screen) (Object) this)))
                        .createNarration(s -> Component.literal("Custom Music Disc"))
                        .tooltip(Tooltip.create(Component.literal("Custom Music Disc")))
                        .bounds(buttonX, buttonY, 20, 20)
                        .build());
        fr.zazac1.mp3musicdiscs.client.ScreenRenderLayers.add(this, (graphics, mouseX, mouseY, delta) -> {
            graphics.nextStratum();
            graphics.blit(
                    ICON,
                    buttonX + 2,
                    buttonY + 2,
                    buttonX + 18,
                    buttonY + 18,
                    0.0F,
                    1.0F,
                    0.0F,
                    1.0F);
        });
    }
}
