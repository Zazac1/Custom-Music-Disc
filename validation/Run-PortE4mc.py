"""Observe an unchanged official e4mc JAR whose >=26.1- predicate permits this game."""
from pathlib import Path
import json,subprocess,sys,hashlib,datetime

ROOT=Path(__file__).resolve().parents[1]
record=ROOT/'validation/E4MC-CANDIDATE-26.4.json'
metadata=json.loads(record.read_text(encoding='utf-8'))
digest=hashlib.sha256((ROOT/'build/libs/custommusicdisc-1.1.4+26.4.jar').read_bytes()).hexdigest()
lan=json.loads((ROOT/'validation/runtime/permissions-1.1.4-lan/evidence/VERIFIED.json').read_text(encoding='utf-8'))
assert lan['artifact']['sha256']==digest and lan['checks']==30
jar=next((ROOT/'build/qa-e4mc').glob('*.jar'))
assert hashlib.sha512(jar.read_bytes()).hexdigest()==metadata['sha512'] and metadata['metadata_unchanged']
log=ROOT/'build/port-26.4-e4mc.log'
with log.open('w',encoding='utf-8') as stream:
    code=subprocess.run([sys.executable,'validation/Run-PermissionsLAN.py','--e4mc',str(jar)],cwd=ROOT,stdout=stream,stderr=subprocess.STDOUT).returncode
metadata.update(status='PASS' if code==0 else 'FAIL',exit_code=code,release_sha256=digest,observed_at=datetime.datetime.now(datetime.timezone.utc).isoformat())
proof=ROOT/'validation/runtime/permissions-1.1.4-e4mc/evidence/VERIFIED.json'
if code==0:
    observed=json.loads(proof.read_text(encoding='utf-8'))
    assert observed['artifact']['sha256']==digest and observed['checks']==30
    metadata.update(checks=30,transport=observed['mode'],tunnel=observed['tunnel'])
record.write_text(json.dumps(metadata,indent=2)+'\n',encoding='utf-8')
assert code==0, f'e4mc candidate observation failed: {log}'
print('E4MC OBSERVED',metadata['transport'],metadata['checks'],'checks',flush=True)
