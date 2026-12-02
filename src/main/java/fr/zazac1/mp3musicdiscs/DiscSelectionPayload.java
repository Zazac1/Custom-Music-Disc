package fr.zazac1.mp3musicdiscs;

import net.minecraft.network.PacketBuffer;
import fr.zazac1.mp3musicdiscs.PacketCodec;
import fr.zazac1.mp3musicdiscs.PacketPayload;
import net.minecraft.util.ResourceLocation;

/** Client request to imprint the blank disc held in either hand. */
@com.github.bsideup.jabel.Desugar
public record DiscSelectionPayload(String discId, boolean offHand) implements PacketPayload {
    public static final Type<DiscSelectionPayload> TYPE =
            new Type<>(new ResourceLocation(Mp3MusicDiscsMod.MOD_ID, "select_disc"));
    public static final PacketCodec<PacketBuffer, DiscSelectionPayload> CODEC =
            PacketCodec.of(
                    (buffer, payload) -> {
                        LegacyPacketStrings.write(buffer,payload.discId,64);
                        buffer.writeBoolean(payload.offHand);
                    },
                    buffer -> new DiscSelectionPayload(buffer.readUtf(64), buffer.readBoolean()));

    @Override
    public Type<? extends PacketPayload> type() {
        return TYPE;
    }
}
