package fr.zazac1.mp3musicdiscs;

import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.item.Item;
import net.minecraft.world.World;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;

import java.util.function.Consumer;

public final class CustomMusicDiscItem extends net.minecraft.item.MusicDiscItem {
    public CustomMusicDiscItem(Properties properties) {
        super(1, Mp3MusicDiscsMod.PLACEHOLDER_SOUND, properties.setISTER(() -> fr.zazac1.mp3musicdiscs.client.PaintedDiscRenderer::new));
    }

    @Override public void fillItemCategory(net.minecraft.item.ItemGroup tab,
            net.minecraft.util.NonNullList<ItemStack> items) {
        if (tab == net.minecraft.item.ItemGroup.TAB_MISC
                || tab == net.minecraft.item.ItemGroup.TAB_SEARCH)
            for (var disc : DiscLibrary.get()) items.add(DiscStacks.create(disc));
    }

    @Override
    public ITextComponent getName(ItemStack stack) {
        DiscDefinition disc = DiscStacks.find(stack);
        String name = DiscStacks.displayName(stack, disc);
        return name == null
                ? fr.zazac1.mp3musicdiscs.Texts.translatable("item.mp3musicdiscs.custom_music_disc")
                : fr.zazac1.mp3musicdiscs.Texts.literal(name);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            World context,
            java.util.List<ITextComponent> lines,
            ITooltipFlag flag) {
        DiscDefinition disc = DiscStacks.find(stack);
        String description = DiscStacks.description(stack, disc);
        if (!fr.zazac1.mp3musicdiscs.Java8.isBlank(description))
            lines.add(fr.zazac1.mp3musicdiscs.Texts.literal(description).withStyle(TextFormatting.GRAY));
        String status = DiscStacks.audioStatus(stack, disc);
        if (!"ready".equals(status) && !"mp3_fallback".equals(status))
            lines.add(fr.zazac1.mp3musicdiscs.Texts.literal("Audio: " + status).withStyle(TextFormatting.YELLOW));
    }
}
