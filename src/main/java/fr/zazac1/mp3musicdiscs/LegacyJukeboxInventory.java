package fr.zazac1.mp3musicdiscs;

import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MusicDiscItem;
import net.minecraft.block.JukeboxBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.JukeboxTileEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.items.IItemHandler;
import java.util.*;

/** Keeps hopper disc insertion/extraction available before vanilla added jukebox containers. */
public final class LegacyJukeboxInventory {
    private LegacyJukeboxInventory() {}
    public static void initialize() {
        MinecraftForge.EVENT_BUS.addGenericListener(TileEntity.class, LegacyJukeboxInventory::attach);
    }
    private static void attach(AttachCapabilitiesEvent<TileEntity> event) {
        if (!(event.getObject() instanceof JukeboxTileEntity box)) return;
        Map<Direction, LazyOptional<IItemHandler>> handlers = new HashMap<>();
        event.addCapability(new ResourceLocation(Mp3MusicDiscsMod.MOD_ID,"record_inventory"),new ICapabilityProvider() {
            @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
                if (capability != net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) return LazyOptional.empty();
                return handlers.computeIfAbsent(side, direction -> LazyOptional.of(() -> inventory(box,direction))).cast();
            }
        });
        event.addListener(() -> handlers.values().forEach(LazyOptional::invalidate));
    }
    private static IItemHandler inventory(JukeboxTileEntity box, Direction side) {
        return new IItemHandler() {
            public int getSlots() { return 1; }
            public ItemStack getStackInSlot(int slot) { return slot==0 ? box.getRecord().copy() : ItemStack.EMPTY; }
            public int getSlotLimit(int slot) { return 1; }
            public boolean isItemValid(int slot, ItemStack stack) { return slot==0 && stack.getItem() instanceof MusicDiscItem; }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                var level=box.getLevel();
                if (level==null || level.isClientSide || side==Direction.DOWN || !isItemValid(slot,stack)
                        || stack.isEmpty() || !box.getRecord().isEmpty()) return stack;
                ItemStack remainder=stack.copy(); remainder.shrink(1);
                if (!simulate) {
                    var state=box.getBlockState();
                    if (!(state.getBlock() instanceof JukeboxBlock jukebox)) return stack;
                    ItemStack inserted=stack.copy(); inserted.setCount(1);
                    jukebox.setRecord(level,box.getBlockPos(),state,inserted);
                    level.levelEvent(null,1010,box.getBlockPos(),Item.getId(inserted.getItem()));
                    if (level instanceof net.minecraft.world.server.ServerWorld server)
                        ServerDiscPlayback.changed(server,box.getBlockPos(),box);
                }
                return remainder;
            }
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                var level=box.getLevel();
                boolean playing=((fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess)box).custommusicdisc$isPlaying();
                if (slot!=0 || amount<=0 || level==null || level.isClientSide || (side!=null && side!=Direction.DOWN)
                        || playing || box.getRecord().isEmpty()) return ItemStack.EMPTY;
                ItemStack result=box.getRecord().copy();
                if (!simulate) {
                    box.clearContent();
                    level.setBlock(box.getBlockPos(),box.getBlockState().setValue(JukeboxBlock.HAS_RECORD,false),3);
                    level.levelEvent(null,1010,box.getBlockPos(),0);
                    box.setChanged();
                }
                return result;
            }
        };
    }
}
