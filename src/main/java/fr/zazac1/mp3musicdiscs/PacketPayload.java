package fr.zazac1.mp3musicdiscs;
import net.minecraft.util.ResourceLocation;
/** Internal identity for records transported by Forge SimpleChannel. */
public interface PacketPayload {
 @com.github.bsideup.jabel.Desugar
 record Type<T extends PacketPayload>(ResourceLocation id) {}
 Type<? extends PacketPayload> type();
}
