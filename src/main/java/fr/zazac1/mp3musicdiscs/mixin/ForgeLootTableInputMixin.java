package fr.zazac1.mp3musicdiscs.mixin;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.storage.loot.LootDataType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/** Prepare real resource tables before Forge/CLT overlays, without touching CLT's synthetic pool decoding. */
@Mixin(value=LootDataType.class,remap=false)
public abstract class ForgeLootTableInputMixin {
 // Forge adds this three-argument, non-SRG method to the vanilla class.
 @ModifyVariable(method="deserialize",at=@At("HEAD"),argsOnly=true,remap=false)
 private JsonElement custommusicdisc$prepare(JsonElement value,ResourceLocation id,JsonElement original,ResourceManager resources) {
  return (Object)this==LootDataType.TABLE ? fr.zazac1.mp3musicdiscs.LootInjection.prepare(id,value) : value;
 }
}
