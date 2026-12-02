"""Compare a supplied CR JAR on an ordinary installed server without CMD."""
from pathlib import Path
import argparse,hashlib,json,shutil,subprocess,time,uuid

root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser();parser.add_argument('jar',type=Path);parser.add_argument('--label',required=True);args=parser.parse_args()
source=args.jar.resolve();assert source.is_file()
home=root/'build'/('recipe-isolation-'+args.label+'-'+str(uuid.uuid4()));home.mkdir()
mods=home/'mods';mods.mkdir();shutil.copy2(source,mods/source.name)
(home/'eula.txt').write_text('eula=true\n',encoding='utf-8')
(home/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-name=qa-world\nview-distance=2\nlevel-type=flat\n',encoding='utf-8')
log=home/'isolation.log'
java=root.parent.parent/'CustomRecipies/validation/toolchains/jdk8u504-b01/bin/java.exe'
jar=root/'build/forge-production-server/forge-1.16.5-36.2.42.jar'
with log.open('w',encoding='utf-8') as out:
 process=subprocess.Popen([str(java),'-Xmx768M','-Dcmd.qa.root='+str(home),'-jar',str(jar),'nogui'],cwd=home,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT,text=True,creationflags=subprocess.CREATE_NO_WINDOW)
 try:
  deadline=time.monotonic()+180;reloaded=False
  while process.poll() is None:
   text=log.read_text(encoding='utf-8',errors='replace')
   if 'Done (' in text and not reloaded:
    process.stdin.write('reload\n');process.stdin.flush();reloaded=True;deadline=time.monotonic()+35
   if reloaded and ('Mixin apply failed' in text or time.monotonic()>deadline):
    process.stdin.write('stop\n');process.stdin.flush();break
   if time.monotonic()>deadline:raise RuntimeError('Isolated companion did not start')
   time.sleep(.5)
  code=process.wait(timeout=45)
 finally:
  if process.poll() is None:process.terminate();process.wait(timeout=15)
text=log.read_text(encoding='utf-8',errors='replace')
result={'profile':str(home),'source_jar':str(source),'sha256':hashlib.sha256(source.read_bytes()).hexdigest(),'exit_code':code,'cmd_present':False,'label':args.label,'ready':'Done (' in text,'reload_attempted':reloaded,'resource_manager_load_count':text.count('Reloading ResourceManager'),'explicit_reload_commands_sent':int(reloaded),'mixin_failure':'Mixin apply failed' in text or 'InvalidInjectionException' in text,'log_sha256':hashlib.sha256(log.read_bytes()).hexdigest()}
(root/'validation'/('COMPANION-1.16.5-'+args.label+'.json')).write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps(result),flush=True)
if args.label=='patched':assert code==0 and result['ready'] and result['resource_manager_load_count']>=2 and not result['mixin_failure']
