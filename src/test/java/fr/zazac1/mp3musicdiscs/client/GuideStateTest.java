package fr.zazac1.mp3musicdiscs.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class GuideStateTest {
    @TempDir Path root;

    @Test void resumesOnlyInThisInstanceAndDoesNotResetOnUpdate() throws Exception {
        var state = new GuideState(root);
        assertEquals(0, state.step());
        state.step(5);
        assertEquals(5, new GuideState(root).step());
        assertEquals(0, new GuideState(root.resolve("second")).step());
        state.step(8);
        assertEquals(8, new GuideState(root).step());
        state.step(0);
        assertEquals(0, new GuideState(root).step());
    }

    @Test void offersEachFingerprintOnceUnlessDeferredOrUpdated() throws Exception {
        var state = new GuideState(root);
        assertTrue(state.scan(true).isEmpty());
        Path packs = Files.createDirectory(root.resolve("modpacks"));
        Path first = fr.zazac1.mp3musicdiscs.Java8.writeString(packs.resolve("a.zip"), "one");
        Path copy = Files.copy(first, packs.resolve("copy.ZIP"));
        fr.zazac1.mp3musicdiscs.Java8.writeString(packs.resolve("b.zip"), "two");
        fr.zazac1.mp3musicdiscs.Java8.writeString(packs.resolve("readme.txt"), "not a pack");
        var found = state.scan(true);
        assertEquals(2, found.size());
        assertFalse(Files.exists(root.resolve("guide.properties")));
        state.decide(found.get(0).hash(), "declined");
        state.decide(found.get(1).hash(), "later");
        var restart = new GuideState(root);
        assertEquals(1, restart.scan(true).size());
        restart.decide(found.get(1).hash(), "installed");
        assertTrue(restart.scan(true).isEmpty());
        assertEquals(2, restart.scan(false).size());
        fr.zazac1.mp3musicdiscs.Java8.writeString(copy, "updated");
        assertEquals(copy, restart.scan(true).get(0).file());
        assertEquals(3, restart.scan(false).size());
    }

    @Test void englishAndFrenchGuideKeysAndParametersMatch() throws Exception {
        var keys = new java.util.TreeMap<String, Long>();
        for (String language : new String[]{"en_us", "fr_fr"}) {
            try (var in = getClass().getResourceAsStream("/assets/mp3musicdiscs/lang/" + language + ".json")) {
                var translations = fr.zazac1.mp3musicdiscs.MusicProtocol.object(
                        new String(fr.zazac1.mp3musicdiscs.Java8.readAllBytes(in), java.nio.charset.StandardCharsets.UTF_8));
                var current = new java.util.TreeMap<String, Long>();
                for (var entry : translations.entrySet()) {
                    String key = entry.getKey();
                    if (key.matches("mp3musicdiscs[.](guide|pack|share|remote)[.].+")) {
                        String value = entry.getValue().getAsString();
                        assertFalse(fr.zazac1.mp3musicdiscs.Java8.isBlank(value), key);
                        current.put(key, value.chars().filter(c -> c == '%').count());
                    }
                }
                for (int step = 1; step <= 8; step++)
                    assertTrue(current.containsKey("mp3musicdiscs.guide.step." + step));
                if (keys.isEmpty()) keys.putAll(current);
                else assertEquals(keys, current);
            }
        }
    }
}
