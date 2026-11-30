package fr.zazac1.mp3musicdiscs.mixin;

import fr.zazac1.mp3musicdiscs.ServerDiscPlayback;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = JukeboxBlockEntity.class, remap = false)
public abstract class JukeboxBlockEntityMixin {
    @Inject(remap = false, method = "tick", at = @At("TAIL"))
    private static void custommusicdisc$observe(
            Level level, BlockPos pos, BlockState state, JukeboxBlockEntity box, CallbackInfo ci) {
        if (level instanceof ServerLevel server) ServerDiscPlayback.observe(server, pos, box);
    }

    @Inject(remap = false, method = "setTheItem", at = @At("TAIL"))
    private void custommusicdisc$changed(ItemStack item, CallbackInfo ci) {
        var box = (JukeboxBlockEntity) (Object) this;
        if (box.getLevel() instanceof ServerLevel level)
            ServerDiscPlayback.changed(level, box.getBlockPos(), box);
    }
}
