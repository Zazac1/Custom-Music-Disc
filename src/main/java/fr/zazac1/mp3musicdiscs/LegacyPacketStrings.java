package fr.zazac1.mp3musicdiscs;
import net.minecraft.network.PacketBuffer;
/** Legacy writers bound encoded bytes; the shared protocol bounds UTF-16 characters. */
public final class LegacyPacketStrings {
 private LegacyPacketStrings() {}
 public static void write(PacketBuffer buffer,String value,int maxCharacters) {
  if(value==null || value.length()>maxCharacters)throw new IllegalArgumentException("Protocol string exceeds character bound");
  buffer.writeUtf(value,maxCharacters*3);
 }
}
