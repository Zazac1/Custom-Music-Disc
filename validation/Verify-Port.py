"""Verify current port evidence; never reuse historical 26.3 audit counts."""
from pathlib import Path
import datetime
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
    assert artifact.get("release_sha256", artifact["sha256"]) == digest, role
    runtime = Path(artifact["runtime_path"])
    transformed = artifact["runtime_source"]
    transformed_path = Path(transformed["path"])
    assert hashlib.sha256(transformed_path.read_bytes()).hexdigest() == transformed["sha256"] == artifact["sha256"], role
    assert hashlib.sha256(runtime.read_bytes()).hexdigest() == artifact["sha256"], role
    with zipfile.ZipFile(transformed_path) as source, zipfile.ZipFile(runtime) as snapshot:
        names = [name for name in source.namelist() if name.endswith(".class")]
        assert names and all(source.read(name) == snapshot.read(name) for name in names), role
    log = (folder.parent / (role + ".log")).read_text(encoding="utf-8", errors="replace")
    assert "Loading Minecraft 1.21.10 with Fabric Loader 0.20.1" in log, role
    assert "Invalid sounds.json" not in log and "Invalid volume" not in log, role
    provenance.append({"run": role, "release_sha256": digest,
                       "runtime_sha256": artifact["sha256"], "runtime_source": transformed,
                       "unchanged_remapped_classes": len(names)})
    return artifact


smoke = read(ROOT / "validation/PORTING-PRODUCTION-SMOKE.json")
assert smoke["release_sha256"] == digest and smoke["normal_installed_server_boot_and_stop"] == "PASS"
assert smoke["minecraft"] == "1.21.10" and smoke["java"] == "21"

candidate = ROOT / "validation/runtime/deep-server-candidate/evidence"
counts = {"core": 43, "restart": 4, "corrupt": 4, "future": 4, "legacy": 4,
          "codec": 10, "storage-bounds": 6, "external-recovery": 7,
          "null-placement": 5, "null-table": 5, "network": 48}
for mode, count in counts.items():
    evidence(candidate, mode + "-server", count)
for role in ["op", "guest"]:
    evidence(candidate, role, 1)
companions = ROOT / "validation/runtime/deep-server-companions/evidence"
for mode in ["clt-append", "clt-replace", "clt-empty"]:
    evidence(companions, mode + "-server", 5)

screenshots = []
for phase in ["patched", "companions"]:
    folder = ROOT / f"validation/runtime/issue-1/{phase}/evidence"
    artifact = evidence(folder, "paint-" + phase, 13)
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
    # The red close icon must stay inside its 100x20 logical-pixel footer button.
    red = [(x, y) for y in range(530, 720) for x in range(1280)
           if (lambda p: p[0] > 120 and p[1] < 75 and p[2] < 75)(image.getpixel((x, y)))]
    assert red and all(432 <= x < 632 and 664 <= y < 704 for x, y in red), phase
    screenshots.append({"phase": phase, "sha256": hashlib.sha256(capture.read_bytes()).hexdigest(),
                        "label_and_close_icon_checks": "PASS"})

suites = [ET.parse(path).getroot() for path in (ROOT / "build/test-results/test").glob("TEST-*.xml")]
assert sum(int(s.attrib["tests"]) for s in suites) == 51
assert all(int(s.attrib["failures"]) == 0 and int(s.attrib["errors"]) == 0
           and int(s.attrib["skipped"]) == 0 for s in suites)
with zipfile.ZipFile(jar) as archive:
    manifest = json.loads(archive.read("fabric.mod.json"))
    assert manifest["version"] == version
    assert manifest["depends"]["minecraft"] == props["minecraft_version"]
    assert manifest["depends"]["java"] == ">=21"
    assert manifest["icon"] in archive.namelist()
    sound_metadata = json.loads(archive.read("assets/mp3musicdiscs/sounds.json"))
    assert all(sound.get("volume", 1) > 0 for entry in sound_metadata.values()
               for sound in entry.get("sounds", []) if isinstance(sound, dict))
    assert not any(name.startswith("org/lwjgl/") for name in archive.namelist())
    assert not any("Audit" in name or "QaEvidence" in name for name in archive.namelist())
result = {"validated_at_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(),
          "base": "1.1.2+26.3 / 2f4e908", "version": version,
          "loader": "Fabric", "minecraft": props["minecraft_version"],
          "jar": jar.name, "bytes": jar.stat().st_size, "sha256": digest,
          "unit_tests": 51, "server_and_network_checks": sum(counts.values()) + 15,
          "cold_painter_checks": 26, "pre_join_painter_checks": 2,
          "checks": checks, "provenance": provenance, "screenshots": screenshots,
          "scope": "Windows localhost dedicated server and two native clients, development launches using the built mod JAR (Loom remaps it to Mojang names on 1.21.10). Not a claim of every menu, platform, modpack or MP3 format being tested.",
          "production_server_smoke": smoke, "published": False}
output = ROOT / "validation/PORTING-AUDIT.json"
output.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
print(json.dumps({key: value for key, value in result.items()
                  if key not in ["checks", "provenance"]}, indent=2))
