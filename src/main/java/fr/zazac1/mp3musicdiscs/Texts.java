package fr.zazac1.mp3musicdiscs;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
/** Component constructors matching the companion mods on Minecraft before 1.19. */
public final class Texts {
 private Texts() {}
 public static MutableComponent literal(String value) { return new TextComponent(value); }
 public static MutableComponent empty() { return new TextComponent(""); }
 public static MutableComponent translatable(String key,Object... values) { return new TranslatableComponent(key,values); }
}
