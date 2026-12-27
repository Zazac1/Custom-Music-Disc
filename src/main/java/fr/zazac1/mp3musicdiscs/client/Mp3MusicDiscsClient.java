package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscStacks;
import fr.zazac1.mp3musicdiscs.Mp3MusicDiscsMod;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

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

    public static void initialize(net.neoforged.bus.api.IEventBus bus, net.neoforged.fml.ModContainer container) {
        ClientMusicNetwork.initialize();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> GuideLauncher.tick(Minecraft.getInstance()));
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (net.neoforged.neoforge.client.gui.IConfigScreenFactory)(mod,parent)->MusicDiscsScreen.fromModMenu(parent));
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event)->
            event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                private PaintedDiscRenderer renderer;
                @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if(renderer==null) renderer=new PaintedDiscRenderer(); return renderer;
                }
            },Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event)-> {
            var client=Minecraft.getInstance();
            if(!texturesReady && client.screen!=null && client.getOverlay()==null) {
                texturesReady=true; MusicSprites.registerTextures(client.getTextureManager());
            }
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event)-> {
            if(event.getLevel().isClientSide() && event.getEntity().getItemInHand(event.getHand()).is(Mp3MusicDiscsMod.EMPTY_MUSIC_DISC.get())) {
                Minecraft.getInstance().setScreen(new DiscSelectionScreen(null,event.getEntity(),event.getHand()));
                event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
    }
    private static boolean texturesReady;
}
