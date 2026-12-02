package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscStacks;
import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Title-screen item icons, using the reference mods' display-safe component fallback. */
final class MusicDisplayStacks {
    static ItemStack stack(Item item) {
        if (item == null) return ItemStack.EMPTY;
        // In 1.21.11, item defaults are bound during item bootstrap, including at the title.
        return new ItemStack(item);
    }

    /** GUI previews use display-safe components; gameplay stacks keep their registry defaults. */
    static ItemStack disc(DiscDefinition disc) {
        ItemStack stack = stack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
        if (!stack.isEmpty()) DiscStacks.applyAppearance(stack, disc);
        return stack;
    }

    private MusicDisplayStacks() {}
}
