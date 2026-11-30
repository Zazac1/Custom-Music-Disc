package fr.zazac1.mp3musicdiscs;
final class RuntimeInfo {
    static String version(String id) {
        var mods=net.minecraftforge.fml.ModList.get();
        return mods==null?"development":mods.getModContainerById(id).map(c->c.getModInfo().getVersion().toString()).orElse("unknown");
    }
    private RuntimeInfo() {}
}
