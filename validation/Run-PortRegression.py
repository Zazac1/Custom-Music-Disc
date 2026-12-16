"""Finite 26.4 server, audio, multiplayer, restart and integrated-LAN validation."""
from pathlib import Path
import subprocess,sys,json,datetime,hashlib

ROOT=Path(__file__).resolve().parents[1]
report=ROOT/'validation/PORT-26.4-RUNS.json'
runs=[]
jobs=[
    ('installed-server',['validation/Run-FabricProductionSmoke.py']),
    ('server-and-audio',['validation/Run-DeepServerAudit.py','core','restart','corrupt','future','legacy','codec','storage-bounds','external-recovery','null-placement','null-table','audio-encoder','audio-fallback']),
    ('multiplayer',['validation/Run-DeepServerAudit.py','network']),
    ('permissions',['validation/Run-CreationPermissions.py']),
    ('integrated-lan',['validation/Run-PermissionsLAN.py']),
]
for name,args in jobs:
    release_sha=hashlib.sha256((ROOT/'build/libs/custommusicdisc-1.1.4+26.4.jar').read_bytes()).hexdigest()
    if name=='installed-server':
        prior=ROOT/'validation/PORTING-PRODUCTION-SMOKE.json'
        if prior.exists():
            receipt=json.loads(prior.read_text(encoding='utf-8'))
            if receipt.get('minecraft')=='26.4' and receipt.get('release_sha256')==release_sha and receipt.get('normal_installed_server_boot_and_stop')=='PASS':
                print('ALREADY VERIFIED',name,flush=True)
                runs.append({'name':name,'exit_code':0,'same_release_smoke_reused':True})
                continue
    if name=='multiplayer':
        # A failed or still-running capture must not overlap a two-client test.
        proof=ROOT/'validation/runtime/port-26.4-menus/evidence/VERIFIED.json'
        assert proof.is_file() and json.loads(proof.read_text(encoding='utf-8'))['artifact']['sha256']==release_sha, 'Finish and verify current menu captures first'
        evidence=ROOT/'validation/runtime/deep-server-candidate/evidence'
        results=evidence/'network-server-results.json'
        origin=evidence/'network-server-artifact.json'
        if results.exists() and origin.exists():
            artifact=json.loads(origin.read_text(encoding='utf-8'))
            rows=json.loads(results.read_text(encoding='utf-8'))
            if artifact.get('release_sha256',artifact['sha256'])==release_sha and results.stat().st_mtime>=artifact['started_at'] and len(rows)==48 and all(r['status']=='PASS' for r in rows):
                print('ALREADY VERIFIED',name,flush=True)
                runs.append({'name':name,'exit_code':0,'same_release_native_network_reused':True})
                continue
    print('RUN',name,flush=True)
    log=ROOT/'build'/('port-26.4-'+name+'.log')
    with log.open('w',encoding='utf-8') as stream:
        code=subprocess.run([sys.executable,*args],cwd=ROOT,stdout=stream,stderr=subprocess.STDOUT).returncode
    runs.append({'name':name,'exit_code':code,'log':str(log),'finished_at':datetime.datetime.now(datetime.timezone.utc).isoformat()})
    report.write_text(json.dumps(runs,indent=2)+'\n',encoding='utf-8')
    assert code==0, f'{name} failed: {log}'
    print('PASS',name,flush=True)
print('FINITE REGRESSION FINISHED',flush=True)
