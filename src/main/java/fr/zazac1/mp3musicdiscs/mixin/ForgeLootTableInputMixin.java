package fr.zazac1.mp3musicdiscs.mixin;

import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.loot.LootTableManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Prepare only resource JSON; CLT's later synthetic decoding must not inject our pool again. */
@Mixin(LootTableManager.class)
public abstract class ForgeLootTableInputMixin {
    @ModifyVariable(method="apply(Ljava/util/Map;Lnet/minecraft/resources/IResourceManager;Lnet/minecraft/profiler/IProfiler;)V",at=@At("HEAD"),argsOnly=true)
    private Map<ResourceLocation,JsonElement> custommusicdisc$prepare(Map<ResourceLocation,JsonElement> resources) {
        Map<ResourceLocation,JsonElement> prepared=new LinkedHashMap<>();
        resources.forEach((id,json)->prepared.put(id,fr.zazac1.mp3musicdiscs.LootInjection.prepare(id,json)));
        return prepared;
    }
}
