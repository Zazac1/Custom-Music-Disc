"""Fail closed unless every release audit completed against the intended artifact."""
from pathlib import Path
import datetime, hashlib, json, zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / "build/libs/custommusicdisc-1.1.1+26.3.jar"
data = JAR.read_bytes()
digest = hashlib.sha256(data).hexdigest()
with zipfile.ZipFile(JAR) as archive:
    metadata = json.loads(archive.read("fabric.mod.json"))
    assert metadata["version"] == "1.1.1+26.3"
    assert not any(any(name in entry for name in ["DeepServerAudit", "DeepClientAudit", "MenuVisualAudit", "QaEvidence", "ShortcutVisualAudit"]) for entry in archive.namelist())

cases = {}
plans = {
    "candidate": {"core": 43, "restart": 4, "corrupt": 4, "future": 4, "legacy": 4,
                  "null-placement": 5, "null-table": 5, "audio-encoder": 7,
                  "audio-no-encoder": 7, "codec": 10, "storage-bounds": 6, "external-recovery": 7, "network": 47},
    "companions": {"core": 43, "clt-append": 5, "clt-replace": 5, "clt-empty": 5},
}
for variant, modes in plans.items():
    folder = ROOT / f"validation/runtime/deep-server-{variant}/evidence"
    for mode, expected in modes.items():
        rows = json.loads((folder / f"{mode}-server-results.json").read_text(encoding="utf-8"))
        provenance = json.loads((folder / f"{mode}-server-artifact.json").read_text(encoding="utf-8"))
        assert provenance["sha256"] == digest, f"{variant}/{mode}: wrong artifact"
        assert len(rows) == expected, f"{variant}/{mode}: incomplete run"
        assert all(row["status"] == "PASS" for row in rows), f"{variant}/{mode}: failed assertion"
        cases[f"{variant}/{mode}"] = len(rows)
    if variant == "candidate":
        for role in ["op", "guest"]:
            provenance = json.loads((folder / f"{role}-artifact.json").read_text(encoding="utf-8"))
            assert provenance["sha256"] == digest, f"{role}: wrong client artifact"

network_folder=ROOT/"validation/runtime/deep-server-candidate/evidence"
for name,role in [("network-op-1.png","op"),("network-guest-0.png","guest"),("network-guest-2.png","guest")]:
    provenance=json.loads((network_folder/(role+"-artifact.json")).read_text(encoding="utf-8"))
    capture=network_folder/name
    assert capture.is_file() and capture.stat().st_mtime>=provenance["started_at"], "Missing current network capture"

unit_reports = [ET.parse(path).getroot() for path in (ROOT / "build/release-project/build/test-results/test").glob("TEST*.xml")]
assert all(int(row.attrib["failures"]) == 0 and int(row.attrib["errors"]) == 0 for row in unit_reports)
unit_count = sum(int(row.attrib["tests"]) for row in unit_reports)
assert unit_count == 51, "Incomplete unit suite"

menus = ROOT / "validation/menu-audit/2026-11-30/worlds-1-1-1-paint"
manifest = json.loads((menus / "manifest.json").read_text(encoding="utf-8"))
checks = json.loads((menus / "interaction-checks.json").read_text(encoding="utf-8"))
assert len(manifest) == 34 and len(checks) == 85
assert all("error" not in row and (menus / (row["name"] + ".png")).is_file() for row in manifest)
shortcuts = ROOT / "validation/menu-audit/2026-11-30/release-1-1-1-shortcuts"
shortcut_checks = shortcut_screens = 0
for mode in ["none", "recipes", "loot", "both", "both-modmenu"]:
    report = json.loads((shortcuts / f"{mode}.json").read_text(encoding="utf-8"))
    assert len(report["screens"]) == (3 if mode == "both-modmenu" else 2)
    assert len(report["checks"]) == (4 if mode == "both-modmenu" else 3)
    assert all("error" not in row and (shortcuts / row["image"]).is_file() for row in report["screens"])
    shortcut_checks += len(report["checks"])
    shortcut_screens += len(report["screens"])

result = {
    "validated_at_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(),
    "version": metadata["version"], "file": JAR.name, "bytes": len(data),
    "sha256": digest, "sha512": hashlib.sha512(data).hexdigest(),
    "all_validation_complete": True, "junit_tests": unit_count,
    "server_and_network_checks": sum(cases.values()), "server_cases": cases,
    "network_captures": 3, "menu_captures": len(manifest), "menu_checks": len(checks),
    "shortcut_combinations": 5, "shortcut_captures": shortcut_screens, "shortcut_checks": shortcut_checks,
    "environment": {"os": "Windows", "java": 25, "minecraft": "26.3",
                    "release_loader": "0.19.5", "release_fabric_api": "0.161.0+26.3",
                    "companion_loader": "0.20.1", "companion_fabric_api": "0.165.0+26.3",
                    "custom_recipe": "1.5.3+26.3", "custom_loot_tables": "1.2.6+26.3",
                    "mod_menu": "21.0.0", "multiplayer": "isolated localhost, two native clients",
                    "audio_fixture": "25-second low-volume MP3, mono and stereo"},
}
(ROOT / "validation/AUDIT-1.1.1.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
print(json.dumps(result, indent=2))
