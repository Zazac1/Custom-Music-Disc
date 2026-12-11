"""Finite integrated-server permission run with a copied QA save and a second real client."""
from pathlib import Path
import importlib.util,json,hashlib,time,shutil,socket,uuid,argparse,re
spec=importlib.util.spec_from_file_location('deep',Path(__file__).with_name('Run-DeepServerAudit.py'))
deep=importlib.util.module_from_spec(spec);spec.loader.exec_module(deep)
parser=argparse.ArgumentParser();parser.add_argument('--e4mc',type=Path);args=parser.parse_args()
deep.RUNTIME=deep.ROOT/('validation/runtime/permissions-1.1.4-'+('e4mc' if args.e4mc else 'lan'))
deep.EVIDENCE=deep.RUNTIME/'evidence';deep.EVIDENCE.mkdir(parents=True,exist_ok=True)
deep.LAUNCH=deep.ROOT/'build/deep-server-project/qa-launch-candidate.json'
source=deep.ROOT/'validation/runtime/permissions-1.1.4-candidate/network/server/qa-world'
assert source.is_dir(),source
for pattern in ['*-action-*.json','*-response-*.json','*-ready.json']:
    for path in deep.EVIDENCE.glob(pattern):
        assert path.resolve().parent==deep.EVIDENCE.resolve();path.unlink()
host=deep.RUNTIME/'op';guest=deep.RUNTIME/'guest'
world=host/'saves/permissions-world'
assert world.resolve().is_relative_to(deep.RUNTIME.resolve())
if not world.exists():shutil.copytree(source,world)
tone=deep.ROOT/'validation/runtime/permissions-1.1.4-candidate/stereo/tone.mp3'
with socket.socket() as probe:probe.bind(('127.0.0.1',0));port=probe.getsockname()[1]
if args.e4mc:
    mods=host/'mods';mods.mkdir(parents=True,exist_ok=True)
    assert args.e4mc.is_file()
    shutil.copy2(args.e4mc,mods/args.e4mc.name)
processes=[]
address=f'127.0.0.1:{port}'
tunnel={'attempted':bool(args.e4mc),'public_domain_connection':False}
try:
    for role,profile,name,mode in [('op',host,'CMD_QA_OP','permissions-lan-host'),('guest',guest,'CMD_QA_GUEST','network')]:
        if role=='guest':
            deadline=time.monotonic()+180
            while not (deep.EVIDENCE/'lan-ready.json').exists():
                assert processes[0].poll() is None,'LAN host exited before publishing'
                assert time.monotonic()<deadline,'LAN host failed to publish'
                time.sleep(.2)
            if args.e4mc:
                # Prefer the actual public relay route. If the external service is unavailable,
                # retain a clearly labeled LAN compatibility check instead of claiming Internet coverage.
                deadline=time.monotonic()+60
                domain=None
                while time.monotonic()<deadline and processes[0].poll() is None:
                    log=(deep.RUNTIME/'op.log').read_text(encoding='utf-8',errors='replace')
                    match=re.search(r'Domain assigned:\s*([a-z0-9.-]+\.e4mc\.link)',log,re.I)
                    if match:domain=match.group(1);break
                    time.sleep(.3)
                if domain:
                    try:
                        with socket.create_connection((domain,25565),timeout=10):pass
                        address=domain
                        tunnel.update(public_domain_connection=True,domain=domain)
                    except OSError as error:tunnel['unavailable_reason']=type(error).__name__+': '+str(error)
                else:tunnel['unavailable_reason']='No public domain assigned by e4mc within 60 seconds'
                (deep.EVIDENCE/'TUNNEL-OBSERVATION.json').write_text(json.dumps(tunnel,indent=2)+'\n',encoding='utf-8')
        profile.mkdir(parents=True,exist_ok=True)
        (profile/'options.txt').write_text('lang:en_us\nguiScale:2\nrenderDistance:2\nsimulationDistance:5\nmaxFps:30\npauseOnLostFocus:false\n',encoding='utf-8')
        identity=str(uuid.UUID(bytes=hashlib.md5(('OfflinePlayer:'+name).encode()).digest(),version=3))
        processes.append(deep.launch('client',role,mode,profile,['--username',name,'--uuid',identity,'--gameDir',str(profile),'--width','960','--height','600'],{'cmd.qa.address':address,'cmd.qa.lan.port':port,'cmd.qa.tone':tone}))
    deadline=time.monotonic()+480
    while any(p.poll() is None for p in processes):
        assert time.monotonic()<deadline,'LAN scenario timed out'
        assert not any(p.poll() not in (0,None) for p in processes),'LAN actor failed'
        time.sleep(.3)
    rows=json.loads((deep.EVIDENCE/'op-results.json').read_text(encoding='utf-8'))
    assert len(rows)==26 and all(row['status']=='PASS' for row in rows),rows
    artifacts=[json.loads(p.read_text(encoding='utf-8')) for p in deep.EVIDENCE.glob('*-artifact.json')]
    assert len(artifacts)==2 and len({a['sha256'] for a in artifacts})==1
    if args.e4mc:assert re.search(r'\be4mc\b',(deep.RUNTIME/'op.log').read_text(encoding='utf-8',errors='replace')),'e4mc host mod was not loaded'
    proof={'mode':('e4mc public domain' if tunnel['public_domain_connection'] else 'e4mc installed with LAN transport') if args.e4mc else 'native LAN','checks':len(rows),'artifact':artifacts[0],'tunnel':tunnel,'completed_at':time.time()}
    (deep.EVIDENCE/'VERIFIED.json').write_text(json.dumps(proof,indent=2)+'\n',encoding='utf-8')
    print('LAN VERIFIED',len(rows),flush=True)
finally:
    for p in processes:
        if p.poll() is None:p.terminate()
