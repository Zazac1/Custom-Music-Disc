package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.client.CompanionShortcutLayout;
import fr.zazac1.mp3musicdiscs.client.MusicDiscsScreen;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.ModList;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the requested home shortcut above whichever companion shortcuts are visible. */
@Mixin(value = MainMenuScreen.class)
public abstract class TitleScreenMixin extends Screen {
    private static final ResourceLocation ICON =
            new ResourceLocation(Mp3MusicDiscsMod.MOD_ID, "textures/gui/mod_logo.png");

    protected TitleScreenMixin(ITextComponent title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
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
        addButton(
                Button.builder(
                                fr.zazac1.mp3musicdiscs.Texts.empty(),
                                b ->
                                        minecraft.setScreen(
                                                MusicDiscsScreen.fromModMenu(
                                                        (Screen) (Object) this)))
                        .createNarration(s -> fr.zazac1.mp3musicdiscs.Texts.literal("Custom Music Disc"))
                        .tooltip(Tooltip.create(fr.zazac1.mp3musicdiscs.Texts.literal("Custom Music Disc")))
                        .bounds(
                                x,
                                y,
                                CompanionShortcutLayout.BUTTON_SIZE,
                                CompanionShortcutLayout.BUTTON_SIZE)
                        .build());
        custommusicdisc$addRenderer((pose, mx, my, delta) -> {
            var g = new fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics(pose);
            g.pose().translate(0, 0, 1);
            g.blit(ICON, x + 2, y + 2, 0, 0, 16, 16, 16, 16);
        });
    }
    private void custommusicdisc$addRenderer(fr.zazac1.mp3musicdiscs.client.compat.RenderOnlyWidget.Renderer renderer) {
        addButton(new fr.zazac1.mp3musicdiscs.client.compat.RenderOnlyWidget(renderer));
    }
}
