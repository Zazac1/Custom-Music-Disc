package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.client.CompanionShortcutLayout;
import fr.zazac1.mp3musicdiscs.client.MusicDiscsScreen;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the requested home shortcut above whichever companion shortcuts are visible. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    private static final Identifier ICON =
            Identifier.fromNamespaceAndPath(Mp3MusicDiscsMod.MOD_ID, "textures/gui/mod_logo.png");

    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mp3musicdiscs$addHomeShortcut(CallbackInfo ci) {
        if (minecraft == null) return;
        var loader = FabricLoader.getInstance();
        int x = CompanionShortcutLayout.x(width);
        int y =
                CompanionShortcutLayout.titleY(
                        height,
                        loader.isModLoaded("customrecipe"),
                        loader.isModLoaded("customloottables"),
                        loader.isModLoaded("modmenu"));
        addRenderableWidget(
                Button.builder(
                                Component.empty(),
                                b ->
                                        minecraft.gui.setScreen(
                                                MusicDiscsScreen.fromModMenu(
                                                        (Screen) (Object) this)))
                        .createNarration(s -> Component.literal("Custom Music Disc"))
                        .tooltip(Tooltip.create(Component.literal("Custom Music Disc")))
                        .bounds(
                                x,
                                y,
                                CompanionShortcutLayout.BUTTON_SIZE,
                                CompanionShortcutLayout.BUTTON_SIZE)
                        .build());
        fr.zazac1.mp3musicdiscs.client.ScreenRenderLayers.add(this, (g, mx, my, delta) -> {
            g.nextStratum();
            g.blit(ICON, x + 2, y + 2, x + 18, y + 18, 0.0F, 1.0F, 0.0F, 1.0F);
        });
    }
}
