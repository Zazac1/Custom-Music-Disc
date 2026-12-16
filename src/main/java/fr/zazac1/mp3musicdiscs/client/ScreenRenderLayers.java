package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.mixin.client.ScreenRenderablesAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Keeps the existing companion-style draw layers in Minecraft's native rendering order. */
public final class ScreenRenderLayers {
    @FunctionalInterface
    public interface Layer {
        void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);
    }

    public static void add(Screen screen, Layer layer) {
        ((ScreenRenderablesAccessor) screen).custommusicdisc$renderables().add(
                graphics -> layer.extract(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks()));
    }

    private ScreenRenderLayers() {}
}
