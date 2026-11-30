"""Release gate for the cold-start painter regression reported in GitHub issue #1."""
from pathlib import Path
import datetime, hashlib, json, zipfile
import xml.etree.ElementTree as ET

ROOT=Path(__file__).resolve().parents[1]
JAR=ROOT/'build/libs/custommusicdisc-1.1.2+26.3.jar'
BASELINE=ROOT/'build/libs/custommusicdisc-1.1.1+26.3.jar'
data=JAR.read_bytes();digest=hashlib.sha256(data).hexdigest()
def read(path):return json.loads(path.read_text(encoding='utf-8'))
folder=ROOT/'validation/runtime/issue-1/baseline/evidence'
baseline_rows=read(folder/'paint-baseline-results.json')
failures=[row for row in baseline_rows if row['status']=='FAIL']
assert len(failures)==1 and 'Components not bound yet' in failures[0]['observed']
assert read(folder/'paint-baseline-artifact.json')['sha256']==hashlib.sha256(BASELINE.read_bytes()).hexdigest()
for phase in ['patched','companions']:
    folder=ROOT/f'validation/runtime/issue-1/{phase}/evidence'
    rows=read(folder/f'paint-{phase}-results.json')
    provenance=read(folder/f'paint-{phase}-artifact.json')
    assert provenance['sha256']==digest and len(rows)==11 and all(row['status']=='PASS' for row in rows)
    capture=folder/'cold-painter.png';assert capture.is_file() and capture.stat().st_mtime>=provenance['started_at']
network=ROOT/'validation/runtime/deep-server-candidate/evidence'
rows=read(network/'network-server-results.json')
assert len(rows)==48 and all(row['status']=='PASS' for row in rows)
for role in ['network-server','op','guest']:
    assert read(network/f'{role}-artifact.json')['sha256']==digest
for role in ['op','guest']:
    boot=read(network/f'{role}-results.json')
    assert len(boot)==1 and boot[0]['case']=='paint-before-world-join' and boot[0]['status']=='PASS'
reports=[ET.parse(path).getroot() for path in (ROOT/'build/release-project/build/test-results/test').glob('TEST*.xml')]
assert sum(int(row.attrib['tests']) for row in reports)==51
assert all(int(row.attrib['failures'])==0 and int(row.attrib['errors'])==0 for row in reports)
with zipfile.ZipFile(BASELINE) as old,zipfile.ZipFile(JAR) as new:
    changed=[name for name in old.namelist() if name.endswith('.class') and old.read(name)!=new.read(name)]
    assert set(changed)=={'fr/zazac1/mp3musicdiscs/client/DiscPaintScreen.class','fr/zazac1/mp3musicdiscs/client/MusicDisplayStacks.class'}
    assert not any('Audit' in name or 'QaEvidence' in name for name in new.namelist())
result={'validated_at_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),
        'issue':'https://github.com/Zazac1/Custom-Music-Disc/issues/1','version':'1.1.2+26.3',
        'file':JAR.name,'bytes':len(data),'sha256':digest,'sha512':hashlib.sha512(data).hexdigest(),
        'all_validation_complete':True,'junit_tests':51,'cold_painter_checks':22,
        'server_and_network_checks':48,'pre_join_painter_checks':2,'cold_painter_screenshots':2,
        'published_1_1_1_crash_reproduced':True,'changed_production_classes':changed,
        'environment':'Windows, JDK 25, Fabric/Minecraft 26.3; fresh clients alone and with CR 1.5.3 / CLT 1.2.6; two native clients on localhost server'}
(ROOT/'validation/AUDIT-1.1.2.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps(result,indent=2))
