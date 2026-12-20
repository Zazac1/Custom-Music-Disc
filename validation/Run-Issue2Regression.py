"""Run the existing multiplayer, persistence and cold-painter checks in a fresh QA runtime."""
from pathlib import Path
import argparse, importlib.util, json, shutil, uuid

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--launch", type=Path, required=True)
    parser.add_argument("--java", type=Path, default=shutil.which("java"))
    args = parser.parse_args()
    spec = importlib.util.spec_from_file_location("deep_audit", ROOT / "validation/Run-DeepServerAudit.py")
    deep = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(deep)
    deep.JAVA = args.java.resolve()
    deep.LAUNCH = args.launch.resolve()
    deep.RUNTIME = ROOT / "validation/runtime/issue-2" / ("regressions-" + str(uuid.uuid4())[:8])
    deep.EVIDENCE = deep.RUNTIME / "evidence"
    deep.EVIDENCE.mkdir(parents=True)
    print("RUNTIME", deep.RUNTIME, flush=True)
    deep.network()
    for mode in ["core", "restart"]:
        deep.run_case(mode)
    profile = deep.RUNTIME / "cold-painter"
    profile.mkdir()
    (profile / "options.txt").write_text(
        "lang:en_us\nguiScale:2\nmaxFps:30\nrenderDistance:2\nsimulationDistance:5\n", encoding="utf-8")
    process = deep.launch("client", "cold-painter", "paint-cold", profile,
                          ["--gameDir", str(profile), "--width", "1280", "--height", "720"])
    try:
        code = process.wait(timeout=180)
    finally:
        if process.poll() is None:
            process.terminate()
            process.wait(timeout=15)
    rows = json.loads((deep.EVIDENCE / "cold-painter-results.json").read_text(encoding="utf-8"))
    assert code == 0 and len(rows) == 11 and all(row["status"] == "PASS" for row in rows)
    assert (deep.EVIDENCE / "cold-painter.png").exists()
    print("cold-painter 11 PASS", flush=True)


if __name__ == "__main__":
    main()
