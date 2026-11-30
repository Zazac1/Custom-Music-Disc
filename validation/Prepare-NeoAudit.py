"""Build test-only instrumentation without replacing any production class bytes."""
from pathlib import Path
import argparse,hashlib,json,os,shutil,subprocess,zipfile
ROOT=Path(__file__).resolve().parents[1]
def prepare_bundle():
 props=dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
 source=ROOT/'build/libs'/('custommusicdisc-'+props['mod_version']+'.jar')
 bundle=ROOT/'build/qa-bundle'/('custommusicdisc-'+props['mod_version']+'-audit.jar');bundle.parent.mkdir(parents=True,exist_ok=True)
 suffix='\n[[mods]]\nmodId="cmd_deep_audit"\nversion="1.0.0"\ndisplayName="Isolated regression instrumentation"\n[[dependencies.cmd_deep_audit]]\nmodId="mp3musicdiscs"\ntype="required"\nversionRange="[1.1.2,)"\nordering="AFTER"\nside="BOTH"\n'
 with zipfile.ZipFile(source) as original,zipfile.ZipFile(bundle,'w',zipfile.ZIP_DEFLATED) as result:
  assert not any('Audit' in name or 'QaEvidence' in name for name in original.namelist())
  for item in original.infolist():
   data=original.read(item.filename)
   if item.filename=='META-INF/neoforge.mods.toml':data+=suffix.encode()
   result.writestr(item,data)
  for path in (ROOT/'src/deepAudit/resources').rglob('*'):
   if path.is_file() and path.name!='fabric.mod.json':
    name=path.relative_to(ROOT/'src/deepAudit/resources').as_posix()
    assert name not in original.namelist(),name
    result.write(path,name)
  for path in (ROOT/'build/classes/java/deepAudit').rglob('*.class'):
   name=path.relative_to(ROOT/'build/classes/java/deepAudit').as_posix()
   assert name not in original.namelist(),name
   result.write(path,name)
 with zipfile.ZipFile(source) as original,zipfile.ZipFile(bundle) as result:
  names=[name for name in original.namelist() if name.endswith('.class')]
  assert all(original.read(name)==result.read(name) for name in names)
 proof={'source_sha256':hashlib.sha256(source.read_bytes()).hexdigest(),'bundle_sha256':hashlib.sha256(bundle.read_bytes()).hexdigest(),'production_classes_unchanged':len(names)}
 (bundle.parent/'PROVENANCE.json').write_text(json.dumps(proof,indent=2)+'\n',encoding='utf-8')
 return proof

def prepare_project(companions=False):
 project=ROOT/'build'/('deep-server-companions-project' if companions else 'deep-server-project');project.mkdir(parents=True,exist_ok=True)
 for source,target in [('validation/neoforge-audit.gradle','build.gradle'),('settings.gradle','settings.gradle'),('gradle.properties','gradle.properties')]:shutil.copy2(ROOT/source,project/target)
 java=project/'src/main/java/fr/zazac1/qa/Bootstrap.java';java.parent.mkdir(parents=True,exist_ok=True)
 java.write_text('package fr.zazac1.qa; @net.neoforged.fml.common.Mod("cmd_qa_bootstrap") public final class Bootstrap {}',encoding='utf-8')
 meta=project/'src/main/resources/META-INF/neoforge.mods.toml';meta.parent.mkdir(parents=True,exist_ok=True)
 meta.write_text('modLoader="javafml"\nloaderVersion="[4,)"\nlicense="MIT"\n[[mods]]\nmodId="cmd_qa_bootstrap"\nversion="1.0.0"\ndisplayName="Isolated audit launcher"\n',encoding='utf-8')
 candidate=ROOT/'build/deep-server-project/qa-launch-candidate.json'
 if companions and candidate.exists():
  document=json.loads(candidate.read_text())
  document['companions']=[str(ROOT.parent.parent/'CustomLootTables/NeoForge_1.21.1/build/libs/customloottables-1.2.6+1.21.1.jar'),str(ROOT.parent.parent/'CustomRecipies/NeoForge_1.21.1/build/libs/customrecipe-1.5.3+1.21.1.jar')]
  (project/'qa-launch-companions.json').write_text(json.dumps(document,indent=2),encoding='utf-8')
 else:
  args=[str(ROOT/'gradlew.bat'),'-p',str(project),'exportQaLaunch','-PqaLaunchFile=qa-launch-'+('companions' if companions else 'candidate')+'.json','--no-daemon','--console=plain']
  if companions:args.append('-PqaCompanions')
  subprocess.run(args,cwd=ROOT,check=True)
 source=project/('qa-launch-'+('companions' if companions else 'candidate')+'.json')
 shutil.copy2(source,project/('qa-launch-paint-'+('companions' if companions else 'patched')+'.json'))
if __name__=='__main__':
 parser=argparse.ArgumentParser();parser.add_argument('--companions',action='store_true');parser.add_argument('--bundle-only',action='store_true');args=parser.parse_args()
 os.environ['JAVA_HOME']='C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot'
 if not args.bundle_only:subprocess.run([str(ROOT/'gradlew.bat'),'build','compileDeepAuditJava','--no-daemon','--console=plain'],cwd=ROOT,check=True)
 print(json.dumps(prepare_bundle()),flush=True)
 if not args.bundle_only:prepare_project(args.companions)
