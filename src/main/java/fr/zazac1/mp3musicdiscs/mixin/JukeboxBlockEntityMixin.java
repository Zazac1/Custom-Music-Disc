package fr.zazac1.mp3musicdiscs.mixin;
import fr.zazac1.mp3musicdiscs.ServerDiscPlayback;
import fr.zazac1.mp3musicdiscs.JukeboxPlaybackAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retains the modern playback clock and restart state on non-ticking legacy jukeboxes. */
@Mixin(JukeboxBlockEntity.class)
public abstract class JukeboxBlockEntityMixin extends BlockEntity implements JukeboxPlaybackAccess {
 @Unique private long custommusicdisc$started;
 @Unique private boolean custommusicdisc$playing;
 protected JukeboxBlockEntityMixin(BlockPos pos,BlockState state) {super(BlockEntityType.JUKEBOX,pos,state);}
 public long custommusicdisc$ticks() {return level==null?0:level.getGameTime();}
 public long custommusicdisc$start() {return custommusicdisc$started;}
 public boolean custommusicdisc$isPlaying() {return custommusicdisc$playing;}
 public void custommusicdisc$setPlaying(boolean value) {custommusicdisc$playing=value;setChanged();}
 @Override public void onLoad() {
  super.onLoad();
  if(level instanceof ServerLevel server)ServerDiscPlayback.observe(server,worldPosition,(JukeboxBlockEntity)(Object)this);
 }
 @Inject(method="setRecord",at=@At("TAIL"))
 private void custommusicdisc$changed(ItemStack stack,CallbackInfo callback) {
  custommusicdisc$playing=!stack.isEmpty();custommusicdisc$started=custommusicdisc$ticks();
  if(level instanceof ServerLevel server)ServerDiscPlayback.changed(server,worldPosition,(JukeboxBlockEntity)(Object)this);
 }
 @Inject(method="load",at=@At("TAIL"))
 private void custommusicdisc$load(CompoundTag tag,CallbackInfo callback) {
  custommusicdisc$playing=tag.contains("mp3musicdiscs:playing")?tag.getBoolean("mp3musicdiscs:playing"):!((JukeboxBlockEntity)(Object)this).getRecord().isEmpty();
  custommusicdisc$started=tag.getLong("mp3musicdiscs:started");
 }
 @Inject(method="saveAdditional",at=@At("TAIL"))
 private void custommusicdisc$save(CompoundTag tag,CallbackInfo callback) {
  tag.putBoolean("mp3musicdiscs:playing",custommusicdisc$playing);tag.putLong("mp3musicdiscs:started",custommusicdisc$started);
 }
}
