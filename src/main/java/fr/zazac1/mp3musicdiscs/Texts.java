package fr.zazac1.mp3musicdiscs;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
/** Component constructors matching the companion mods on Minecraft before 1.19. */
public final class Texts {
 private Texts() {}
 public static IFormattableTextComponent literal(String value) { return new StringTextComponent(value); }
 public static IFormattableTextComponent empty() { return new StringTextComponent(""); }
 public static IFormattableTextComponent translatable(String key,Object... values) { return new TranslationTextComponent(key,values); }
}
