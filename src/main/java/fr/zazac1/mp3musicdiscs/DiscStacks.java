package fr.zazac1.mp3musicdiscs;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;

/**
 * The ID travels with the stack, allowing one registered item to represent every player-created
 * disc.
 */
public final class DiscStacks {
    public static final String DISC_ID = "mp3musicdiscs:disc_id";

    private DiscStacks() {}

    public static ItemStack create(DiscDefinition disc) {
        ItemStack stack = new ItemStack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC);
        CustomData.update(
                DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(DISC_ID, disc.id));
        applyAppearance(stack, disc);
        return stack;
    }

    /** Refreshes the model data of an existing stack after its source disc is edited. */
    public static void applyAppearance(ItemStack stack, DiscDefinition disc) {
        stack.set(DataComponents.CUSTOM_MODEL_DATA, appearanceData(disc));
    }

    public static CustomModelData appearanceData(DiscDefinition disc) {
        var colours = new java.util.ArrayList<Integer>(DiscPixels.COUNT);
        var visible = new java.util.ArrayList<Boolean>(DiscPixels.COUNT);
        for (int i = 0; i < DiscPixels.COUNT; i++) {
            int pixel = DiscPixels.colour(disc.appearance, i);
            colours.add(pixel & 0xFFFFFF);
            visible.add(pixel >>> 24 != 0);
        }
        return new CustomModelData(List.of(), visible, List.of("painted"), colours);
    }

    public static String id(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return "";
        CompoundTag tag = data.copyTag();
        return tag.getString(DISC_ID).orElse("");
    }

    public static DiscDefinition find(ItemStack stack) {
        String id = id(stack);
        return DiscLibrary.find(id);
    }
}
