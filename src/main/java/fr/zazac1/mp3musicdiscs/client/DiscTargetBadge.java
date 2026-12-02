package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.renderer.texture.NativeImage;

import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;
import fr.zazac1.mp3musicdiscs.WorldDiscAssignments;

import net.minecraft.client.Minecraft;
import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.Items;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Persistent visual context for every Recipe Creator screen. */
final class DiscTargetBadge {
    private static final Map<String, WorldIcon> WORLD_ICONS = new HashMap<>();
    private static final Set<String> MISSING_WORLD_ICONS = new HashSet<>();

    static void draw(
            GuiGraphics context, Minecraft client, DiscTarget target, String label) {
        // Outer frame begins at x=8, exactly aligned with the recipe-table border.
        int x = 9;
        int y = 3;
        context.fill(x - 1, y - 1, x + 25, y + 25, 0xFF505050);
        if (target.isWorld()) {
            WorldIcon icon = worldIcon(client, target);
            if (icon != null) {
                context.blit(

                        icon.id(),
                        x,
                        y,
                        0,
                        0,
                        24,
                        24,
                        icon.width(),
                        icon.height());
            } else {
                context.renderItem(MusicDisplayStacks.stack(Items.GRASS_BLOCK), x + 4, y + 4);
            }
        } else {
            ResourceLocation globe =
                    new ResourceLocation(
                            Mp3MusicDiscsMod.MOD_ID, "textures/gui/world_globe.png");
            context.blit( globe, x + 4, y + 4, 0, 0, 16, 16, 16, 16);
        }
        context.drawString(
                client.font,
                client.font.plainSubstrByWidth(
                        label, Math.max(0, client.getWindow().getGuiScaledWidth() - 200)),
                x + 31,
                y + 8,
                0xFFFFFFFF,
                true);
    }

    private static WorldIcon worldIcon(Minecraft client, DiscTarget target) {
        if (client == null || MISSING_WORLD_ICONS.contains(target.id())) return null;
        WorldIcon cached = WORLD_ICONS.get(target.id());
        if (cached != null) return cached;
        try {
            Path saves = client.getLevelSource().getBaseDir();
            if (saves == null) return null;
            Path worldDirectory;
            try (Stream<Path> directories = Files.list(saves)) {
                worldDirectory =
                        directories
                                .filter(Files::isDirectory)
                                .filter(path ->
                                        target.id().equals(WorldDiscAssignments.worldId(path)))
                                .findFirst()
                                .orElse(null);
            }
            if (worldDirectory == null) return missing(target.id());
            Path iconPath = worldDirectory.resolve("icon.png");
            if (!Files.isRegularFile(iconPath)) return missing(target.id());
            try (InputStream input = Files.newInputStream(iconPath)) {
                NativeImage image = NativeImage.read(input);
                ResourceLocation id =
                        new ResourceLocation(
                                Mp3MusicDiscsMod.MOD_ID,
                                "dynamic/world_icons/"
                                        + target.id().replaceAll("[^a-z0-9_./-]", "_"));
                WorldIcon icon = new WorldIcon(id, image.getWidth(), image.getHeight());
                client.getTextureManager()
                        .register(
                                id,
                                new DynamicTexture(image));
                WORLD_ICONS.put(target.id(), icon);
                return icon;
            }
        } catch (IOException | RuntimeException ignored) {
            return missing(target.id());
        }
    }

    private static WorldIcon missing(String targetId) {
        MISSING_WORLD_ICONS.add(targetId);
        return null;
    }

    @com.github.bsideup.jabel.Desugar

    private record WorldIcon(ResourceLocation id, int width, int height) {}

    private DiscTargetBadge() {}
}
