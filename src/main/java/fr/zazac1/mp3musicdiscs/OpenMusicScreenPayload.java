package fr.zazac1.mp3musicdiscs;

import net.minecraft.network.PacketBuffer;
import fr.zazac1.mp3musicdiscs.PacketCodec;
import fr.zazac1.mp3musicdiscs.PacketPayload;
import net.minecraft.util.ResourceLocation;

/** Permission-checked server request to open the client-side personal library. */
@com.github.bsideup.jabel.Desugar
public record OpenMusicScreenPayload() implements PacketPayload {
    public static final Type<OpenMusicScreenPayload> TYPE =
            new Type<>(
                    new ResourceLocation(Mp3MusicDiscsMod.MOD_ID, "open_music_screen"));
    public static final PacketCodec<PacketBuffer, OpenMusicScreenPayload> CODEC =
            PacketCodec.of((buffer, payload) -> {}, buffer -> new OpenMusicScreenPayload());

    @Override
    public Type<? extends PacketPayload> type() {
        return TYPE;
    }
}
