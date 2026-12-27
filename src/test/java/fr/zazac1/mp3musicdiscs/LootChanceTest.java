package fr.zazac1.mp3musicdiscs;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

class LootChanceTest {
    @Test
    void missingChanceUsesNewDefaultRegardlessOfWeight() {
        var placement = new Gson().fromJson("{\"weight\":999}", DiscDefinition.LootPlacement.class);
        assertEquals(999, placement.weight);
        assertEquals(10, placement.chance_percent);
    }

    @Test
    void acceptsOnlyPercentagesIncludingBothEndpoints() {
        var placement = new DiscDefinition.LootPlacement();
        for (int percent : new int[] {-1, 0, 1, 50, 99, 100, 101}) {
            placement.chance_percent = percent;
            assertEquals(percent >= 0 && percent <= 100, placement.validChance());
        }
    }
}
