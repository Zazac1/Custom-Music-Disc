package fr.zazac1.mp3musicdiscs;

import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.item.Item;
import net.minecraft.world.World;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;

import java.util.function.Consumer;

/** A reusable blank which is turned into a saved custom disc from the client selection screen. */
public final class BlankMusicDiscItem extends Item {
    public BlankMusicDiscItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            World context,
            java.util.List<ITextComponent> lines,
            ITooltipFlag flag) {
        lines.add(
                fr.zazac1.mp3musicdiscs.Texts.literal("Right-click in the air to choose a track.")
                        .withStyle(TextFormatting.GRAY));
    }
}
