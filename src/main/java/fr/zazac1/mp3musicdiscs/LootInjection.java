package fr.zazac1.mp3musicdiscs;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetCustomDataFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.UniformGenerator;

/** Applies exactly the GUI-selected placements; no vanilla table name is hard-coded. */
public final class LootInjection {
    private LootInjection() {}

    public static void initialize() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (LootTableLoadEvent event) -> {
            Identifier table = event.getName();
            // Like Custom Loot Tables, weights compete inside one pool. A separate pool for
            // each disc would guarantee every disc and make their weights ineffective.
            var pool = LootPool.lootPool().setRolls(Holder.direct(new ConstantValue(1)));
            boolean hasEntries = false;
            for (DiscDefinition disc : DiscLibrary.get()) {
                for (DiscDefinition.LootPlacement placement : disc.loot) {
                    if (placement == null
                            || !placement.enabled
                            || !placement.validChance()
                            || placement.chance_percent == 0
                            || !table.toString().equals(placement.table)) continue;
                    CompoundTag data = DiscStacks.definitionData(disc);
                    var entry =
                            LootItem.lootTableItem(Mp3MusicDiscsMod.CUSTOM_MUSIC_DISC.get())
                                    .setWeight(Math.clamp(placement.weight, 1, 10000))
                                    .apply(SetCustomDataFunction.setCustomData(data))
                                    .apply(
                                            SetComponentsFunction.setComponent(
                                                    DataComponents.CUSTOM_MODEL_DATA,
                                                    DiscStacks.appearanceData(disc)));
                    int minimum = Math.clamp(placement.min_count, 1, 64);
                    int maximum = Math.clamp(placement.max_count, minimum, 64);
                    if (minimum != 1 || maximum != 1) {
                        var count =
                                new UniformGenerator(
                                        Holder.direct(new ConstantValue(minimum)),
                                        Holder.direct(new ConstantValue(maximum)));
                        entry.apply(
                                Holder.direct(
                                        SetItemCountFunction.setCount(Holder.direct(count))
                                                .build()));
                    }
                    // A condition on the entry would change the weighted draw. Instead,
                    // cancel the selected stack after its quantity has been determined.
                    if (placement.chance_percent < 100) {
                        float miss = (100 - placement.chance_percent) / 100.0F;
                        var clear = SetItemCountFunction.setCount(Holder.direct(new ConstantValue(0)))
                                .when(Holder.direct(LootItemRandomChanceCondition.randomChance(miss).build()));
                        entry.apply(Holder.direct(clear.build()));
                    }
                    pool.add(entry);
                    hasEntries = true;
                }
            }
            if (hasEntries) event.getTable().addPool(pool.build());
        });
    }
}
