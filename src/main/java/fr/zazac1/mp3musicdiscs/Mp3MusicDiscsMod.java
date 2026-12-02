package fr.zazac1.mp3musicdiscs;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
@Mod(Mp3MusicDiscsMod.MOD_ID)
public final class Mp3MusicDiscsMod {
    public static final String MOD_ID="mp3musicdiscs";
    public static final Logger LOGGER=LoggerFactory.getLogger(MOD_ID);
    public static final SoundEvent PLACEHOLDER_SOUND=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MOD_ID,"music_disc_placeholder"));
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,MOD_ID);
    public static final net.neoforged.neoforge.registries.DeferredHolder<Item,Item> CUSTOM_MUSIC_DISC=
            ITEMS.register("custom_music_disc",()->new CustomMusicDiscItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM,Identifier.fromNamespaceAndPath(MOD_ID,"custom_music_disc"))).stacksTo(1).jukeboxPlayable(ResourceKey.create(Registries.JUKEBOX_SONG,Identifier.fromNamespaceAndPath(MOD_ID,"custom_disc")))));
    public static final net.neoforged.neoforge.registries.DeferredHolder<Item,Item> EMPTY_MUSIC_DISC=
            ITEMS.register("empty_music_disc",()->new BlankMusicDiscItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM,Identifier.fromNamespaceAndPath(MOD_ID,"empty_music_disc"))).stacksTo(1)));
    static { SOUNDS.register("music_disc_placeholder",()->PLACEHOLDER_SOUND); }
    public Mp3MusicDiscsMod(IEventBus bus, ModContainer container) {
        ITEMS.register(bus); SOUNDS.register(bus);
        bus.addListener(NeoNetworking::register);
        bus.addListener((BuildCreativeModeTabContentsEvent event)-> {
            if (event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(EMPTY_MUSIC_DISC.get());
                for(var disc:DiscLibrary.get()) event.accept(DiscStacks.create(disc));
            }
        });
        WorldDiscAssignments.initialize(); LootInjection.initialize(); MusicServerNetwork.initialize();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event)-> {
            var command=event.getDispatcher().register(Commands.literal("custommusicdisc")
                .requires(source->event.getCommandSelection()!=Commands.CommandSelection.DEDICATED || source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                .executes(context->openMusicScreen(context.getSource())));
            event.getDispatcher().register(Commands.literal("mp3musicdiscs").requires(command.getRequirement()).executes(command.getCommand()).redirect(command));
        });
        if(FMLEnvironment.getDist()==Dist.CLIENT) fr.zazac1.mp3musicdiscs.client.Mp3MusicDiscsClient.initialize(bus,container);
        LOGGER.info("Custom Music Disc NeoForge 26.1.2 initialized.");
    }
    static void select(ServerPlayer player,DiscSelectionPayload payload) {
        InteractionHand hand=payload.offHand()?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        if(!player.getItemInHand(hand).is(EMPTY_MUSIC_DISC.get()))return;
        DiscLibrary.get().stream().filter(d->d.id.equals(payload.discId())&&d.isPlayable()).findFirst()
            .ifPresent(d->player.setItemInHand(hand,DiscStacks.create(d)));
    }
    private static int openMusicScreen(CommandSourceStack source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        if(!MusicServerNetwork.supported(player)) { source.sendFailure(Component.literal("Custom Music Disc must also be installed on your client.")); return 0; }
        MusicServerNetwork.openEditor(player);source.sendSuccess(()->Component.literal("Opening Custom Music Disc..."),false);return Command.SINGLE_SUCCESS;
    }
}
