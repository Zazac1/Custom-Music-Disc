package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.client.CompanionShortcutLayout;
import fr.zazac1.mp3musicdiscs.client.MusicDiscsScreen;

import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.ModList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the requested home shortcut above whichever companion shortcuts are visible. */
@Mixin(value = TitleScreen.class, remap = false)
public abstract class TitleScreenMixin extends Screen {
    private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath(Mp3MusicDiscsMod.MOD_ID, "textures/gui/mod_logo.png");

    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(remap = false, method = "init", at = @At("TAIL"))
    private void mp3musicdiscs$addHomeShortcut(CallbackInfo ci) {
        if (minecraft == null) return;
        var loader = ModList.get();
        int x = CompanionShortcutLayout.x(width);
        int y =
                CompanionShortcutLayout.titleY(
                        height,
                        loader.isLoaded("customrecipe"),
                        loader.isLoaded("customloottables"),
                        loader.isLoaded("modmenu"));
        addRenderableWidget(
                Button.builder(
                                Component.empty(),
                                b ->
                                        minecraft.setScreen(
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
        addRenderableOnly((g, mx, my, delta) -> {
            g.pose().translate(0, 0, 1);
            g.blit(ICON, x + 2, y + 2, 0, 0, 16, 16, 16, 16);
        });
    }
}
