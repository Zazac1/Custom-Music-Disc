package fr.zazac1.mp3musicdiscs;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
@Mod(Mp3MusicDiscsMod.MOD_ID)
public final class Mp3MusicDiscsMod {
    public static final String MOD_ID="mp3musicdiscs";
    public static final Logger LOGGER=LoggerFactory.getLogger(MOD_ID);
    public static final SoundEvent PLACEHOLDER_SOUND=SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD_ID,"music_disc_placeholder"));
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,MOD_ID);
    private static final DeferredRegister<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType> FUNCTIONS=DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE,MOD_ID);
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType> DISC_COUNT_FUNCTION=
            FUNCTIONS.register("disc_count",()->new net.minecraft.world.level.storage.loot.functions.LootItemFunctionType(new DiscCountFunction.Serializer()));
    public static final net.minecraftforge.registries.RegistryObject<Item> CUSTOM_MUSIC_DISC=
            ITEMS.register("custom_music_disc",()->new CustomMusicDiscItem(new Item.Properties().stacksTo(1)));
    public static final net.minecraftforge.registries.RegistryObject<Item> EMPTY_MUSIC_DISC=
            ITEMS.register("empty_music_disc",()->new BlankMusicDiscItem(new Item.Properties().stacksTo(1)));
    static { SOUNDS.register("music_disc_placeholder",()->PLACEHOLDER_SOUND); }
    public Mp3MusicDiscsMod() {
        IEventBus bus=net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus); SOUNDS.register(bus); FUNCTIONS.register(bus);
        ForgeNetworking.initialize();
        bus.addListener((BuildCreativeModeTabContentsEvent event)-> {
            if (event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(EMPTY_MUSIC_DISC.get());
                for(var disc:DiscLibrary.get()) event.accept(DiscStacks.create(disc));
            }
        });
        WorldDiscAssignments.initialize(); LootInjection.initialize(); MusicServerNetwork.initialize();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event)-> {
            var command=event.getDispatcher().register(Commands.literal("custommusicdisc")
                .requires(DiscEditorPermissions::editorSource)
                                    .then(DiscPermissionCommands.node())
                .executes(context->openMusicScreen(context.getSource())));
            event.getDispatcher().register(Commands.literal("mp3musicdiscs").requires(command.getRequirement()).executes(command.getCommand()).redirect(command));
        });
        if(FMLEnvironment.dist==Dist.CLIENT) fr.zazac1.mp3musicdiscs.client.Mp3MusicDiscsClient.initialize(bus);
        LOGGER.info("Custom Music Disc Forge 1.20.1 initialized.");
    }
    static void select(ServerPlayer player,DiscSelectionPayload payload) {
        if(player==null)return;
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
