"""Prepare isolated Forge tests of a built, SRG-reobfuscated release via ForgeGradle remapping."""
from pathlib import Path
import argparse,hashlib,json,os,shutil,subprocess,zipfile
ROOT=Path(__file__).resolve().parents[1]
JAVA_HOME='C:/Program Files/Java/jdk-17'
def hashfile(path):return hashlib.sha256(path.read_bytes()).hexdigest()
def stage(name,source):
 digest=hashfile(source)
 folder=ROOT/'build/qa-release-repo/cmdqa'/name/digest;folder.mkdir(parents=True,exist_ok=True)
 shutil.copy2(source,folder/(name+'-'+digest+'.jar'))
 (folder/(name+'-'+digest+'.pom')).write_text('<project><modelVersion>4.0.0</modelVersion><groupId>cmdqa</groupId><artifactId>'+name+'</artifactId><version>'+digest+'</version></project>',encoding='utf-8')
 return digest

def bundle(document):
 source=Path(document['runtime_artifact']['path'])
 assert hashfile(source)==document['runtime_artifact']['sha256']
 output=ROOT/'build/qa-bundle'/('custommusicdisc-'+props()['mod_version']+'-audit.jar');output.parent.mkdir(parents=True,exist_ok=True)
 suffix='\n[[mods]]\nmodId="cmd_deep_audit"\nversion="1.0.0"\ndisplayName="Isolated regression instrumentation"\n[[dependencies.cmd_deep_audit]]\nmodId="mp3musicdiscs"\nmandatory=true\nversionRange="[1.1.2,)"\nordering="AFTER"\nside="BOTH"\n'
 with zipfile.ZipFile(source) as original,zipfile.ZipFile(output,'w',zipfile.ZIP_DEFLATED) as result:
  for item in original.infolist():
   data=original.read(item.filename)
   if item.filename=='META-INF/mods.toml':data+=suffix.encode()
   result.writestr(item,data)
  for base in [ROOT/'build/classes/java/deepAudit',ROOT/'src/deepAudit/resources']:
   for path in base.rglob('*'):
    if path.is_file():
     name=path.relative_to(base).as_posix();assert name not in original.namelist(),name;result.write(path,name)
 with zipfile.ZipFile(source) as original,zipfile.ZipFile(output) as result:
  names=[n for n in original.namelist() if n.endswith('.class')]
  assert all(original.read(n)==result.read(n) for n in names)
 document['bundle']={'path':str(output),'sha256':hashfile(output)}
 proof={'release_sha256':document['artifact']['sha256'],'forgegradle_runtime_sha256':hashfile(source),'bundle_sha256':hashfile(output),'transformed_production_classes_unchanged':len(names)}
 (output.parent/'PROVENANCE.json').write_text(json.dumps(proof,indent=2)+'\n',encoding='utf-8')
 return document

def props():return dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))

def prepare(companions=False,build=True,recipe_jar=None):
 os.environ['JAVA_HOME']=JAVA_HOME
 if build:subprocess.run([str(ROOT/'gradlew.bat'),'build','compileDeepAuditJava','--no-daemon','--console=plain'],cwd=ROOT,check=True)
 project=ROOT/'build'/('deep-server-companions-project' if companions else 'deep-server-project');project.mkdir(parents=True,exist_ok=True)
 for source,target in [('validation/forge-audit.gradle','build.gradle'),('settings.gradle','settings.gradle'),('gradle.properties','gradle.properties')]:shutil.copy2(ROOT/source,project/target)
 java=project/'src/main/java/fr/zazac1/qa/Bootstrap.java';java.parent.mkdir(parents=True,exist_ok=True)
 java.write_text('package fr.zazac1.qa; @net.minecraftforge.fml.common.Mod("cmd_qa_bootstrap") public final class Bootstrap {}',encoding='utf-8')
 meta=project/'src/main/resources/META-INF/mods.toml';meta.parent.mkdir(parents=True,exist_ok=True)
 meta.write_text('modLoader="javafml"\nloaderVersion="[36,)"\nlicense="MIT"\n[[mods]]\nmodId="cmd_qa_bootstrap"\nversion="1.0.0"\ndisplayName="Isolated audit launcher"\n',encoding='utf-8')
 (project/'src/main/resources/pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':6,'description':'Isolated audit launcher resources'}}),encoding='utf-8')
 release=ROOT/'build/libs'/('custommusicdisc-'+props()['mod_version']+'.jar')
 import tomllib
 with zipfile.ZipFile(release) as archive:
  meta=tomllib.loads(archive.read('META-INF/mods.toml').decode())
  assert next(d for d in meta['dependencies']['mp3musicdiscs'] if d['modId']=='minecraft')['versionRange']=='['+props()['minecraft_version']+']'

 args=[str(ROOT/'gradlew.bat'),'-p',str(project),'exportQaLaunch','-PqaLaunchFile=qa-launch-'+('companions' if companions else 'candidate')+'.json','-PqaDigest='+stage('custommusicdisc',release),'--no-daemon','--console=plain']
 if companions:
  args+=['-PqaCompanions','-PqaLootDigest='+stage('customloottables',ROOT.parent.parent/'CustomLootTables/Forge_1.16.5/build/libs/customloottables-1.2.6+1.16.5.jar'),'-PqaRecipeDigest='+stage('customrecipe',Path(recipe_jar).resolve() if recipe_jar else ROOT.parent.parent/'CustomRecipies/Forge_1.16.5/build/libs/customrecipe-1.5.5+1.16.5.jar')]
 subprocess.run(args,cwd=ROOT,check=True)
 launch=project/('qa-launch-'+('companions' if companions else 'candidate')+'.json')
 document=bundle(json.loads(launch.read_text(encoding='utf-8')))
 launch.write_text(json.dumps(document,indent=2),encoding='utf-8')
 shutil.copy2(launch,project/('qa-launch-paint-'+('companions' if companions else 'patched')+'.json'))
 print(json.dumps({'ready':str(launch),'release':document['artifact'],'runtime':document['runtime_artifact']}),flush=True)
if __name__=='__main__':
 parser=argparse.ArgumentParser();parser.add_argument('--companions',action='store_true');parser.add_argument('--skip-build',action='store_true');parser.add_argument('--recipe-jar',help='Explicit isolated companion candidate; never treated as an official release');args=parser.parse_args();prepare(args.companions,not args.skip_build,args.recipe_jar)
