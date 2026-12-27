package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscStacks;
import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

public final class Mp3MusicDiscsClient implements net.fabricmc.api.ClientModInitializer {
    static void refreshInventoryAppearance(DiscDefinition disc) {
        if (fr.zazac1.mp3musicdiscs.DiscLibrary.remoteEditing()) return;
        Minecraft client = Minecraft.getInstance();
        var server = client.getSingleplayerServer();
        if (server != null)
            server.execute(() -> {
                var current = fr.zazac1.mp3musicdiscs.DiscLibrary.find(disc.id);
                if (current == null) return;
                for (var player : server.getPlayerList().getPlayers()) {
                    for (var stack : player.getInventory().items)
                        if (DiscStacks.id(stack).equals(disc.id))
                            DiscStacks.applyAppearance(stack, current);
                    if (DiscStacks.id(player.getOffhandItem()).equals(disc.id))
                        DiscStacks.applyAppearance(player.getOffhandItem(), current);
                }
            });
        if (client.player == null) return;
        if (DiscStacks.id(client.player.getOffhandItem()).equals(disc.id))
            DiscStacks.applyAppearance(client.player.getOffhandItem(), disc);
        for (net.minecraft.world.item.ItemStack stack :
                client.player.getInventory().items) {
            if (DiscStacks.id(stack).equals(disc.id)) DiscStacks.applyAppearance(stack, disc);
        }
    }

    @Override public void onInitializeClient() {
        FabricClientPackets.initialize(); ClientMusicNetwork.initialize();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(GuideLauncher::tick); PaintedDiscRenderer.install();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client->{
            if(!texturesReady && client.screen!=null && client.getOverlay()==null) {
                texturesReady=true; MusicSprites.registerTextures(client.getTextureManager());
            }
        });
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player,world,hand)->{
            if(world.isClientSide() && player.getItemInHand(hand).is(Mp3MusicDiscsMod.EMPTY_MUSIC_DISC)) {
                Minecraft.getInstance().setScreen(new DiscSelectionScreen(null,player,hand));
                return net.minecraft.world.InteractionResultHolder.success(player.getItemInHand(hand));
            }
            return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
        });
    }
    private static boolean texturesReady;
}
