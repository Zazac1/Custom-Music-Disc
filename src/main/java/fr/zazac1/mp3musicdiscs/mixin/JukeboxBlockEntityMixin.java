package fr.zazac1.mp3musicdiscs.mixin;
import fr.zazac1.mp3musicdiscs.ServerDiscPlayback;
import fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.tileentity.JukeboxTileEntity;
import net.minecraft.block.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Retains the modern playback clock and restart state on non-ticking legacy jukeboxes. */
@Mixin(JukeboxTileEntity.class)
public abstract class JukeboxBlockEntityMixin extends TileEntity implements JukeboxPlaybackAccess {
 @Unique private long custommusicdisc$started;
 @Unique private boolean custommusicdisc$playing;
 protected JukeboxBlockEntityMixin(BlockPos pos,BlockState state) {super(TileEntityType.JUKEBOX);}
 public long custommusicdisc$ticks() {return level==null?0:level.getGameTime();}
 public long custommusicdisc$start() {return custommusicdisc$started;}
 public boolean custommusicdisc$isPlaying() {return custommusicdisc$playing;}
 public void custommusicdisc$setPlaying(boolean value) {custommusicdisc$playing=value;setChanged();}
 @Override public void onLoad() {
  super.onLoad();
  if(level instanceof ServerWorld server)ServerDiscPlayback.observe(server,worldPosition,(JukeboxTileEntity)(Object)this);
 }
 @Inject(method="setRecord",at=@At("TAIL"))
 private void custommusicdisc$changed(ItemStack stack,CallbackInfo callback) {
  custommusicdisc$playing=!stack.isEmpty();custommusicdisc$started=custommusicdisc$ticks();
  if(level instanceof ServerWorld server)ServerDiscPlayback.changed(server,worldPosition,(JukeboxTileEntity)(Object)this);
 }
 @Inject(method="load",at=@At("TAIL"))
 private void custommusicdisc$load(BlockState state,CompoundNBT tag,CallbackInfo callback) {
  custommusicdisc$playing=tag.contains("mp3musicdiscs:playing")?tag.getBoolean("mp3musicdiscs:playing"):!((JukeboxTileEntity)(Object)this).getRecord().isEmpty();
  custommusicdisc$started=tag.getLong("mp3musicdiscs:started");
 }
 @Inject(method="save",at=@At("TAIL"))
 private void custommusicdisc$save(CompoundNBT input,CallbackInfoReturnable<CompoundNBT> callback) {
  CompoundNBT tag=callback.getReturnValue();
  tag.putBoolean("mp3musicdiscs:playing",custommusicdisc$playing);tag.putLong("mp3musicdiscs:started",custommusicdisc$started);
 }
}
