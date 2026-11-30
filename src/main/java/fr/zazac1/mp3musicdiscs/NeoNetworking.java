package fr.zazac1.mp3musicdiscs;


import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Native NeoForge channels using the same bounded codecs and server authority. */
public final class NeoNetworking {
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playBidirectional(MusicProtocol.Message.TYPE, MusicProtocol.Message.CODEC, (payload, context) ->
            context.enqueueWork(() -> {
                if (context.flow() == PacketFlow.SERVERBOUND) MusicServerNetwork.message((ServerPlayer)context.player(),payload);
                else fr.zazac1.mp3musicdiscs.client.NeoClientPackets.message(payload);
            }));
        registrar.playBidirectional(MusicProtocol.Chunk.TYPE, MusicProtocol.Chunk.CODEC, (payload, context) ->
            context.enqueueWork(() -> {
                if (context.flow() == PacketFlow.SERVERBOUND) MusicServerNetwork.chunk((ServerPlayer)context.player(),payload);
                else fr.zazac1.mp3musicdiscs.client.NeoClientPackets.chunk(payload);
            }));
        registrar.playToServer(DiscSelectionPayload.TYPE, DiscSelectionPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> Mp3MusicDiscsMod.select((ServerPlayer)context.player(),payload)));
        registrar.playToClient(OpenMusicScreenPayload.TYPE, OpenMusicScreenPayload.CODEC,
                (payload, context) -> context.enqueueWork(fr.zazac1.mp3musicdiscs.client.NeoClientPackets::open));
    }
    public static boolean serverCanSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player != null && player.connection != null && player.connection.hasChannel(type);
    }
    public static void send(ServerPlayer player, CustomPacketPayload payload) { PacketDistributor.sendToPlayer(player,payload); }
    public static boolean clientCanSend(CustomPacketPayload.Type<?> type) {
        return fr.zazac1.mp3musicdiscs.client.NeoClientPackets.canSend(type);
    }
    public static void send(CustomPacketPayload payload) { PacketDistributor.sendToServer(payload); }
}
