package fr.zazac1.mp3musicdiscs.mixin;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(JukeboxBlockEntity.class)
public interface JukeboxPlaybackAccess {
 @Accessor("tickCount") long custommusicdisc$ticks();
 @Accessor("recordStartedTick") long custommusicdisc$start();
 @Accessor("isPlaying") boolean custommusicdisc$isPlaying();
 @Accessor("isPlaying") void custommusicdisc$setPlaying(boolean value);
}
