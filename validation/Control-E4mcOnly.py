"""Isolate the e4mc startup failure without the music mod or its QA entrypoints."""
from pathlib import Path
import json,os,subprocess,shutil,hashlib,datetime,sys

ROOT=Path(__file__).resolve().parents[1]
spec=json.loads((ROOT/'build/deep-server-project/qa-launch-candidate.json').read_text(encoding='utf-8'))['client']
home=ROOT/'validation/runtime/e4mc-only-control';home.mkdir(parents=True,exist_ok=True)
profile=home/'client';profile.mkdir(exist_ok=True)
mods=profile/'mods';mods.mkdir(exist_ok=True)
jar=next((ROOT/'build/qa-e4mc').glob('*.jar'));shutil.copy2(jar,mods/jar.name)
parts=[p for p in spec['classpath'].split(os.pathsep) if not Path(p).name.startswith('custommusicdisc-') and not p.startswith(str(ROOT/'build/deep-server-project/build/classes')) and not p.startswith(str(ROOT/'build/deep-server-project/build/resources'))]
assert not any('custommusicdisc-' in p or p.endswith('classes/java/main') or p.endswith('resources/main') for p in parts)
config=home/'launch.cfg'
lines=(ROOT/'build/deep-server-project/.gradle/loom-cache/launch.cfg').read_text(encoding='utf-8').splitlines()
config.write_text('\n'.join(line for line in lines if not line.strip().startswith('fabric.classPathGroups='))+'\n',encoding='utf-8')
flags=list(dict.fromkeys(flag for flag in spec['jvm'] if not flag.startswith('@') and not flag.startswith('-Dfabric.dli.config=')))
flags += ['-Dfabric.dli.config='+str(config),'-Dcmd.qa.root='+str(home)]
log=home/'control.log'
if '--reuse-log' not in sys.argv:
    with log.open('w',encoding='utf-8') as stream:
        process=subprocess.Popen(['C:/Program Files/Eclipse Adoptium/jdk-25.0.4.101-hotspot/bin/java.exe',*flags,'-cp',os.pathsep.join(parts),spec['main'],'--gameDir',str(profile),'--width','960','--height','600'],cwd=profile,stdout=stream,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        try:process.wait(timeout=90)
        except subprocess.TimeoutExpired:
            process.terminate();process.wait(timeout=15);raise
output=log.read_text(encoding='utf-8',errors='replace')
assert 'ClientHandshakePacketListenerImplMixin from mod e4mc' in output and 'handleHello(Lnet/minecraft/network/protocol/login/ClientboundHelloPacket;)V' in output,output[-5000:]
assert 'Game crashed!' in output and 'minecraft: Minecraft 26.4' in output
assert '\n\t- mp3musicdiscs ' not in output and 'cmd-deep-audit' not in output
record=ROOT/'validation/E4MC-CANDIDATE-26.4.json'
data=json.loads(record.read_text(encoding='utf-8'))
data.update(status='INCOMPATIBLE',checks=0,transport='No tunnel: e4mc crashes before game initialization',control_without_music_also_fails=True,control_music_and_qa_absent=True,control_log_sha256=hashlib.sha256(log.read_bytes()).hexdigest(),control_classpath_sha256=hashlib.sha256(os.pathsep.join(parts).encode()).hexdigest(),failure_with_music='e4mc.mixins.json:ConnectionMixin killDoubleEncryption injection fails (0/1 targets).',failure_without_music='e4mc.mixins.json:ClientHandshakePacketListenerImplMixin publicKey redirect cannot find handleHello(ClientboundHelloPacket).',failure='The unchanged official e4mc JAR fails its own network/login mixins on Minecraft 26.4 both with and without Custom Music Disc. The first failing hook differs by class-loading order; no identical-stack claim is made.',observed_at=datetime.datetime.now(datetime.timezone.utc).isoformat())
record.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')
print('CONFIRMED e4mc-only startup failure; Custom Music Disc and QA entrypoints absent',flush=True)
