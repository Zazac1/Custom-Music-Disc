package fr.zazac1.mp3musicdiscs;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
/** Prepare resource JSON before Fabric and CLT overlays; replacement and empty tables remain authoritative. */
public final class LootInjection {
 public static void initialize() {}
 public static JsonElement prepare(ResourceLocation table,JsonElement original) {
  if(original==null||!original.isJsonObject()) return original;
  JsonArray entries=new JsonArray();
  for(var disc:DiscLibrary.get()) for(var placement:disc.loot) {
   if(placement==null||!placement.enabled||!table.toString().equals(placement.table)) continue;
   if (!placement.validChance() || placement.chance_percent == 0) continue;
   JsonObject entry=new JsonObject();entry.addProperty("type","minecraft:item");entry.addProperty("name","mp3musicdiscs:custom_music_disc");entry.addProperty("weight",Maths.clamp(placement.weight,1,10000));
   JsonArray functions=new JsonArray();JsonObject nbt=new JsonObject();nbt.addProperty("function","minecraft:set_nbt");nbt.addProperty("tag",DiscStacks.definitionData(disc).toString());functions.add(nbt);
   int min=Maths.clamp(placement.min_count,1,64),max=Maths.clamp(placement.max_count,min,64);
   if(min!=1||max!=1) {
    JsonObject count=new JsonObject();count.addProperty("function","mp3musicdiscs:disc_count");
    count.addProperty("min",min);count.addProperty("max",max);functions.add(count);
   }
   // Apply the miss after selection and count generation. Never reroll another disc.
   if (placement.chance_percent < 100) {
    JsonObject miss = new JsonObject();
    miss.addProperty("condition", "minecraft:random_chance");
    miss.addProperty("chance", (100 - placement.chance_percent) / 100.0F);
    JsonArray conditions = new JsonArray();
    conditions.add(miss);
    JsonObject clear = new JsonObject();
    clear.addProperty("function", "minecraft:set_count");
    clear.addProperty("count", 0);
    clear.add("conditions", conditions);
    functions.add(clear);
   }
   entry.add("functions",functions);entries.add(entry);
  }
  if(entries.isEmpty()) return original;
  JsonObject copy=original.getAsJsonObject().deepCopy();JsonArray pools=copy.has("pools")?copy.getAsJsonArray("pools"):new JsonArray();
  JsonObject pool=new JsonObject();pool.addProperty("name","mp3musicdiscs:custom_discs");pool.addProperty("rolls",1);pool.add("entries",entries);pools.add(pool);copy.add("pools",pools);return copy;
 }
 private LootInjection() {}
}
