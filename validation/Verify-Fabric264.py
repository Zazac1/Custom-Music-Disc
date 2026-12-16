"""Consolidate only fresh 26.4 evidence produced with the exact distributed JAR."""
from pathlib import Path
import datetime,hashlib,json,re,shutil,xml.etree.ElementTree as ET,zipfile

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'validation/port-26.4';OUT.mkdir(exist_ok=True)
props=dict(line.split('=',1) for line in (ROOT/'gradle.properties').read_text(encoding='utf-8').splitlines() if '=' in line and not line.startswith('#'))
assert props['minecraft_version']=='26.4' and props['mod_version']=='1.1.4+26.4'
JAR=ROOT/'build/libs'/('custommusicdisc-'+props['mod_version']+'.jar')
def sha(path):return hashlib.sha256(path.read_bytes()).hexdigest()
def read(path):return json.loads(path.read_text(encoding='utf-8'))
digest=sha(JAR)
fatal=re.compile(r'\bFATAL\b|MixinTransformerError|MixinApplyError|InvalidInjectionException|NoClassDefFoundError|NoSuchMethodError|Unsupported predicate|Invalid argument type|Invalid suggestion type|Unable to play unknown or empty soundEvent: mp3musicdiscs:runtime/|Components not bound yet|Exception in server tick loop|Encountered an unexpected exception|Invalid sounds.json|Invalid volume|ThreadingDetector.makeThreadingException|Thread dumps:',re.I)
checks=[];provenance=[]
def actor(runtime,role,count,group):
    folder=runtime/'evidence';rows=read(folder/(role+'-results.json'));artifact=read(folder/(role+'-artifact.json'))
    assert len(rows)==count and all(x['status']=='PASS' for x in rows),(group,role,rows)
    assert artifact.get('release_sha256',artifact['sha256'])==digest,(group,role,'wrong artifact')
    assert (folder/(role+'-results.json')).stat().st_mtime>=artifact['started_at']
    log=runtime/(role+'.log');assert not fatal.search(log.read_text(encoding='utf-8',errors='replace')),log
    target=OUT/group;target.mkdir(exist_ok=True)
    shutil.copy2(folder/(role+'-results.json'),target/(role+'-results.json'))
    shutil.copy2(folder/(role+'-artifact.json'),target/(role+'-artifact.json'))
    checks.extend({'group':group,'role':role,**row} for row in rows)
    provenance.append({'group':group,'role':role,'artifact_sha256':digest,'log_sha256':sha(log),'assertions':count})

suites=[ET.parse(p).getroot().attrib for p in (ROOT/'build/test-results/test').glob('TEST-*.xml')]
unit={key:sum(int(a[key]) for a in suites) for key in ['tests','failures','errors','skipped']}
assert unit=={'tests':63,'failures':0,'errors':0,'skipped':0}
with zipfile.ZipFile(JAR) as archive:
    metadata=json.loads(archive.read('fabric.mod.json'))
    assert metadata['version']==props['mod_version'] and metadata['depends']['minecraft']=='26.4'
    assert not any('Audit' in n or 'QaEvidence' in n for n in archive.namelist())
    assert archive.read('icon.png')==(ROOT/'src/main/resources/icon.png').read_bytes()
    assert 'fr/zazac1/mp3musicdiscs/DiscEditorPermissions.class' in archive.namelist()
    assert 'fr/zazac1/mp3musicdiscs/mixin/client/ScreenRenderablesAccessor.class' in archive.namelist()
runtime=ROOT/'validation/runtime/deep-server-candidate'
counts={'core':43,'restart':4,'corrupt':4,'future':4,'legacy':4,'codec':10,'storage-bounds':6,'external-recovery':7,'null-placement':5,'null-table':5,'audio-encoder':7,'audio-fallback':7,'network':48}
for mode,count in counts.items():actor(runtime,mode+'-server',count,'server')
for role in ['op','guest']:actor(runtime,role,1,'server')
permissions=ROOT/'validation/runtime/permissions-1.1.4-candidate'
actor(permissions,'network-server',29,'permissions')
actor(permissions,'permissions-restart-server',5,'permissions')
for role in ['op','guest']:
    artifact=read(permissions/'evidence'/(role+'-artifact.json'));assert artifact['sha256']==digest
    log=permissions/(role+'.log');assert not fatal.search(log.read_text(encoding='utf-8',errors='replace')),log
lan=ROOT/'validation/runtime/permissions-1.1.4-lan'
actor(lan,'op',30,'lan')
assert read(lan/'evidence/guest-artifact.json')['sha256']==digest
assert not fatal.search((lan/'guest.log').read_text(encoding='utf-8',errors='replace'))
e4mc=read(ROOT/'validation/E4MC-CANDIDATE-26.4.json')
assert e4mc['status']=='INCOMPATIBLE' and e4mc['release_sha256']==digest and e4mc['metadata_unchanged']
assert e4mc['control_without_music_also_fails'] and e4mc['control_music_and_qa_absent'] and e4mc['checks']==0
control=ROOT/'validation/runtime/e4mc-only-control/control.log'
assert sha(control)==e4mc['control_log_sha256']
control_text=control.read_text(encoding='utf-8',errors='replace')
assert 'ClientHandshakePacketListenerImplMixin from mod e4mc' in control_text and 'handleHello(Lnet/minecraft/network/protocol/login/ClientboundHelloPacket;)V' in control_text
assert '\n\t- mp3musicdiscs ' not in control_text and 'cmd-deep-audit' not in control_text
with_music=(ROOT/'validation/runtime/permissions-1.1.4-e4mc/op.log').read_text(encoding='utf-8',errors='replace')
assert 'killDoubleEncryption' in with_music and 'ConnectionMixin from mod e4mc' in with_music
folder=OUT/'e4mc-incompatibility';folder.mkdir(exist_ok=True)
shutil.copy2(ROOT/'validation/E4MC-CANDIDATE-26.4.json',folder/'incompatibility.json')
excerpt='Raw control log SHA-256: '+sha(control)+'\nCustom Music Disc and its QA entrypoints were excluded from the control classpath and mod list.\n\n'
excerpt+='\n'.join(line.rstrip() for line in control_text.splitlines() if any(token in line for token in ['Mixin apply for mod e4mc failed','ClientHandshakePacketListenerImplMixin from mod e4mc','handleHello(Lnet/minecraft/network/protocol/login/ClientboundHelloPacket;)V','Game crashed!']))+'\n'
(folder/'control-failure-excerpt.txt').write_text(excerpt,encoding='utf-8')
paint=ROOT/'validation/runtime/issue-1/patched'
actor(paint,'paint-patched',11,'painter')
icons=read(paint/'evidence/icon-visual-checks.json');assert icons['status']=='PASS' and icons['checks']==2
shutil.copy2(paint/'evidence/icon-visual-checks.json',OUT/'painter/icon-visual-checks.json')
shutil.copy2(paint/'evidence/cold-painter.png',OUT/'painter/cold-painter.png')
menus=ROOT/'validation/runtime/port-26.4-menus'
menu=read(menus/'evidence/VERIFIED.json');assert menu['artifact']['sha256']==digest and menu['screens']==34 and menu['interaction_checks']>=79
assert menu['thumbnail_visual_checks']==1 and menu['thumbnail_colour_pixels']>=100
assert not fatal.search((menus/'menus.log').read_text(encoding='utf-8',errors='replace'))
records=read(menus/'evidence/menus/manifest.json');assert len(records)==34 and not any('error' in r for r in records)
folder=OUT/'menus';folder.mkdir(exist_ok=True)
for name in ['manifest.json','interaction-checks.json']:
    shutil.copy2(menus/'evidence/menus'/name,folder/name)
for name in ['mp3-01-home.png','mp3-06-disc-editor.png','mp3-14-world-selector.png','mp3-22-compact-unsaved.png','mp3-27-paint.png','mp3-31-sharing.png']:
    assert sha(menus/'evidence/menus'/name)==menu['captures'][name]
    shutil.copy2(menus/'evidence/menus'/name,folder/name)
shutil.copy2(menus/'evidence/VERIFIED.json',folder/'VERIFIED.json')
smoke=read(ROOT/'validation/PORTING-PRODUCTION-SMOKE.json')
assert smoke['minecraft']=='26.4' and smoke['release_sha256']==digest and smoke['normal_installed_server_boot_and_stop']=='PASS'
assert not fatal.search((ROOT/'build/fabric-production-server/production-smoke.log').read_text(encoding='utf-8',errors='replace'))
upstream=read(ROOT/'validation/UPSTREAM-26.4.json')
assert all(v.endswith('-beta') for v in upstream['neoforge']['data']['matching'])
result={'validated_at_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'status':'PASS','base':'fabric/26.3 at 41bd7e7, Custom Music Disc 1.1.4','version':props['mod_version'],'loader':'Fabric','minecraft':'26.4','jar':JAR.name,'bytes':JAR.stat().st_size,'sha256':digest,'unit_tests':unit,'server_and_audio_and_network_checks':sum(counts.values()),'pre_join_painter_checks':2,'permission_network_and_restart_checks':34,'integrated_lan_checks':30,'e4mc_candidate':e4mc,'cold_painter_checks':11,'painter_icon_visual_checks':icons,'menu_checks':menu,'total_assertions':63+len(checks)+2+menu['interaction_checks']+menu['thumbnail_visual_checks'],'menu_captures':34,'provenance':provenance,'checks':checks,'production_server_smoke':smoke,'dependencies':{key:props[key] for key in ['minecraft_version','loader_version','loom_version','fabric_api_version','modmenu_version']},'neoforge':{'ported':False,'reason':'All official 26.4 builds were beta at the upstream check','latest_checked':upstream['neoforge']['data']['matching'][-1]},'scope':'Windows. Real native clients, isolated dedicated server, actual integrated LAN owner with cheats disabled. No 26.4 e4mc or Custom Recipe build was declared; Custom Loot Tables official project lookup was unavailable. No forced companion metadata or companion integration claim. The additional unchanged official e4mc candidate is outside its explicitly declared 26.4 version matrix; its observed transport is recorded separately, and does not change upstream support. Archived diagnostic failures and inherited 26.3 reports are not counted as current PASS.','published':False}
(ROOT/'validation/PORTING-AUDIT.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
(ROOT/'validation/BUILD-26.4.json').write_text(json.dumps({'version':props['mod_version'],'minecraft':'26.4','unit_tests':unit,'jar':JAR.name,'sha256':digest,'bytes':JAR.stat().st_size,'no_qa_instrumentation':True,'equalizer_icon_verified':True},indent=2)+'\n',encoding='utf-8')
print('VERIFIED Fabric 26.4',result['total_assertions'],'assertions,',result['menu_captures'],'captures',digest,flush=True)
