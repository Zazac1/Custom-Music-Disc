package fr.zazac1.mp3musicdiscs;
import net.minecraft.network.FriendlyByteBuf;
import java.util.function.BiConsumer;
import java.util.function.Function;
/** Preserves the bounded wire format on pre-component Minecraft. */
public record PacketCodec<B extends FriendlyByteBuf,T>(BiConsumer<B,T> encoder,Function<B,T> decoder) {
 public static <B extends FriendlyByteBuf,T> PacketCodec<B,T> of(BiConsumer<B,T> encoder,Function<B,T> decoder) {return new PacketCodec<>(encoder,decoder);}
 public void encode(B buffer,T value) {encoder.accept(buffer,value);}
 public T decode(B buffer) {return decoder.apply(buffer);}
}
