"""Run against the JAR from exportQaLaunch -PqaLaunchFile=qa-launch-ogg.json."""
import importlib.util
from pathlib import Path
import shutil
import uuid

spec = importlib.util.spec_from_file_location("deep", Path(__file__).with_name("Run-DeepServerAudit.py"))
deep = importlib.util.module_from_spec(spec)
spec.loader.exec_module(deep)
deep.JAVA = Path(shutil.which("java"))
deep.RUNTIME = deep.ROOT / "validation/runtime" / ("vorbis-" + uuid.uuid4().hex[:8])
deep.EVIDENCE = deep.RUNTIME / "evidence"
deep.EVIDENCE.mkdir(parents=True)
deep.LAUNCH = deep.PROJECT / "qa-launch-ogg.json"
print(deep.RUNTIME, flush=True)
deep.network(vorbis=True)
