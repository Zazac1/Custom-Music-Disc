"""Run identical live coverage on every advertised 26.1 release, using one frozen JAR."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import argparse,hashlib,json,shutil,subprocess,sys,wave,math,struct

parser=argparse.ArgumentParser()
parser.add_argument('--resume',action='store_true',help='Reuse complete PASS evidence only when its release hash and actual game identity match.')
ARGS=parser.parse_args()

ROOT=Path(__file__).resolve().parents[1]
VERSIONS=['26.1.2','26.1','26.1.1']
PROPS=dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text(encoding='utf-8').splitlines() if '=' in line and not line.startswith('#'))
JAR=ROOT/'build/libs'/('custommusicdisc-'+PROPS['mod_version']+'.jar')
DIGEST=hashlib.sha256(JAR.read_bytes()).hexdigest()

def passed(mc,variant,role,count,paint=False):
 suffix='' if mc=='26.1.2' else '-'+mc
 folder=ROOT/('validation/runtime/deep-server-'+variant+suffix)
 if paint:
  folder=ROOT/'validation/runtime/issue-1'/variant
  if suffix:folder=folder/mc
 try:
  rows=json.loads((folder/'evidence'/(role+'-results.json')).read_text(encoding='utf-8'))
  artifact=json.loads((folder/'evidence'/(role+'-artifact.json')).read_text(encoding='utf-8'))
  log=(folder/(role+'.log')).read_text(encoding='utf-8',errors='replace')
  return len(rows)==count and all(x['status']=='PASS' for x in rows) and artifact['release_sha256']==DIGEST and 'Loading Minecraft '+mc+' with Fabric Loader ' in log
 except (OSError,ValueError,KeyError):return False

# Prepare one deterministic fixture before parallel workers to avoid concurrent encoder writes.
fixture=ROOT/'build/qa-fixtures';fixture.mkdir(parents=True,exist_ok=True)
tone=fixture/'tone.mp3'
if not tone.exists():
 wav=fixture/'tone.wav'
 with wave.open(str(wav),'wb') as stream:
  stream.setnchannels(1);stream.setsampwidth(2);stream.setframerate(22050)
  stream.writeframes(b''.join(struct.pack('<h',int(100*math.sin(i*2*math.pi*440/22050))) for i in range(22050*25)))
 encoder=next(Path('C:/Users/isaac/AppData/Local/Microsoft/WinGet/Packages').glob('Gyan.FFmpeg_*/ffmpeg-*/bin/ffmpeg.exe'))
 subprocess.run([str(encoder),'-v','error','-y','-i',str(wav),'-c:a','libmp3lame','-q:a','7',str(tone)],check=True)

def run(mc,label,script,*arguments):
 assert hashlib.sha256(JAR.read_bytes()).hexdigest()==DIGEST,'Release artifact changed during validation'
 log=ROOT/f'port-matrix-{mc}-{label}.log'
 if ARGS.resume and script=='Run-PaintRegression.py':
  phase=arguments[arguments.index('--phase')+1]
  if passed(mc,phase,'paint-'+phase,11,True):
   print(f'REUSE {mc} {label}: matching frozen JAR and game identity',flush=True);return
 if ARGS.resume and label=='network' and passed(mc,'candidate','network-server',48) and all(passed(mc,'candidate',r,1) for r in ['op','guest']):
  print(f'REUSE {mc} {label}: matching frozen JAR and game identity',flush=True);return
 print(f'START {mc} {label}',flush=True)
 with log.open('w',encoding='utf-8') as stream:
  result=subprocess.run([sys.executable,str(ROOT/'validation'/script),'--minecraft',mc,*arguments],cwd=ROOT,stdout=stream,stderr=subprocess.STDOUT)
 if result.returncode:raise RuntimeError(f'{mc} {label} failed; see {log}')
 print(f'PASS {mc} {label}',flush=True)

def server_group(mc,group,cases,variant='candidate'):
 counts={'core':43,'restart':4,'null-placement':5,'null-table':5,'corrupt':4,'future':4,'legacy':4,'codec':10,'storage-bounds':6,'external-recovery':7,'clt-append':5,'clt-replace':5,'clt-empty':5}
 if ARGS.resume and all(passed(mc,variant,c+'-server',counts[c]) for c in cases):
  print(f'REUSE {mc} {group}: matching frozen JAR and game identity',flush=True);return
 run(mc,group,'Run-DeepServerAudit.py','--variant',variant,*cases)

for mc in VERSIONS:
 suffix='' if mc=='26.1.2' else '-'+mc
 for variant,phase in [('candidate','patched'),('companions','companions')]:
  project=ROOT/'build'/('deep-server'+('-companions' if variant=='companions' else '')+suffix+'-project')
  source=project/f'qa-launch-{variant}.json'
  document=json.loads(source.read_text(encoding='utf-8'))
  assert document['artifact']['sha256']==DIGEST
  shutil.copy2(source,project/f'qa-launch-paint-{phase}.json')
  runtime=ROOT/('validation/runtime/deep-server-'+variant+suffix);runtime.mkdir(parents=True,exist_ok=True)
  shutil.copy2(tone,runtime/'tone.mp3')

# Only two background server jobs; client pairs run sequentially to bound RAM and keep windows visible.
with ThreadPoolExecutor(max_workers=2) as pool:
 jobs=[]
 for mc in VERSIONS:
  jobs.append(pool.submit(server_group,mc,'server-a',['core','restart','null-placement','null-table']))
  jobs.append(pool.submit(server_group,mc,'server-b',['corrupt','future','legacy','codec','storage-bounds','external-recovery']))
  if mc=='26.1.2':jobs.append(pool.submit(server_group,mc,'companions',['clt-append','clt-replace','clt-empty'],'companions'))
 for mc in VERSIONS:
  for job in jobs:
   if job.done():job.result()
  run(mc,'paint','Run-PaintRegression.py','--phase','patched')
  run(mc,'paint-companions','Run-PaintRegression.py','--phase','companions')
  run(mc,'network','Run-DeepServerAudit.py','network')
 for job in jobs:job.result()

reports=[]
for mc in VERSIONS:
 run(mc,'verify','Verify-Port.py')
 reports.append(json.loads((ROOT/f'validation/PORTING-AUDIT-{mc}.json').read_text(encoding='utf-8')))
assert all(r['sha256']==DIGEST for r in reports)
summary={k:reports[0][k] for k in ['validated_at_utc','base','version','loader','jar','bytes','sha256','unit_tests']}
summary.update(minecraft='26.1.x',game_versions=['26.1','26.1.1','26.1.2'],
 server_and_network_checks=sum(r['server_and_network_checks'] for r in reports),
 cold_painter_checks=sum(r['cold_painter_checks'] for r in reports),
 pre_join_painter_checks=sum(r['pre_join_painter_checks'] for r in reports),
 unsupported_companion_checks=sum(r.get('unsupported_companion_checks',0) for r in reports),
 checks=[{'minecraft':r['minecraft'],**c} for r in reports for c in r['checks']]+[{'minecraft':r['minecraft'],'case':'unsupported-clt-loader-contract','status':'PASS','expected':'CLT 1.2.6 declares exactly 26.1.2 and is rejected on this older game','observed':r['unsupported_companions']} for r in reports if r.get('unsupported_companion_checks')],
 environments=[{k:v for k,v in r.items() if k not in ['checks','provenance']} for r in reports],
 provenance=[{'minecraft':r['minecraft'],**x} for r in reports for x in r['provenance']],
 scope='One distributed JAR, shared 51-test unit suite, full dedicated/network/cold-painter coverage on 26.1, 26.1.1 and 26.1.2. Custom Recipe on all three; CLT 1.2.6 overlay coverage on its declared 26.1.2 only. The loader rejection of CLT on the older two games is separately verified. Windows localhost; not every operating system, menu, modpack or MP3.',published=False)
(ROOT/'validation/PORTING-AUDIT.json').write_text(json.dumps(summary,indent=2)+'\n',encoding='utf-8')
print(json.dumps({k:v for k,v in summary.items() if k not in ['checks','provenance','environments']},indent=2),flush=True)
