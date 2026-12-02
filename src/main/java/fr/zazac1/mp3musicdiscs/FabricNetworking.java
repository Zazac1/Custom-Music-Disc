package fr.zazac1.mp3musicdiscs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
/** Fabric 1.20.1 channels retain the bounded, server-authoritative wire format. */
public final class FabricNetworking {
 public static void initialize() {
  ServerPlayNetworking.registerGlobalReceiver(MusicProtocol.Message.TYPE.id(),(server,player,handler,buffer,sender)->{var p=MusicProtocol.Message.CODEC.decode(buffer);server.execute(()->MusicServerNetwork.message(player,p));});
  ServerPlayNetworking.registerGlobalReceiver(MusicProtocol.Chunk.TYPE.id(),(server,player,handler,buffer,sender)->{var p=MusicProtocol.Chunk.CODEC.decode(buffer);server.execute(()->MusicServerNetwork.chunk(player,p));});
  ServerPlayNetworking.registerGlobalReceiver(DiscSelectionPayload.TYPE.id(),(server,player,handler,buffer,sender)->{var p=DiscSelectionPayload.CODEC.decode(buffer);server.execute(()->Mp3MusicDiscsMod.select(player,p));});
 }
 public static boolean serverCanSend(ServerPlayer player,PacketPayload.Type<?> type) {return player!=null&&ServerPlayNetworking.canSend(player,type.id());}
 public static void send(ServerPlayer player,PacketPayload payload) {ServerPlayNetworking.send(player,payload.type().id(),encode(payload));}
 public static FriendlyByteBuf encode(PacketPayload payload) {
  var buffer=PacketByteBufs.create();
  if(payload instanceof MusicProtocol.Message p) MusicProtocol.Message.CODEC.encode(buffer,p);
  else if(payload instanceof MusicProtocol.Chunk p) MusicProtocol.Chunk.CODEC.encode(buffer,p);
  else if(payload instanceof DiscSelectionPayload p) DiscSelectionPayload.CODEC.encode(buffer,p);
  else if(payload instanceof OpenMusicScreenPayload p) OpenMusicScreenPayload.CODEC.encode(buffer,p);
  else throw new IllegalArgumentException("Unknown music payload");
  return buffer;
 }
 public static boolean clientCanSend(PacketPayload.Type<?> type) {return fr.zazac1.mp3musicdiscs.client.FabricClientPackets.canSend(type);}
 public static void send(PacketPayload payload) {fr.zazac1.mp3musicdiscs.client.FabricClientPackets.send(payload);}
 private FabricNetworking() {}
}
