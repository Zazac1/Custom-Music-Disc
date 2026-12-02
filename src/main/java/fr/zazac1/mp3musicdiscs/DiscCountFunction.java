package fr.zazac1.mp3musicdiscs;
import com.google.gson.*;
import net.minecraft.util.JSONUtils;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootContext;
import net.minecraft.loot.LootFunction;
import net.minecraft.loot.LootFunctionType;
import net.minecraft.loot.conditions.ILootCondition;
/** 1.20.1 set_count clamps to the item's stack size. Retain a bounded count and let the table split stacks. */
public final class DiscCountFunction extends LootFunction {
 private final int minimum,maximum;
 private DiscCountFunction(ILootCondition[] conditions,int minimum,int maximum) {
  super(conditions);this.minimum=Maths.clamp(minimum,1,64);this.maximum=Maths.clamp(maximum,this.minimum,64);
 }
 @Override public LootFunctionType getType() {return Mp3MusicDiscsMod.DISC_COUNT_FUNCTION;}
 @Override public ItemStack run(ItemStack stack,LootContext context) {
  if(stack.getItem()==Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get()) stack.setCount(minimum+context.getRandom().nextInt(maximum-minimum+1));
  return stack;
 }
 public static final class Serializer extends LootFunction.Serializer<DiscCountFunction> {
  @Override public void serialize(JsonObject json,DiscCountFunction function,JsonSerializationContext context) {
   super.serialize(json,function,context);json.addProperty("min",function.minimum);json.addProperty("max",function.maximum);
  }
  @Override public DiscCountFunction deserialize(JsonObject json,JsonDeserializationContext context,ILootCondition[] conditions) {
   return new DiscCountFunction(conditions,JSONUtils.getAsInt(json,"min",1),JSONUtils.getAsInt(json,"max",1));
  }
 }
}
