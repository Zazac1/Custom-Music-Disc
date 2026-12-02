"""Boot the clean distributed JAR on the official Fabric installed-server launcher."""
from pathlib import Path
import hashlib,json,requests,shutil,subprocess,time
ROOT=Path(__file__).resolve().parents[1]
HOME=ROOT/'build/fabric-production-server';HOME.mkdir(parents=True,exist_ok=True)
props=dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text(encoding='utf-8').splitlines() if '=' in line and not line.startswith('#'))
java_major='17' if props['minecraft_version']=='1.20.1' else '21' if props['minecraft_version'].startswith('1.21.') else '25'
JAVA={'17':'C:/Program Files/Java/jdk-17/bin/java.exe','21':'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot/bin/java.exe','25':'C:/Program Files/Eclipse Adoptium/jdk-25.0.4.101-hotspot/bin/java.exe'}[java_major]
def get(url):
 response=requests.get(url,timeout=60);response.raise_for_status();return response
installer=next(v['version'] for v in get('https://meta.fabricmc.net/v2/versions/installer').json() if v['stable'])
url=f"https://meta.fabricmc.net/v2/versions/loader/{props['minecraft_version']}/{props['loader_version']}/{installer}/server/jar"
launcher=HOME/'fabric-server-launch.jar'
if not launcher.exists():launcher.write_bytes(get(url).content)
jar=ROOT/'build/libs'/('custommusicdisc-'+props['mod_version']+'.jar')
mods=HOME/'mods';mods.mkdir(exist_ok=True)
assert mods.resolve().is_relative_to((ROOT/'build').resolve())
for previous in mods.glob('custommusicdisc-*.jar'):
 if previous.name!=jar.name:previous.unlink()
shutil.copy2(jar,mods/jar.name)
api=props['fabric_api_version'];apiurl=f'https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{api}/fabric-api-{api}.jar'
apifile=mods/f'fabric-api-{api}.jar'
if not apifile.exists():apifile.write_bytes(get(apiurl).content)
assert hashlib.sha1(apifile.read_bytes()).hexdigest()==get(apiurl+'.sha1').text.strip().split()[0]
(HOME/'eula.txt').write_text('eula=true\n',encoding='utf-8')
(HOME/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-name=qa-world\nview-distance=2\nsimulation-distance=2\n',encoding='utf-8')
logpath=HOME/'production-smoke.log'
with logpath.open('w',encoding='utf-8') as log:
 process=subprocess.Popen([JAVA,'-Xmx768M','-jar',str(launcher),'nogui'],cwd=HOME,stdin=subprocess.PIPE,stdout=log,stderr=subprocess.STDOUT,text=True,creationflags=subprocess.CREATE_NO_WINDOW)
 try:
  deadline=time.monotonic()+300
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
assert 'Custom Music Disc initialized.' in output
assert 'mp3musicdiscs '+props['mod_version'] in output
result={'loader':'Fabric '+props['loader_version'],'minecraft':props['minecraft_version'],'java':java_major,'release_sha256':hashlib.sha256(jar.read_bytes()).hexdigest(),'normal_installed_server_boot_and_stop':'PASS','log_sha256':hashlib.sha256(logpath.read_bytes()).hexdigest(),'fabric_api_sha256':hashlib.sha256(apifile.read_bytes()).hexdigest(),'launcher_url':url,'launcher_sha256':hashlib.sha256(launcher.read_bytes()).hexdigest(),'scope':'Clean distributed intermediary JAR and Fabric API in mods folder; official installed-server launcher, no QA helpers or development mappings.'}
(ROOT/'validation/PORTING-PRODUCTION-SMOKE.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps(result),flush=True)
