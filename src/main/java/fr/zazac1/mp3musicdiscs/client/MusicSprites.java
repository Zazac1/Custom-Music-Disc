package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import java.util.List;

/** Original icons from Custom Recipe / Custom Loot Tables, loaded in this mod's namespace. */
final class MusicSprites {
    static final ResourceLocation REJECT = icon("reject");
    static final ResourceLocation DISC =
            new ResourceLocation("mp3musicdiscs", "textures/gui/empty_disc.png");
    static final ResourceLocation ACCEPT = icon("accept"),
            ADD = icon("add"),
            EYE = icon("eye"),
            SAVE = icon("save"),
            SCROLLER_IDLE = icon("scroller_idle"),
            SCROLLER_ACTIVE = icon("scroller_active");

    private static ResourceLocation icon(String name) {
        return new ResourceLocation(
                "mp3musicdiscs", "textures/gui/icons/" + name + ".png");
    }

    static void draw(GuiGraphics g, ResourceLocation sprite, int x, int y, int w, int h) {
        g.blit(sprite, x, y, 0.0F, 0.0F, w, h, w, h);
    }

    static void registerTextures(TextureManager textures) {
        fr.zazac1.mp3musicdiscs.Java8.list(REJECT, DISC, ACCEPT, ADD, EYE, SAVE, SCROLLER_IDLE, SCROLLER_ACTIVE)
                .forEach(id -> textures.register(id, new SimpleTexture(id)));
    }

    private MusicSprites() {}
}
