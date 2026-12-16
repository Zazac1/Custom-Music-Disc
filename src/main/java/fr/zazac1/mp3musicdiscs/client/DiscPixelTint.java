package fr.zazac1.mp3musicdiscs.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import fr.zazac1.mp3musicdiscs.DiscPixels;
import fr.zazac1.mp3musicdiscs.DiscStacks;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Unlike the vanilla RGB tint source, preserves transparent painted pixels. */
record DiscPixelTint(int index) implements ItemTintSource {
    static final MapCodec<DiscPixelTint> CODEC =
            Codec.intRange(0, 255).fieldOf("index").xmap(DiscPixelTint::new, DiscPixelTint::index);

    static void register() {
        Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE,
                Identifier.fromNamespaceAndPath("mp3musicdiscs", "pixel"), CODEC);
    }

    private static final class Resolution {
        ItemStack stack;
        net.minecraft.world.item.component.CustomModelData data;
        fr.zazac1.mp3musicdiscs.DiscDefinition.Appearance look;
        boolean authoritative;
    }

    private static final ThreadLocal<Resolution> RESOLUTION =
            ThreadLocal.withInitial(Resolution::new);

    @Override
    public int calculate(ItemStack stack, ClientLevel level, LivingEntity entity) {
        var resolved = RESOLUTION.get();
        var data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        // Our model evaluates 0..255 in order. Resolve the library once per update,
        // so already existing stacks also reflect a newly saved drawing.
        if (index == 0 || resolved.stack != stack || resolved.data != data) {
            resolved.stack = stack;
            resolved.data = data;
            var disc = DiscStacks.find(stack);
            resolved.look = disc == null ? null : disc.appearance;
            resolved.authoritative =
                    fr.zazac1.mp3musicdiscs.DiscLibrary.get().stream()
                            .anyMatch(d -> d.id.equals(DiscStacks.id(stack)));
        }
        var client = net.minecraft.client.Minecraft.getInstance();
        boolean local =
                client.level == null
                        || client.getSingleplayerServer() != null
                        || resolved.authoritative;
        if (local && resolved.look != null) return DiscPixels.colour(resolved.look, index);
        if (data != null
                && data.colors().size() == DiscPixels.COUNT
                && data.flags().size() == DiscPixels.COUNT)
            return Boolean.TRUE.equals(data.flags().get(index))
                    ? 0xFF000000 | data.getColor(index)
                    : 0;
        return resolved.look == null
                ? DiscPixels.baseColour(index)
                : DiscPixels.colour(resolved.look, index);
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return CODEC;
    }
}
