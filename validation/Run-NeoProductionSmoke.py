"""Boot the unmodified distributed JAR on a normal installed NeoForge dedicated server."""
from pathlib import Path
import hashlib,json,requests,shutil,subprocess,time,uuid,sys
ROOT=Path(__file__).resolve().parents[1]
JAVA='C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot/bin/java.exe'
HOME=ROOT/'build/neoforge-production-server'
HOME.mkdir(parents=True,exist_ok=True)
url='https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.235/neoforge-21.1.235-installer.jar'
installer=HOME/'neoforge-installer.jar'
if not installer.exists():
 response=requests.get(url,timeout=60);response.raise_for_status();installer.write_bytes(response.content)
 sha=requests.get(url+'.sha1',timeout=30);sha.raise_for_status();assert hashlib.sha1(installer.read_bytes()).hexdigest()==sha.text.strip().split()[0]
argsfile=HOME/'libraries/net/neoforged/neoforge/21.1.235/win_args.txt'
if not argsfile.exists():
 with (HOME/'installer.log').open('w',encoding='utf-8') as log:subprocess.run([JAVA,'-jar',str(installer),'--installServer',str(HOME)],cwd=HOME,stdout=log,stderr=subprocess.STDOUT,check=True,timeout=600,creationflags=subprocess.CREATE_NO_WINDOW)
assert argsfile.exists()
if "--prepare-only" in sys.argv:
 print("Normal NeoForge server installation prepared",flush=True);sys.exit(0)
props=dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
jar=ROOT/'build/libs'/('custommusicdisc-'+props['mod_version']+'.jar')
mods=HOME/'mods';mods.mkdir(exist_ok=True)
for old in mods.glob('custommusicdisc-*.jar'):
 assert old.resolve().is_relative_to((ROOT/'build').resolve())
 if old.name!=jar.name:old.unlink()
shutil.copy2(jar,mods/jar.name)
assert {f.name for f in mods.glob('custommusicdisc-*.jar')}=={jar.name}
(HOME/'eula.txt').write_text('eula=true\n',encoding='utf-8')
(HOME/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-name=qa-world\nview-distance=2\nsimulation-distance=2\n',encoding='utf-8')
logpath=HOME/'production-smoke.log'
with logpath.open('w',encoding='utf-8') as log:
 process=subprocess.Popen([JAVA,'-Xmx1G','@'+str(argsfile),'nogui'],cwd=HOME,stdin=subprocess.PIPE,stdout=log,stderr=subprocess.STDOUT,text=True,creationflags=subprocess.CREATE_NO_WINDOW)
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
shutdown=output[output.rfind('Saving worlds'):]
assert code==0 and 'Done (' in output and 'Stopping server' in output and all(('minecraft:'+dimension) in shutdown for dimension in ['overworld','the_nether','the_end']),output[-5000:]
assert (HOME/'qa-world/level.dat').is_file()
assert not any(token in output for token in ['Mixin apply failed','InvalidInjectionException','Failed to execute reload','Invalid sounds.json','Invalid volume'])
result={'loader':'NeoForge 21.1.235','minecraft':'1.21.1','java':'21','release_sha256':hashlib.sha256(jar.read_bytes()).hexdigest(),'normal_installed_server_boot_and_stop':'PASS','log_sha256':hashlib.sha256(logpath.read_bytes()).hexdigest(),'scope':'Clean distributed JAR in mods folder; normal installer/server runtime, not userdev instrumentation.'}
file=ROOT/'validation/PORTING-PRODUCTION-SMOKE.json';file.write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8');print(json.dumps(result),flush=True)
