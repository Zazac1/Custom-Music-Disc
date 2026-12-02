package fr.zazac1.mp3musicdiscs.client;
import fr.zazac1.mp3musicdiscs.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
/** No client classes are resolved by common server initialization. */
public final class FabricClientPackets {
 public static void initialize() {
  ClientPlayNetworking.registerGlobalReceiver(MusicProtocol.Message.TYPE.id(),(client,handler,buffer,sender)->{var p=MusicProtocol.Message.CODEC.decode(buffer);client.execute(()->ClientMusicNetwork.message(p));});
  ClientPlayNetworking.registerGlobalReceiver(MusicProtocol.Chunk.TYPE.id(),(client,handler,buffer,sender)->{var p=MusicProtocol.Chunk.CODEC.decode(buffer);client.execute(()->ClientMusicNetwork.chunk(p));});
  ClientPlayNetworking.registerGlobalReceiver(OpenMusicScreenPayload.TYPE.id(),(client,handler,buffer,sender)->{OpenMusicScreenPayload.CODEC.decode(buffer);client.execute(()->client.setScreen(MusicDiscsScreen.fromServerCommand(client.screen)));});
 }
 public static boolean canSend(PacketPayload.Type<?> type) {return ClientPlayNetworking.canSend(type.id());}
 public static void send(PacketPayload payload) {ClientPlayNetworking.send(payload.type().id(),FabricNetworking.encode(payload));}
 private FabricClientPackets() {}
}
