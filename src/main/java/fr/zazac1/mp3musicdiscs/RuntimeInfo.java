package fr.zazac1.mp3musicdiscs;
final class RuntimeInfo {
    static String version(String id) {
        var mods=net.neoforged.fml.ModList.get();
        return mods==null?"development":mods.getModContainerById(id).map(c->c.getModInfo().getVersion().toString()).orElse("unknown");
    }
    private RuntimeInfo() {}
}
