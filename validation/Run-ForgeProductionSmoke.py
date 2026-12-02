"""Boot the unmodified distributed JAR on a normal installed Forge dedicated server."""
from pathlib import Path
import hashlib,json,requests,shutil,subprocess,time,uuid,sys
ROOT=Path(__file__).resolve().parents[1]
JAVA='C:/Users/isaac/Documents/MyMinecraftMods/OnModrinth/CustomRecipies/validation/toolchains/jdk8u504-b01/bin/java.exe'
HOME=ROOT/'build/forge-production-server'
HOME.mkdir(parents=True,exist_ok=True)
url='https://maven.minecraftforge.net/net/minecraftforge/forge/1.16.5-36.2.42/forge-1.16.5-36.2.42-installer.jar'
installer=HOME/'forge-installer.jar'
if not installer.exists():
 response=requests.get(url,timeout=60);response.raise_for_status();installer.write_bytes(response.content)
 sha=requests.get(url+'.sha1',timeout=30);sha.raise_for_status();assert hashlib.sha1(installer.read_bytes()).hexdigest()==sha.text.strip().split()[0]
argsfile=HOME/'forge-1.16.5-36.2.42.jar'
if not argsfile.exists():
 with (HOME/'installer.log').open('w',encoding='utf-8') as log:subprocess.run([JAVA,'-jar',str(installer),'--installServer',str(HOME)],cwd=HOME,stdout=log,stderr=subprocess.STDOUT,check=True,timeout=600,creationflags=subprocess.CREATE_NO_WINDOW)
assert argsfile.exists()
if "--prepare-only" in sys.argv:
 print("Normal Forge server installation prepared",flush=True);sys.exit(0)
props=dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
jar=ROOT/'build/libs'/('custommusicdisc-'+props['mod_version']+'.jar')
mods=HOME/'mods';mods.mkdir(exist_ok=True);shutil.copy2(jar,mods/jar.name)
(HOME/'eula.txt').write_text('eula=true\n',encoding='utf-8')
(HOME/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-name=qa-world\nview-distance=2\nsimulation-distance=2\n',encoding='utf-8')
logpath=HOME/'production-smoke.log'
with logpath.open('w',encoding='utf-8') as log:
 process=subprocess.Popen([JAVA,'-Xmx1G','-jar',str(argsfile),'nogui'],cwd=HOME,stdin=subprocess.PIPE,stdout=log,stderr=subprocess.STDOUT,text=True,creationflags=subprocess.CREATE_NO_WINDOW)
 try:
  deadline=time.monotonic()+180
  while process.poll() is None:
   output=logpath.read_text(encoding='utf-8',errors='replace')
   if 'Done (' in output:
    process.stdin.write('stop\n');process.stdin.flush();break
   if time.monotonic()>deadline:raise RuntimeError('Production server did not become ready')
   time.sleep(0.5)
  code=process.wait(timeout=45)
 finally:
  if process.poll() is None:process.terminate();process.wait(timeout=15)
output=logpath.read_text(encoding='utf-8',errors='replace')
assert code==0 and 'Done (' in output and 'Saving worlds' in output and all('ThreadedAnvilChunkStorage ('+name+'): All chunks are saved' in output for name in ['qa-world','DIM-1','DIM1']),output[-5000:]
result={'loader':'Forge 36.2.42','minecraft':'1.16.5','java':'8','release_sha256':hashlib.sha256(jar.read_bytes()).hexdigest(),'normal_installed_server_boot_and_stop':'PASS','log_sha256':hashlib.sha256(logpath.read_bytes()).hexdigest(),'scope':'Clean distributed SRG JAR in mods folder; normal installer/server runtime, not userdev instrumentation.'}
file=ROOT/'validation/PORTING-PRODUCTION-SMOKE.json';file.write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8');print(json.dumps(result),flush=True)
