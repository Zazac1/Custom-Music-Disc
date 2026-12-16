package fr.zazac1.mp3musicdiscs.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** World thumbnails can be reconstructed after a resource reload in the 26.4 texture system. */
final class WorldIconTextureProvider extends TextureProvider2d {
    private final Path icon;

    WorldIconTextureProvider(Path icon) {
        this.icon = icon;
    }

    @Override
    public TextureContents prepareState(ResourceManager resources, Identifier id) throws IOException {
        try (InputStream input = Files.newInputStream(icon)) {
            return new TextureContents(NativeImage.read(input), null);
        }
    }
}
