package fr.zazac1.mp3musicdiscs.client;
import fr.zazac1.mp3musicdiscs.MusicProtocol;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
/** Client-only packet actions; common registration must not resolve Screen on a dedicated server. */
public final class NeoClientPackets {
 public static void message(MusicProtocol.Message payload) {ClientMusicNetwork.message(payload);}
 public static void chunk(MusicProtocol.Chunk payload) {ClientMusicNetwork.chunk(payload);}
 public static void open() {
  var client=Minecraft.getInstance();
  client.gui.setScreen(MusicDiscsScreen.fromServerCommand(client.gui.screen()));
 }
 public static void send(CustomPacketPayload payload) {net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload);}
 public static boolean canSend(CustomPacketPayload.Type<?> type) {
  var connection=Minecraft.getInstance().getConnection();
  return connection!=null && connection.hasChannel(type);
 }
}
