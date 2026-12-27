package fr.zazac1.mp3musicdiscs;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.function.Consumer;

public final class CustomMusicDiscItem extends net.minecraft.world.item.RecordItem {
    public CustomMusicDiscItem(Properties properties) {
        super(1, Mp3MusicDiscsMod.PLACEHOLDER_SOUND, properties, 24*60*60);
    }

    @Override public void fillItemCategory(net.minecraft.world.item.CreativeModeTab tab,
            net.minecraft.core.NonNullList<ItemStack> items) {
        if (tab == net.minecraft.world.item.CreativeModeTab.TAB_MISC
                || tab == net.minecraft.world.item.CreativeModeTab.TAB_SEARCH)
            for (var disc : DiscLibrary.get()) items.add(DiscStacks.create(disc));
    }

    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        fr.zazac1.mp3musicdiscs.client.PaintedDiscRenderer.install(consumer);
    }
    @Override
    public Component getName(ItemStack stack) {
        DiscDefinition disc = DiscStacks.find(stack);
        String name = DiscStacks.displayName(stack, disc);
        return name == null
                ? Component.translatable("item.mp3musicdiscs.custom_music_disc")
                : Component.literal(name);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Level context,
            java.util.List<Component> lines,
            TooltipFlag flag) {
        DiscDefinition disc = DiscStacks.find(stack);
        String description = DiscStacks.description(stack, disc);
        if (!description.isBlank())
            lines.add(Component.literal(description).withStyle(ChatFormatting.GRAY));
        String status = DiscStacks.audioStatus(stack, disc);
        if (!"ready".equals(status) && !"mp3_fallback".equals(status))
            lines.add(Component.literal("Audio: " + status).withStyle(ChatFormatting.YELLOW));
    }
}
