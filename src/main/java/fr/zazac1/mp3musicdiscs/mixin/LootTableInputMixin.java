package fr.zazac1.mp3musicdiscs.mixin;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootDataType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/** Touch resource tables before overlays; synthetic pool decoding remains untouched. */
@Mixin(LootDataType.class)
public abstract class LootTableInputMixin {
 @ModifyVariable(method="deserialize",at=@At("HEAD"),argsOnly=true)
 private JsonElement custommusicdisc$prepare(JsonElement value,ResourceLocation id,JsonElement original) {
  return (Object)this==LootDataType.TABLE ? fr.zazac1.mp3musicdiscs.LootInjection.prepare(id,value) : value;
 }
}
