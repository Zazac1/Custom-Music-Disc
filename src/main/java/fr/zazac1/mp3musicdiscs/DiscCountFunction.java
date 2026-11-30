package fr.zazac1.mp3musicdiscs;
import com.google.gson.*;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.*;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
/** 1.20.1 set_count clamps to the item's stack size. Retain a bounded count and let the table split stacks. */
public final class DiscCountFunction extends LootItemConditionalFunction {
 private final int minimum,maximum;
 private DiscCountFunction(LootItemCondition[] conditions,int minimum,int maximum) {
  super(conditions);this.minimum=Maths.clamp(minimum,1,64);this.maximum=Maths.clamp(maximum,this.minimum,64);
 }
 @Override public LootItemFunctionType getType() {return Mp3MusicDiscsMod.DISC_COUNT_FUNCTION.get();}
 @Override public ItemStack run(ItemStack stack,LootContext context) {
  if(stack.is(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get())) stack.setCount(minimum+context.getRandom().nextInt(maximum-minimum+1));
  return stack;
 }
 public static final class Serializer extends LootItemConditionalFunction.Serializer<DiscCountFunction> {
  @Override public void serialize(JsonObject json,DiscCountFunction function,JsonSerializationContext context) {
   super.serialize(json,function,context);json.addProperty("min",function.minimum);json.addProperty("max",function.maximum);
  }
  @Override public DiscCountFunction deserialize(JsonObject json,JsonDeserializationContext context,LootItemCondition[] conditions) {
   return new DiscCountFunction(conditions,GsonHelper.getAsInt(json,"min",1),GsonHelper.getAsInt(json,"max",1));
  }
 }
}
