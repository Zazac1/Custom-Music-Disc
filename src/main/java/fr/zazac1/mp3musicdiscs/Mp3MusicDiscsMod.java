package fr.zazac1.mp3musicdiscs;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.Hand;
import net.minecraft.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.registries.DeferredRegister;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;
@Mod(Mp3MusicDiscsMod.MOD_ID)
public final class Mp3MusicDiscsMod {
    public static final String MOD_ID="mp3musicdiscs";
    public static final Logger LOGGER=LogManager.getLogger(MOD_ID);
    public static final SoundEvent PLACEHOLDER_SOUND=new SoundEvent(new ResourceLocation(MOD_ID,"music_disc_placeholder"));
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ITEMS,MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS,MOD_ID);
    public static final net.minecraft.loot.LootFunctionType DISC_COUNT_FUNCTION = Registry.register(
            Registry.LOOT_FUNCTION_TYPE,new ResourceLocation(MOD_ID,"disc_count"),
            new net.minecraft.loot.LootFunctionType(new DiscCountFunction.Serializer()));
    public static final net.minecraftforge.fml.RegistryObject<Item> CUSTOM_MUSIC_DISC=
            ITEMS.register("custom_music_disc",()->new CustomMusicDiscItem(new Item.Properties().stacksTo(1)));
    public static final net.minecraftforge.fml.RegistryObject<Item> EMPTY_MUSIC_DISC=
            ITEMS.register("empty_music_disc",()->new BlankMusicDiscItem(new Item.Properties().tab(net.minecraft.item.ItemGroup.TAB_MISC).stacksTo(1)));
    static { SOUNDS.register("music_disc_placeholder",()->PLACEHOLDER_SOUND); }
    public Mp3MusicDiscsMod() {
        IEventBus bus=net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus); SOUNDS.register(bus);
        ForgeNetworking.initialize(); LegacyJukeboxInventory.initialize();
        WorldDiscAssignments.initialize(); LootInjection.initialize(); MusicServerNetwork.initialize();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event)-> {
            var command=event.getDispatcher().register(Commands.literal("custommusicdisc")
                .requires(DiscEditorPermissions::editorSource)
                                    .then(DiscPermissionCommands.node())
                .executes(context->openMusicScreen(context.getSource())));
            event.getDispatcher().register(Commands.literal("mp3musicdiscs").requires(command.getRequirement()).executes(command.getCommand()).redirect(command));
        });
        if(FMLEnvironment.dist==Dist.CLIENT) fr.zazac1.mp3musicdiscs.client.Mp3MusicDiscsClient.initialize(bus);
        LOGGER.info("Custom Music Disc Forge 1.16.5 initialized.");
    }
    static void select(ServerPlayerEntity player,DiscSelectionPayload payload) {
        if(player==null)return;
        Hand hand=payload.offHand()?Hand.OFF_HAND:Hand.MAIN_HAND;
        if(player.getItemInHand(hand).getItem()!=EMPTY_MUSIC_DISC.get())return;
        DiscLibrary.get().stream().filter(d->d.id.equals(payload.discId())&&d.isPlayable()).findFirst()
            .ifPresent(d->player.setItemInHand(hand,DiscStacks.create(d)));
    }
    private static int openMusicScreen(CommandSource source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        if(!MusicServerNetwork.supported(player)) { source.sendFailure(fr.zazac1.mp3musicdiscs.Texts.literal("Custom Music Disc must also be installed on your client.")); return 0; }
        MusicServerNetwork.openEditor(player);source.sendSuccess(fr.zazac1.mp3musicdiscs.Texts.literal("Opening Custom Music Disc..."),false);return Command.SINGLE_SUCCESS;
    }
}
