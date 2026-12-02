package fr.zazac1.mp3musicdiscs.mixin;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTables;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/** Prepare actual table JSON before Forge and CLT decode it; synthetic pool decoding stays untouched. */
@Mixin(value=ForgeHooks.class,remap=false)
public abstract class ForgeLootTableInputMixin {
 @ModifyVariable(method="loadLootTable",at=@At("HEAD"),argsOnly=true,remap=false)
 private static JsonElement custommusicdisc$prepare(JsonElement value,Gson gson,ResourceLocation id,JsonElement original,boolean custom,LootTables manager) {
  // CLT decodes synthetic single-pool wrappers with no resource-table manager.
  return manager==null ? value : fr.zazac1.mp3musicdiscs.LootInjection.prepare(id,value);
 }
}
