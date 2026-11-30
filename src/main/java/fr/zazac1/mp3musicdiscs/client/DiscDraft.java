package fr.zazac1.mp3musicdiscs.client;

import com.google.gson.Gson;

import fr.zazac1.mp3musicdiscs.DiscDefinition;

/** Apply editable fields only, preserving concurrent audio-conversion results. */
final class DiscDraft {
    private static final Gson JSON = new Gson();

    static <T> T copy(T value, Class<T> type) {
        return JSON.fromJson(JSON.toJson(value), type);
    }

    static DiscDefinition copy(DiscDefinition disc) {
        return copy(disc, DiscDefinition.class);
    }

    static String state(DiscDefinition disc) {
        return JSON.toJson(new Object[] {disc.name, disc.description, disc.appearance, disc.loot});
    }

    static void apply(DiscDefinition source, DiscDefinition target) {
        DiscDefinition copy = copy(source);
        target.name = copy.name;
        target.description = copy.description;
        target.appearance = copy.appearance;
        target.loot = copy.loot;
    }

    private DiscDraft() {}
}
