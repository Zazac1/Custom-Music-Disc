"""Verify extra graphical multiplayer coverage with exact public companion builds."""
from pathlib import Path
import datetime,hashlib,json,zipfile

root=Path(__file__).resolve().parents[1]
read=lambda path:json.loads(path.read_text(encoding='utf-8'))
publication=read(root/'validation/COMPANION-PUBLICATION.json')
assert publication['status']=='official release verified' and publication['download_verified']
assert publication['version'].startswith('1.5.5')
assert hashlib.sha256((root/'build/qa-official-companions'/publication['filename']).read_bytes()).hexdigest()==publication['sha256']
props=dict(line.split('=',1) for line in (root/'gradle.properties').read_text(encoding='utf-8').splitlines() if '=' in line and not line.startswith('#'))
jar=root/'build/libs'/('custommusicdisc-'+props['mod_version']+'.jar')
digest=hashlib.sha256(jar.read_bytes()).hexdigest()
folder=root/'validation/runtime/deep-server-companions/evidence'
proofs=[]
for role,count in [('network-server',48),('op',1),('guest',1)]:
 rows=read(folder/(role+'-results.json'));artifact=read(folder/(role+'-artifact.json'))
 assert len(rows)==count and all(row['status']=='PASS' for row in rows),role
 assert artifact['release_sha256']==digest,role
 assert (folder/(role+'-results.json')).stat().st_mtime>=artifact['started_at'],role
 source=artifact['runtime_source']
 assert hashlib.sha256(Path(source['path']).read_bytes()).hexdigest()==source['sha256']
 assert hashlib.sha256(Path(artifact['runtime_path']).read_bytes()).hexdigest()==artifact['sha256']
 with zipfile.ZipFile(source['path']) as original,zipfile.ZipFile(artifact['runtime_path']) as bundle:
  assert all(original.read(name)==bundle.read(name) for name in original.namelist() if name.endswith('.class'))
 companions=artifact['companions']
 assert sum(name['name'].startswith('customrecipe-'+publication['sha256']) for name in companions)==1,role
 assert sum(name['name'].startswith('customloottables-da79336fdfcd70aae32d3697ddff4b5c0cd70eef876ea78edf32ecbae4ca09fa') for name in companions)==1,role
 for companion in companions:
  assert hashlib.sha256((Path(artifact['runtime_path']).parent/companion['name']).read_bytes()).hexdigest()==companion['sha256'],role
 log=(folder.parent/(role+'.log')).read_text(encoding='utf-8',errors='replace')
 assert not any(token in log for token in ['Mixin apply failed','InvalidInjectionException','Failed to execute reload','Invalid sounds.json','Invalid volume']),role
 proofs.append({'role':role,'release_sha256':digest,'runtime_sha256':artifact['sha256'],'companions':companions})
 if role=='network-server':
  expected={'native-jukebox-insert':1,'restart-jukebox':1,'two-jukeboxes':2,'jukebox-end-of-track':0}
  for row in rows:
   if row['case'] in expected:
    observed=json.loads(row['observed'])
    assert observed['native_audio_channels']==expected[row['case']],(row['case'],observed)

result={'verified_at_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'status':'PASS','checks':48,'pre_join_painter_checks':2,'native_graphical_clients':2,'release_sha256':digest,'custom_recipe':publication,'custom_loot_tables':{'version':'1.2.6+1.16.5','modrinth_id':'oQbt0mNt','sha256':'da79336fdfcd70aae32d3697ddff4b5c0cd70eef876ea78edf32ecbae4ca09fa'},'provenance':proofs,'scope':'Additional network run with CMD and both exact official companions on the server and two graphical Minecraft clients; separate from the standard standalone network run.'}
(root/'validation/PORTING-COMPANION-NETWORK.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps({key:value for key,value in result.items() if key!='provenance'}))
