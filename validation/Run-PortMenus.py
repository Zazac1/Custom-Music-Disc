"""Capture the existing menu/interaction regression suite on an isolated 26.4 client."""
from pathlib import Path
import importlib.util,json,hashlib,subprocess,requests

ROOT=Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location('deep',ROOT/'validation/Run-DeepServerAudit.py')
deep=importlib.util.module_from_spec(spec);spec.loader.exec_module(deep)
deep.RUNTIME=ROOT/'validation/runtime/port-26.4-menus'
deep.EVIDENCE=deep.RUNTIME/'evidence';deep.EVIDENCE.mkdir(parents=True,exist_ok=True)
deep.LAUNCH=ROOT/'build/deep-server-project/qa-launch-candidate.json'
profile=deep.RUNTIME/'client';profile.mkdir(exist_ok=True)
(profile/'options.txt').write_text('lang:en_us\nguiScale:3\nrenderDistance:2\nsimulationDistance:5\nmaxFps:30\npauseOnLostFocus:false\n',encoding='utf-8')
response=requests.get('https://api.modrinth.com/v2/project/mOgUt4GM/version',params={'game_versions':'["26.4"]','loaders':'["fabric"]'},timeout=30)
response.raise_for_status()
version=next(v for v in response.json() if v['version_number']=='22.0.0-rc.1')
file=next(f for f in version['files'] if f['primary'])
response=requests.get(file['url'],timeout=60);response.raise_for_status()
assert hashlib.sha512(response.content).hexdigest()==file['hashes']['sha512']
mods=profile/'mods';mods.mkdir(exist_ok=True)
(mods/file['filename']).write_bytes(response.content)
(deep.EVIDENCE/'modmenu-official.json').write_text(json.dumps({'id':version['id'],'version':version['version_number'],'version_type':version['version_type'],'minecraft':version['game_versions'],'sha512':file['hashes']['sha512'],'url':file['url']},indent=2)+'\n',encoding='utf-8')
process=deep.launch('client','menus','menu-visual',profile,['--gameDir',str(profile),'--width','1920','--height','1080'],{'mp3.audit.output':'worlds-port26.4-1-1-1-paint'})
try:code=process.wait(timeout=600)
except subprocess.TimeoutExpired:
    process.terminate();process.wait(timeout=15);raise
assert code==0,code
assert 'Connecting to server.invalid' not in (deep.RUNTIME/'menus.log').read_text(encoding='utf-8'), 'Network harness leaked into the menu-only mode'
folder=deep.EVIDENCE/'menus'
records=json.loads((folder/'manifest.json').read_text(encoding='utf-8'))
assert isinstance(records,list) and len(records)==34
assert not [r for r in records if 'error' in r],[(r['name'],r['error']) for r in records if 'error' in r]
assert len({r['name'] for r in records})==len(records)
interactions=json.loads((folder/'interaction-checks.json').read_text(encoding='utf-8'))
assert len(interactions)>=79,interactions
captures=list(folder.glob('*.png'));assert len(captures)==len(records)
from PIL import Image
worlds=Image.open(folder/'mp3-14-world-selector.png').convert('RGB')
assert worlds.size==(1920,1080)
thumbnail=sum(max(p)-min(p)>40 for p in (worlds.getpixel((x,y)) for x in range(492,588) for y in range(249,345)))
assert thumbnail>=100, f'The known full-colour 512px world thumbnail was cropped or missing: {thumbnail} pixels'
artifact=json.loads((deep.EVIDENCE/'menus-artifact.json').read_text(encoding='utf-8'))
proof={'minecraft':'26.4','screens':len(records),'interaction_checks':len(interactions),'thumbnail_visual_checks':1,'thumbnail_colour_pixels':thumbnail,'artifact':artifact,'modmenu':'22.0.0-rc.1','captures':{f.name:hashlib.sha256(f.read_bytes()).hexdigest() for f in captures}}
(deep.EVIDENCE/'VERIFIED.json').write_text(json.dumps(proof,indent=2)+'\n',encoding='utf-8')
print('MENUS VERIFIED',len(records),'screens',len(interactions),'interaction checks',flush=True)
