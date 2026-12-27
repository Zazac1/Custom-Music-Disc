package fr.zazac1.mp3musicdiscs;
@net.minecraftforge.fml.common.Mod("cmd_deep_audit")
public final class ForgeAuditMod {
 public ForgeAuditMod() {
  if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
   new fr.zazac1.mp3musicdiscs.client.DeepClientAudit().onInitializeClient();
   new fr.zazac1.mp3musicdiscs.client.ColdPaintAudit().onInitializeClient();
   new fr.zazac1.mp3musicdiscs.client.GuideAudit().onInitializeClient();
  } else new DeepServerAudit().onInitialize();
 }
}
