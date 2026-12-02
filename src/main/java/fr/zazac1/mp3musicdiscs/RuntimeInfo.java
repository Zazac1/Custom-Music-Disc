package fr.zazac1.mp3musicdiscs;
final class RuntimeInfo {
 static String version(String id) {return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(id).map(c->c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");}
 private RuntimeInfo() {}
}
