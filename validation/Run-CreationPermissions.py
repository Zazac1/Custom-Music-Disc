"""Finite two-client permission tests, then a real restart with offline revocation."""
from pathlib import Path
import importlib.util,json,hashlib,time,argparse
spec=importlib.util.spec_from_file_location('deep',Path(__file__).with_name('Run-DeepServerAudit.py'))
deep=importlib.util.module_from_spec(spec);spec.loader.exec_module(deep)
parser=argparse.ArgumentParser();parser.add_argument('--variant',default='candidate',choices=['candidate','companions']);parser.add_argument('--minecraft');parser.add_argument('--runtime-label',default='');args=parser.parse_args()
suffix='-'+args.minecraft if args.minecraft and args.minecraft!='26.1.2' else ''
deep.RUNTIME=deep.ROOT/('validation/runtime/permissions-1.1.4-'+args.variant+suffix+('-'+args.runtime_label if args.runtime_label else ''))
deep.EVIDENCE=deep.RUNTIME/'evidence';deep.EVIDENCE.mkdir(parents=True,exist_ok=True)
# Standard INFO logging avoids Log4j extended-stack class initialization of optional Unix Netty transports on Windows.
logging_config=deep.EVIDENCE/"permissions-log4j2.xml"
logging_config.write_text('<?xml version="1.0" encoding="UTF-8"?>\n<Configuration status="WARN">\n  <Appenders><Console name="Console" target="SYSTEM_OUT"><PatternLayout pattern="[%d{HH:mm:ss}] [%t/%p] [%c{1}]: %m%n%ex"/></Console></Appenders>\n  <Loggers><Root level="info"><AppenderRef ref="Console"/></Root></Loggers>\n</Configuration>\n',encoding="utf-8")
project='deep-server-companions-project' if args.variant=='companions' else 'deep-server-project'
if suffix:project=project.replace('-project',suffix+'-project')
deep.LAUNCH=deep.ROOT/'build'/project/('qa-launch-'+args.variant+'.json')
deep.EXPECTED_NETWORK_CASES=29 # artifact + two clients + 26 steps + shutdown context
original=deep.launch
def launch(side,role,mode,directory,extra=None,properties=None,process_env=None):
    if side=='server' and mode=='network':mode='permissions-network'
    properties=dict(properties or {})
    properties["log4j.configurationFile"]=logging_config.as_uri()
    properties["forge.logging.console.level"]="info"
    return original(side,role,mode,directory,extra,properties,process_env)
deep.launch=launch
deep.network()
process=deep.launch('server','permissions-restart-server','permissions-restart',deep.RUNTIME/'network/server',['nogui'])
try:code=process.wait(timeout=180)
except Exception:
    process.terminate();raise
assert code==0,code
rows=json.loads((deep.EVIDENCE/'permissions-restart-server-results.json').read_text(encoding='utf-8'))
assert len(rows)==5 and all(r['status']=='PASS' for r in rows),rows
artifacts=[json.loads(p.read_text(encoding='utf-8')) for p in deep.EVIDENCE.glob('*-artifact.json')]
assert len(artifacts)==4 and len({a['sha256'] for a in artifacts})==1,artifacts
proof={'version':'1.1.4','variant':args.variant,'minecraft':args.minecraft,'network_cases':deep.EXPECTED_NETWORK_CASES,'restart_cases':len(rows),'artifact':artifacts[0], 'completed_at':time.time()}
(deep.EVIDENCE/'VERIFIED.json').write_text(json.dumps(proof,indent=2)+'\n',encoding='utf-8')
print('PERMISSIONS VERIFIED',deep.ROOT.name,deep.EXPECTED_NETWORK_CASES+len(rows),flush=True)
