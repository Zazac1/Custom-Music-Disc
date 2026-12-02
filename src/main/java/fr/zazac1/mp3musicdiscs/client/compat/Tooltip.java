package fr.zazac1.mp3musicdiscs.client.compat;

import net.minecraft.util.text.ITextComponent;

@com.github.bsideup.jabel.Desugar

public record Tooltip(ITextComponent text) {
    public static Tooltip create(ITextComponent text) { return new Tooltip(text); }
}
