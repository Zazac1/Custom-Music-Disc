"""Verify current port evidence; never reuse historical 26.3 audit counts."""
from pathlib import Path
import datetime
import argparse
parser=argparse.ArgumentParser()
parser.add_argument("--minecraft",choices=["26.1","26.1.1","26.1.2"],default="26.1.2")
args=parser.parse_args()
suffix="" if args.minecraft=="26.1.2" else "-"+args.minecraft
import hashlib
import json
import xml.etree.ElementTree as ET
import zipfile

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
props = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text().splitlines()
             if "=" in line and not line.startswith("#"))
version = props["mod_version"]
jar = ROOT / "build/libs" / f"custommusicdisc-{version}.jar"
digest = hashlib.sha256(jar.read_bytes()).hexdigest()
checks = []
provenance = []


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def evidence(folder, role, expected):
    rows = read(folder / f"{role}-results.json")
    assert len(rows) == expected and all(row["status"] == "PASS" for row in rows), role
    checks.extend({"run": role, **row} for row in rows)
    artifact = read(folder / f"{role}-artifact.json")
    log=(folder.parent/(role+'.log')).read_text(encoding='utf-8',errors='replace')
    assert 'Loading Minecraft '+args.minecraft+' with Fabric Loader ' in log, role
    assert artifact.get("release_sha256", artifact["sha256"]) == digest, role
    assert hashlib.sha256(Path(artifact["runtime_path"]).read_bytes()).hexdigest()==artifact["sha256"]
    with zipfile.ZipFile(jar) as original,zipfile.ZipFile(artifact["runtime_path"]) as runtime:
        assert all(original.read(n)==runtime.read(n) for n in original.namelist() if n.endswith(".class"))
    provenance.append({"run": role, "release_sha256": digest,
                       "runtime_sha256": artifact["sha256"]})
    return artifact


candidate = ROOT / ("validation/runtime/deep-server-candidate"+suffix+"/evidence")
counts = {"core": 43, "restart": 4, "corrupt": 4, "future": 4, "legacy": 4,
          "codec": 10, "storage-bounds": 6, "external-recovery": 7,
          "null-placement": 5, "null-table": 5, "network": 48}
for mode, count in counts.items():
    evidence(candidate, mode + "-server", count)
for role in ["op", "guest"]:
    evidence(candidate, role, 1)
companions = ROOT / ("validation/runtime/deep-server-companions"+suffix+"/evidence")
if args.minecraft=='26.1.2':
    for mode in ["clt-append", "clt-replace", "clt-empty"]:
        evidence(companions, mode + "-server", 5)

screenshots = []
for phase in ["patched", "companions"]:
    folder = ROOT / f"validation/runtime/issue-1/{phase}/evidence"
    if suffix:folder=folder.parent/args.minecraft/"evidence"
    artifact = evidence(folder, "paint-" + phase, 11)
    capture = folder / "cold-painter.png"
    assert capture.stat().st_mtime >= artifact["started_at"]
    image = Image.open(capture).convert("RGB")
    assert image.size == (1280, 720)
    # Catch missing native labels, even when button callbacks still pass.
    boxes = {"eraser": (470, 70, 630, 90), "fill": (655, 70, 805, 90),
             "picker": (845, 70, 1000, 90), "undo": (960, 132, 1085, 155),
             "base": (960, 358, 1085, 379), "clear": (1120, 358, 1240, 379)}
    for name, box in boxes.items():
        white = sum(min(image.getpixel((x, y))) >= 225
                    for x in range(box[0], box[2]) for y in range(box[1], box[3]))
        assert white >= 40, f"{phase}: missing {name} label ({white} pixels)"
    # Follow the red connected component anchored inside the close button.
    # The 26.3 panorama can also contain unrelated red pixels outside the footer.
    red = {(x, y) for y in range(530, 720) for x in range(1280)
           if (lambda p: p[0] > 120 and p[1] < 75 and p[2] < 75)(image.getpixel((x, y)))}
    inside = lambda point: 432 <= point[0] < 632 and 664 <= point[1] < 704
    icon = {point for point in red if inside(point)}
    assert len(icon) >= 64, f"{phase}: missing close icon"
    pending = list(icon)
    while pending:
        x, y = pending.pop()
        for dx in [-1, 0, 1]:
            for dy in [-1, 0, 1]:
                point = (x + dx, y + dy)
                if point in red and point not in icon:
                    icon.add(point)
                    pending.append(point)
    assert all(inside(point) for point in icon), f"{phase}: close icon exceeds its button"
    screenshots.append({"phase": phase, "sha256": hashlib.sha256(capture.read_bytes()).hexdigest(),
                        "label_and_close_icon_checks": "PASS"})

suites = [ET.parse(path).getroot() for path in (ROOT / "build/test-results/test").glob("TEST-*.xml")]
assert sum(int(s.attrib["tests"]) for s in suites) == 51
assert all(int(s.attrib["failures"]) == 0 and int(s.attrib["errors"]) == 0
           and int(s.attrib["skipped"]) == 0 for s in suites)
with zipfile.ZipFile(jar) as archive:
    manifest = json.loads(archive.read("fabric.mod.json"))
    assert manifest["version"] == version
    assert manifest["depends"]["minecraft"] == ">=26.1 <26.2"
    assert not any("Audit" in name or "QaEvidence" in name for name in archive.namelist())
result = {"validated_at_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(),
          "base": "1.1.2+26.3 / 2f4e908", "version": version,
          "loader": "Fabric", "minecraft": args.minecraft,
          "jar": jar.name, "bytes": jar.stat().st_size, "sha256": digest,
          "unit_tests": 51, "server_and_network_checks": sum(counts.values()) + (15 if args.minecraft=='26.1.2' else 0),
          "cold_painter_checks": 22, "pre_join_painter_checks": 2,
          "checks": checks, "provenance": provenance, "screenshots": screenshots,
          "scope": "Windows localhost dedicated server and two native clients, development launches using the built mod JAR (unobfuscated Minecraft 26.1.x names). Not a claim of every menu, platform, modpack or MP3 format being tested.",
          "published": False}
production=read(ROOT/("validation/PORTING-PRODUCTION-SMOKE-"+args.minecraft+".json"))
assert production["release_sha256"]==digest and production["normal_installed_server_boot_and_stop"]=="PASS"
assert production['minecraft']==args.minecraft
result["production_server_smoke"]=production
result['companions']=['Custom Recipe 1.5.4+26.1.x']+(['Custom Loot Tables 1.2.6+26.1.2'] if args.minecraft=='26.1.2' else [])
if args.minecraft!='26.1.2':
    log=companions.parent/'clt-append-server.log'
    raw=log.read_text(encoding='utf-8',errors='replace')
    assert 'Loading Minecraft '+args.minecraft+' with Fabric Loader ' in raw
    assert 'HARD_DEP_INCOMPATIBLE_PRESELECTED customloottables 1.2.6+26.1.2' in raw
    assert 'requires version 26.1.2' in raw
    result['unsupported_companion_checks']=1
    result['unsupported_companions']=[{'mod':'customloottables','version':'1.2.6+26.1.2','result':'EXPECTED_LOADER_REJECTION','log_sha256':hashlib.sha256(log.read_bytes()).hexdigest()}]
output = ROOT / ("validation/PORTING-AUDIT-"+args.minecraft+".json")
output.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
print(json.dumps({key: value for key, value in result.items()
                  if key not in ["checks", "provenance"]}, indent=2))
