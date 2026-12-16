"""Issue #1: exercise the actual painter before any world has initialized item components."""
from pathlib import Path
import argparse, importlib.util, json, subprocess, uuid

ROOT=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser()
parser.add_argument('--phase',choices=['baseline','patched','companions'],required=True)
parser.add_argument('--expect-failure',action='store_true')
args=parser.parse_args()
spec=importlib.util.spec_from_file_location('deep_audit',ROOT/'validation/Run-DeepServerAudit.py')
deep=importlib.util.module_from_spec(spec);spec.loader.exec_module(deep)
deep.RUNTIME=ROOT/'validation/runtime/issue-1'/args.phase
deep.EVIDENCE=deep.RUNTIME/'evidence';deep.EVIDENCE.mkdir(parents=True,exist_ok=True)
project='deep-server-companions-project' if args.phase=='companions' else 'deep-server-project'
deep.LAUNCH=ROOT/'build'/project/f'qa-launch-paint-{args.phase}.json'
profile=deep.RUNTIME/('fresh-'+str(uuid.uuid4()));profile.mkdir()
(profile/'options.txt').write_text('lang:en_us\nguiScale:2\nmaxFps:30\nrenderDistance:2\nsimulationDistance:5\n',encoding='utf-8')
role='paint-'+args.phase
process=deep.launch('client',role,'paint-cold',profile,['--gameDir',str(profile),'--width','1280','--height','720'])
try:
    code=process.wait(timeout=150)
except subprocess.TimeoutExpired:
    process.terminate();process.wait(timeout=15);raise RuntimeError('Cold painter test timed out')
rows=json.loads((deep.EVIDENCE/(role+'-results.json')).read_text(encoding='utf-8'))
failed=[row for row in rows if row['status']=='FAIL']
print(json.dumps({'phase':args.phase,'exit_code':code,'passed':len(rows)-len(failed),'failed':failed},indent=2),flush=True)
if args.expect_failure:
    assert len(failed)==1 and 'Components not bound yet' in failed[0]['observed'],'Expected the published component-binding failure'
else:
    assert code==0 and not failed and len(rows)==11,'Incomplete or failed painter regression'
    assert (deep.EVIDENCE/'cold-painter.png').is_file(),'Missing native screenshot'
    # Functional callbacks alone cannot detect missing-texture squares in the 26.4 renderer.
    from PIL import Image
    capture=Image.open(deep.EVIDENCE/'cold-painter.png').convert('RGB')
    assert capture.size==(1280,720)
    red=sum(r>120 and g<75 and b<75 for r,g,b in (capture.getpixel((x,y)) for x in range(432,632) for y in range(664,704)))
    green=sum(g>90 and g>r*1.3 and g>b*1.2 for r,g,b in (capture.getpixel((x,y)) for x in range(648,848) for y in range(664,704)))
    assert red>=50 and green>=30, f'Missing Cancel/Apply icons: red={red}, green={green}'
    (deep.EVIDENCE/'icon-visual-checks.json').write_text(json.dumps({'checks':2,'red_cancel_pixels':red,'green_apply_pixels':green,'status':'PASS'},indent=2)+'\n',encoding='utf-8')
