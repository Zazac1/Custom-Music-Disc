"""Issue #2: connect a graphical modded client to an isolated backend with/without CMD."""
from pathlib import Path
import argparse, hashlib, json, os, shutil, socket, subprocess, time, uuid

ROOT = Path(__file__).resolve().parents[1]
JAVA = Path(shutil.which("java"))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--launch", type=Path, required=True)
    parser.add_argument("--expect-missing", action="store_true")
    parser.add_argument("--server-modded", action="store_true")
    args = parser.parse_args()
    jar = args.jar.resolve()
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    label = "baseline" if args.expect_missing else "modded" if args.server_modded else "unmodded"
    run = ROOT / "validation/runtime/issue-2" / (label + "-" + str(uuid.uuid4())[:8])
    evidence = run / "evidence"
    evidence.mkdir(parents=True)
    spec = json.loads(args.launch.read_text(encoding="utf-8"))
    processes = []

    def launch(side, directory):
        directory.mkdir(parents=True, exist_ok=True)
        data = spec[side]
        cp = data["classpath"].split(os.pathsep)
        cp = [str(jar) if Path(p).name.startswith("custommusicdisc-") and p.endswith(".jar") else p for p in cp]
        if side == "server":
            cp = [p for p in cp if not ("deep-server-project" in p and ("classes" in p or "resources" in p))]
            if not args.server_modded:
                cp = [p for p in cp if Path(p) != jar]
        flags = list(dict.fromkeys(f for f in data["jvm"] if not f.startswith("@")))
        flags += [f"-Dcmd.qa.root={evidence}", "-Dcmd.qa.mode=registry-compat",
                  "-Dcmd.qa.role=registry-client", f"-Dcmd.qa.address=127.0.0.1:{port}",
                  f"-Dcmd.qa.server-modded={str(args.server_modded).lower()}"]
        flags.append("-Dfabric.classPathGroups=" + ("" if side == "server" else os.pathsep.join(
            p for p in cp if "deep-server-project" in p and ("classes" in p or "resources" in p))))
        extra = ["nogui"] if side == "server" else ["--username", "CMD_REGISTRY_QA",
                "--uuid", str(uuid.uuid4()), "--gameDir", str(directory), "--width", "960", "--height", "600"]
        with (run / (side + ".log")).open("w", encoding="utf-8") as log:
            p = subprocess.Popen([str(JAVA), *flags, "-cp", os.pathsep.join(cp), data["main"], *extra],
                                 cwd=directory, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT,
                                 creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        processes.append(p)
        return p

    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        port = probe.getsockname()[1]
    serverdir = run / "server"
    serverdir.mkdir()
    (serverdir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (serverdir / "server.properties").write_text(
        f"online-mode=false\nserver-ip=127.0.0.1\nserver-port={port}\nlevel-name=qa-world\n"
        "view-distance=2\nsimulation-distance=2\nspawn-protection=0\nenforce-secure-profile=false\n"
        "difficulty=peaceful\nlevel-type=minecraft:flat\nwhite-list=false\nenforce-whitelist=false\n",
        encoding="utf-8")
    # launch() accepts an existing profile prepared exclusively by this harness.
    try:
        server = launch("server", serverdir / ".")
        deadline = time.monotonic() + 140
        while 'Done (' not in (run / "server.log").read_text(encoding="utf-8", errors="replace"):
            if server.poll() is not None or time.monotonic() > deadline:
                raise RuntimeError(f"Server did not start: {run}")
            time.sleep(.5)
        client = launch("client", run / "client")
        client.wait(timeout=230)
        reports = list((run / "client").rglob("disconnect-*.txt"))
        traces = (run / "client.log").read_text(encoding="utf-8", errors="replace")
        traces += "\n" + "\n".join(p.read_text(encoding="utf-8", errors="replace") for p in reports)
        missing = "Missing element ResourceKey[minecraft:jukebox_song / mp3musicdiscs:custom_disc]" in traces
        resultfile = evidence / "registry-client-results.json"
        rows = json.loads(resultfile.read_text()) if resultfile.exists() else []
        passed = missing if args.expect_missing else (
            client.returncode == 0 and not missing and len(rows) == (5 if args.server_modded else 6)
            and all(r["status"] == "PASS" for r in rows))
        result = {"issue": 2, "label": label, "artifact": str(jar), "sha256": digest,
                  "java": str(JAVA), "runtime": str(run), "expected_missing_reproduced": missing,
                  "client_exit": client.returncode, "assertions": rows, "passed": passed,
                  "scope": "Windows localhost Fabric backend, no Minehut proxy or macOS"}
        (run / "result.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
        print(json.dumps({k: v for k, v in result.items() if k != "assertions"}), flush=True)
        if not passed:
            raise RuntimeError(f"Registry regression did not meet its contract: {run}")
    finally:
        for p in reversed(processes):
            if p.poll() is None:
                if p is processes[0]:
                    try:
                        p.stdin.write(b"stop\n"); p.stdin.flush(); p.wait(timeout=35)
                    except (OSError, subprocess.TimeoutExpired):
                        p.terminate(); p.wait(timeout=15)
                else:
                    p.terminate(); p.wait(timeout=15)


if __name__ == "__main__":
    main()
