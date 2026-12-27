package fr.zazac1.mp3musicdiscs;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public final class CustomMusicDiscItem extends Item {
    public CustomMusicDiscItem(Properties properties) {
        super(properties);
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
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> lines,
            TooltipFlag flag) {
        DiscDefinition disc = DiscStacks.find(stack);
        String description = DiscStacks.description(stack, disc);
        if (!description.isBlank())
            lines.accept(Component.literal(description).withStyle(ChatFormatting.GRAY));
        String status = DiscStacks.audioStatus(stack, disc);
        if (!"ready".equals(status) && !"mp3_fallback".equals(status))
            lines.accept(Component.literal("Audio: " + status).withStyle(ChatFormatting.YELLOW));
    }
}
