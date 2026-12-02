package fr.zazac1.mp3musicdiscs;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.List;

/** Canonical catalogue construction for the Gson version bundled with legacy Minecraft. */
public final class LegacyCatalogJson {
    private LegacyCatalogJson() {}
    private static final Type ENTRIES = new TypeToken<List<MusicCatalog.Entry>>() {}.getType();
    private static final Type LOOT = new TypeToken<List<DiscDefinition.LootPlacement>>() {}.getType();
    private static final Type STRINGS = new TypeToken<List<String>>() {}.getType();
    public static Gson create() {
        return new GsonBuilder()
                .registerTypeAdapter(MusicCatalog.class, (JsonDeserializer<MusicCatalog>)(json,type,context) -> {
                    var data=json.getAsJsonObject();
                    return new MusicCatalog(text(data,"worldId"),text(data,"worldName"),
                            number(data,"revision"),data.has("canManage") && !data.get("canManage").isJsonNull() && data.get("canManage").getAsBoolean(),
                            context.deserialize(data.get("discs"),ENTRIES),context.deserialize(data.get("lootTables"),STRINGS));
                })
                .registerTypeAdapter(MusicCatalog.Entry.class, (JsonDeserializer<MusicCatalog.Entry>)(json,type,context) -> {
                    var data=json.getAsJsonObject();
                    return new MusicCatalog.Entry(text(data,"id"),text(data,"name"),text(data,"description"),
                            context.deserialize(data.get("appearance"),DiscDefinition.Appearance.class),
                            context.deserialize(data.get("loot"),LOOT),text(data,"audioHash"),number(data,"audioSize"),
                            data.has("duration") && !data.get("duration").isJsonNull()?data.get("duration").getAsDouble():0,
                            text(data,"status"));
                }).create();
    }
    private static String text(JsonObject data,String name) {
        var value=data.get(name);return value==null || value.isJsonNull()?null:value.getAsString();
    }
    private static long number(JsonObject data,String name) {
        var value=data.get(name);return value==null || value.isJsonNull()?0:value.getAsLong();
    }
}
