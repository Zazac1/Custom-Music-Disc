package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Title-screen item icons, using the reference mods' display-safe component fallback. */
final class MusicDisplayStacks {
    static ItemStack stack(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        var holder = BuiltInRegistries.ITEM.get(id).orElse(null);
        if (holder == null) return ItemStack.EMPTY;
        if (!holder.areComponentsBound())
            holder.bindComponents(
                    DataComponentMap.builder()
                            .addAll(DataComponents.COMMON_ITEM_COMPONENTS)
                            .set(
                                    DataComponents.ITEM_NAME,
                                    Component.translatable(item.getDescriptionId()))
                            .set(DataComponents.ITEM_MODEL, id)
                            .build());
        return new ItemStack(holder);
    }

    private MusicDisplayStacks() {}
}
