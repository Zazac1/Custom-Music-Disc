package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscStacks;
import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ActionResultType;

public final class Mp3MusicDiscsClient  {
    static void refreshInventoryAppearance(DiscDefinition disc) {
        if (fr.zazac1.mp3musicdiscs.DiscLibrary.remoteEditing()) return;
        Minecraft client = Minecraft.getInstance();
        var server = client.getSingleplayerServer();
        if (server != null)
            server.execute(() -> {
                var current = fr.zazac1.mp3musicdiscs.DiscLibrary.find(disc.id);
                if (current == null) return;
                for (var player : server.getPlayerList().getPlayers()) {
                    for (var stack : player.inventory.items)
                        if (DiscStacks.id(stack).equals(disc.id))
                            DiscStacks.applyAppearance(stack, current);
                    if (DiscStacks.id(player.getOffhandItem()).equals(disc.id))
                        DiscStacks.applyAppearance(player.getOffhandItem(), current);
                }
            });
        if (client.player == null) return;
        if (DiscStacks.id(client.player.getOffhandItem()).equals(disc.id))
            DiscStacks.applyAppearance(client.player.getOffhandItem(), disc);
        for (net.minecraft.item.ItemStack stack :
                client.player.inventory.items) {
            if (DiscStacks.id(stack).equals(disc.id)) DiscStacks.applyAppearance(stack, disc);
        }
    }

    public static void initialize(net.minecraftforge.eventbus.api.IEventBus bus) {
        ClientMusicNetwork.initialize();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
            if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) GuideLauncher.tick(Minecraft.getInstance());
        });
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.fml.ExtensionPoint.CONFIGGUIFACTORY, () -> (client,parent) -> MusicDiscsScreen.fromModMenu(parent));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent event)-> {
            var client=Minecraft.getInstance();
            if(!texturesReady && client.screen!=null && client.getOverlay()==null) {
                texturesReady=true; MusicSprites.registerTextures(client.getTextureManager());
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event)-> {
            if(event.getWorld().isClientSide() && event.getPlayer().getItemInHand(event.getHand()).getItem()==Mp3MusicDiscsMod.EMPTY_MUSIC_DISC.get()) {
                Minecraft.getInstance().setScreen(new DiscSelectionScreen(null,event.getPlayer(),event.getHand()));
                event.setCanceled(true); event.setCancellationResult(ActionResultType.SUCCESS);
            }
        });
    }
    private static boolean texturesReady;
}
