package fr.zazac1.mp3musicdiscs;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/**
 * The ID travels with the stack, allowing one registered item to represent every player-created
 * disc.
 */
public final class DiscStacks {
    public static final String DISC_ID = "mp3musicdiscs:disc_id";
    private static final String DISC_NAME = "mp3musicdiscs:name";
    private static final String DISC_DESCRIPTION = "mp3musicdiscs:description";
    private static final String AUDIO_STATUS = "mp3musicdiscs:audio_status";

    private DiscStacks() {}

    public static ItemStack create(DiscDefinition disc) {
        ItemStack stack = new ItemStack(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get());
        CustomData.update(
                DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(DISC_ID, disc.id));
        applyAppearance(stack, disc);
        return stack;
    }

    /** Refreshes the model data of an existing stack after its source disc is edited. */
    public static void applyAppearance(ItemStack stack, DiscDefinition disc) {
        CustomData.update(
                DataComponents.CUSTOM_DATA, stack, tag -> tag.merge(definitionData(disc)));
    }

    static CompoundTag definitionData(DiscDefinition disc) {
        CompoundTag data = new CompoundTag();
        data.putString(DISC_ID, disc.id);
        data.putString(DISC_NAME, disc.name);
        data.putString(DISC_DESCRIPTION, disc.description);
        data.putString(AUDIO_STATUS, disc.audio_status);
        data.putIntArray("mp3musicdiscs:pixels", DiscPixels.copy(disc.appearance));
        return data;
    }

    /** Remote stacks carry display metadata; no server filesystem path is sent. */
    public static String displayName(ItemStack stack, DiscDefinition local) {
        return displayValue(stack, DISC_NAME, local == null ? null : local.name);
    }

    public static String description(ItemStack stack, DiscDefinition local) {
        return displayValue(stack, DISC_DESCRIPTION, local == null ? "" : local.description);
    }

    public static String audioStatus(ItemStack stack, DiscDefinition local) {
        return displayValue(stack, AUDIO_STATUS, local == null ? "ready" : local.audio_status);
    }

    private static String displayValue(ItemStack stack, String key, String fallback) {
        if (fallback != null && getRuntimeMatch(stack)) return fallback;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || !data.copyTag().contains(key) ? fallback : data.copyTag().getString(key);
    }

    private static boolean getRuntimeMatch(ItemStack stack) {
        String id = id(stack);
        return DiscLibrary.get().stream().anyMatch(disc -> disc.id.equals(id));
    }

    public static int[] pixels(ItemStack stack) {
        var local = find(stack);
        if (local != null) return DiscPixels.copy(local.appearance);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        int[] pixels = data == null ? null : data.copyTag().getIntArray("mp3musicdiscs:pixels");
        return DiscPixels.valid(pixels) ? pixels : DiscPixels.copy(new DiscDefinition.Appearance());
    }

    public static String id(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return "";
        CompoundTag tag = data.copyTag();
        return tag.getString(DISC_ID);
    }

    public static DiscDefinition find(ItemStack stack) {
        String id = id(stack);
        return DiscLibrary.find(id);
    }
}
