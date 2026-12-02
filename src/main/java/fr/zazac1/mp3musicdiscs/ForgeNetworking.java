package fr.zazac1.mp3musicdiscs;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.*;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import java.util.function.Supplier;
/** Native Forge transport; wire bounds and authority are shared with the modern builds. */
public final class ForgeNetworking {
 private static final String VERSION="1";
 private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(Mp3MusicDiscsMod.MOD_ID,"main"),()->VERSION,ForgeNetworking::accepts,ForgeNetworking::accepts);
 private static boolean accepts(String value) {return VERSION.equals(value)||NetworkRegistry.ABSENT.equals(value)||NetworkRegistry.ACCEPTVANILLA.equals(value);}
 public static void initialize() {
  CHANNEL.registerMessage(0,MusicProtocol.Message.class,(p,b)->MusicProtocol.Message.CODEC.encode(b,p),MusicProtocol.Message.CODEC::decode,ForgeNetworking::message);
  CHANNEL.registerMessage(1,MusicProtocol.Chunk.class,(p,b)->MusicProtocol.Chunk.CODEC.encode(b,p),MusicProtocol.Chunk.CODEC::decode,ForgeNetworking::chunk);
  CHANNEL.registerMessage(2,DiscSelectionPayload.class,(p,b)->DiscSelectionPayload.CODEC.encode(b,p),DiscSelectionPayload.CODEC::decode,(p,s)->{
   var c=s.get();c.enqueueWork(()->Mp3MusicDiscsMod.select(c.getSender(),p));c.setPacketHandled(true);
  },java.util.Optional.of(NetworkDirection.PLAY_TO_SERVER));
  CHANNEL.registerMessage(3,OpenMusicScreenPayload.class,(p,b)->OpenMusicScreenPayload.CODEC.encode(b,p),OpenMusicScreenPayload.CODEC::decode,(p,s)->{
   var c=s.get();c.enqueueWork(fr.zazac1.mp3musicdiscs.client.ForgeClientPackets::open);c.setPacketHandled(true);
  },java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 }
 private static void message(MusicProtocol.Message p,Supplier<NetworkEvent.Context> supplier) {
  var c=supplier.get();
  if(c.getDirection()!=NetworkDirection.PLAY_TO_SERVER&&c.getDirection()!=NetworkDirection.PLAY_TO_CLIENT) {c.setPacketHandled(true);return;}
  c.enqueueWork(()->{if(c.getDirection()==NetworkDirection.PLAY_TO_SERVER) {if(c.getSender()!=null) MusicServerNetwork.message(c.getSender(),p);} else fr.zazac1.mp3musicdiscs.client.ForgeClientPackets.message(p);});c.setPacketHandled(true);
 }
 private static void chunk(MusicProtocol.Chunk p,Supplier<NetworkEvent.Context> supplier) {
  var c=supplier.get();
  if(c.getDirection()!=NetworkDirection.PLAY_TO_SERVER&&c.getDirection()!=NetworkDirection.PLAY_TO_CLIENT) {c.setPacketHandled(true);return;}
  c.enqueueWork(()->{if(c.getDirection()==NetworkDirection.PLAY_TO_SERVER) {if(c.getSender()!=null) MusicServerNetwork.chunk(c.getSender(),p);} else fr.zazac1.mp3musicdiscs.client.ForgeClientPackets.chunk(p);});c.setPacketHandled(true);
 }
 public static boolean serverCanSend(ServerPlayerEntity player,PacketPayload.Type<?> type) {return player!=null&&CHANNEL.isRemotePresent(player.connection.connection);}
 public static void send(ServerPlayerEntity player,PacketPayload payload) {CHANNEL.send(PacketDistributor.PLAYER.with(()->player),payload);}
 public static boolean clientCanSend(PacketPayload.Type<?> type) {return fr.zazac1.mp3musicdiscs.client.ForgeClientPackets.canSend(type);}
 public static boolean channelPresent(net.minecraft.network.NetworkManager connection) {return CHANNEL.isRemotePresent(connection);}
 public static void send(PacketPayload payload) {CHANNEL.sendToServer(payload);}
}
