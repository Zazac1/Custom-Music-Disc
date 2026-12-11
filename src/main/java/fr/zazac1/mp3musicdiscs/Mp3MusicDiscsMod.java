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
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
public final class Mp3MusicDiscsMod implements ModInitializer {
    public static final String MOD_ID="mp3musicdiscs";
    public static final Logger LOGGER=LoggerFactory.getLogger(MOD_ID);
    public static final SoundEvent PLACEHOLDER_SOUND=SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD_ID,"music_disc_placeholder"));
    public static final net.minecraft.world.level.storage.loot.functions.LootItemFunctionType DISC_COUNT_FUNCTION = Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE,new ResourceLocation(MOD_ID,"disc_count"),new net.minecraft.world.level.storage.loot.functions.LootItemFunctionType(new DiscCountFunction.Serializer()));
    public static final Item CUSTOM_MUSIC_DISC=Registry.register(BuiltInRegistries.ITEM,new ResourceLocation(MOD_ID,"custom_music_disc"),new CustomMusicDiscItem(new Item.Properties().stacksTo(1)));
    public static final Item EMPTY_MUSIC_DISC=Registry.register(BuiltInRegistries.ITEM,new ResourceLocation(MOD_ID,"empty_music_disc"),new BlankMusicDiscItem(new Item.Properties().stacksTo(1)));
    @Override public void onInitialize() {
        Registry.register(BuiltInRegistries.SOUND_EVENT,new ResourceLocation(MOD_ID,"music_disc_placeholder"),PLACEHOLDER_SOUND);
        FabricNetworking.initialize();
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries->{
            entries.accept(EMPTY_MUSIC_DISC);
            for(var disc:DiscLibrary.get()) entries.accept(DiscStacks.create(disc));
        });
        WorldDiscAssignments.initialize(); LootInjection.initialize(); MusicServerNetwork.initialize();
        CommandRegistrationCallback.EVENT.register((dispatcher,registryAccess,environment)->{
            var command=dispatcher.register(Commands.literal("custommusicdisc")
                .requires(DiscEditorPermissions::editorSource)
                                    .then(DiscPermissionCommands.node())
                .executes(context->openMusicScreen(context.getSource())));
            dispatcher.register(Commands.literal("mp3musicdiscs").requires(command.getRequirement()).executes(command.getCommand()).redirect(command));
        });
        LOGGER.info("Custom Music Disc Fabric 1.20.1 initialized.");
    }
    static void select(ServerPlayer player,DiscSelectionPayload payload) {
        if(player==null)return;
        InteractionHand hand=payload.offHand()?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        if(!player.getItemInHand(hand).is(EMPTY_MUSIC_DISC))return;
        DiscLibrary.get().stream().filter(d->d.id.equals(payload.discId())&&d.isPlayable()).findFirst()
            .ifPresent(d->player.setItemInHand(hand,DiscStacks.create(d)));
    }
    private static int openMusicScreen(CommandSourceStack source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        if(!MusicServerNetwork.supported(player)) { source.sendFailure(Component.literal("Custom Music Disc must also be installed on your client.")); return 0; }
        MusicServerNetwork.openEditor(player);source.sendSuccess(()->Component.literal("Opening Custom Music Disc..."),false);return Command.SINGLE_SUCCESS;
    }
}
