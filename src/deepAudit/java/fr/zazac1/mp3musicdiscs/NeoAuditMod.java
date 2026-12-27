package fr.zazac1.mp3musicdiscs;
@net.neoforged.fml.common.Mod("cmd_deep_audit")
public final class NeoAuditMod {
 public NeoAuditMod() {
  if (net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT) {
   new fr.zazac1.mp3musicdiscs.client.DeepClientAudit().onInitializeClient();
   new fr.zazac1.mp3musicdiscs.client.ColdPaintAudit().onInitializeClient();
   new fr.zazac1.mp3musicdiscs.client.GuideAudit().onInitializeClient();
  } else new DeepServerAudit().onInitialize();
 }
}
