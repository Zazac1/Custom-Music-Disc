package fr.zazac1.mp3musicdiscs;
import net.minecraft.resources.ResourceLocation;
/** Internal identity for records transported by Fabric identifier channels. */
public interface PacketPayload {
 record Type<T extends PacketPayload>(ResourceLocation id) {}
 Type<? extends PacketPayload> type();
}
