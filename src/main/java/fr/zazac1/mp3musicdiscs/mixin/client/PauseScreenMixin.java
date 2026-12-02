package fr.zazac1.mp3musicdiscs.mixin.client;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.client.CompanionShortcutLayout;
import fr.zazac1.mp3musicdiscs.client.MusicDiscsScreen;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.ModList;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.client.gui.screen.IngameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Local-world shortcut, stacked above the two companion mods when present. */
@Mixin(value = IngameMenuScreen.class)
public abstract class PauseScreenMixin extends Screen {
    private static final ResourceLocation ICON =
            new ResourceLocation(Mp3MusicDiscsMod.MOD_ID, "textures/gui/mod_logo.png");

    protected PauseScreenMixin(ITextComponent title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mp3musicdiscs$addLibraryShortcut(CallbackInfo ci) {
        if (minecraft == null
                || minecraft.getSingleplayerServer() == null
                        && !fr.zazac1.mp3musicdiscs.client.ClientMusicNetwork.canOpenEditor())
            return;
        var loader = ModList.get();
        int buttonX = CompanionShortcutLayout.x(width);
        int buttonY =
                CompanionShortcutLayout.pauseY(
                        height,
                        minecraft.getSingleplayerServer() != null
                                && loader.isLoaded("customrecipe"),
                        minecraft.getSingleplayerServer() != null
                                && loader.isLoaded("customloottables"));
        addButton(
                Button.builder(
                                fr.zazac1.mp3musicdiscs.Texts.empty(),
                                button ->
                                        minecraft.setScreen(
                                                MusicDiscsScreen.fromPauseMenu(
                                                        (Screen) (Object) this)))
                        .createNarration(s -> fr.zazac1.mp3musicdiscs.Texts.literal("Custom Music Disc"))
                        .tooltip(Tooltip.create(fr.zazac1.mp3musicdiscs.Texts.literal("Custom Music Disc")))
                        .bounds(buttonX, buttonY, 20, 20)
                        .build());
        custommusicdisc$addRenderer((pose, mouseX, mouseY, delta) -> {
            var graphics = new fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics(pose);
            graphics.pose().translate(0, 0, 1);
            graphics.blit(ICON, buttonX + 2, buttonY + 2, 0, 0, 16, 16, 16, 16);
        });
    }
    private void custommusicdisc$addRenderer(fr.zazac1.mp3musicdiscs.client.compat.RenderOnlyWidget.Renderer renderer) {
        addButton(new fr.zazac1.mp3musicdiscs.client.compat.RenderOnlyWidget(renderer));
    }
}
