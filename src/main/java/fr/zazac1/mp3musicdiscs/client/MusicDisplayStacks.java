package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscStacks;
import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Title-screen item icons, using the reference mods' display-safe component fallback. */
final class MusicDisplayStacks {
    static ItemStack stack(Item item) {
        if (item == null) return ItemStack.EMPTY;
        var id = BuiltInRegistries.ITEM.getKey(item);
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null)
            return connection
                    .registryAccess()
                    .lookup(Registries.ITEM)
                    .flatMap(registry -> registry.get(id))
                    .filter(net.minecraft.core.Holder.Reference::areComponentsBound)
                    .map(ItemStack::new)
                    .orElse(ItemStack.EMPTY);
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

    /** GUI previews use display-safe components; gameplay stacks keep their registry defaults. */
    static ItemStack disc(DiscDefinition disc) {
        ItemStack stack = stack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
        if (!stack.isEmpty()) DiscStacks.applyAppearance(stack, disc);
        return stack;
    }

    private MusicDisplayStacks() {}
}
