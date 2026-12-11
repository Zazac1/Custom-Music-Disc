"""Run isolated dedicated-server and two-client regressions against an actual mod JAR."""
from pathlib import Path
import argparse, hashlib, json, os, socket, subprocess, time, uuid, wave, math, struct, shutil, zipfile

ROOT = Path(__file__).resolve().parents[1]
PROJECT = ROOT / "build/deep-server-project"
RUNTIME = ROOT / "validation/runtime/deep-server"
EVIDENCE = RUNTIME / "evidence"
JAVA = Path("C:/Users/isaac/Documents/MyMinecraftMods/OnModrinth/CustomRecipies/validation/toolchains/jdk8u504-b01/bin/java.exe")
LAUNCH = PROJECT / 'qa-launch.json'
EXPECTED_NETWORK_CASES = 48

def launch(side, role, mode, directory, extra=None, properties=None, process_env=None):
    document = json.loads(LAUNCH.read_text(encoding="utf-8"))
    spec = document[side]
    source = document.get("artifact")
    if source:
        assert hashlib.sha256(Path(source["path"]).read_bytes()).hexdigest() == source["sha256"], "Mod JAR changed; prepare the audit again"
    directory.mkdir(parents=True, exist_ok=True)
    log = (RUNTIME / (role + ".log")).open("w", encoding="utf-8")
    flags = list(spec["jvm"]) if document.get("loader") in ("neoforge","forge") else list(dict.fromkeys(flag for flag in spec["jvm"] if not flag.startswith("@")))
    if document.get("loader") in ("neoforge","forge"):
        flags=[flag for flag in flags if not flag.startswith(('-Xmx','-Xms'))]
        flags+=['-Xmx1G' if side=='client' else '-Xmx768M','-XX:StackShadowPages=32','-Dfile.encoding=UTF-8']
    # ForgeGradle exports quoted legacy Windows JVM properties; subprocess quotes each argument itself.
    flags = [flag[1:-1] if len(flag) >= 2 and flag.startswith('"') and flag.endswith('"') else flag for flag in flags]
    flags += [f"-Dcmd.qa.root={EVIDENCE}", f"-Dcmd.qa.role={role}", f"-Dcmd.qa.mode={mode}"]
    flags += [f"-D{k}={v}" for k,v in (properties or {}).items()]
    args = extra or []
    native=document.get("loader") in ("neoforge","forge")
    companion_evidence=[]
    if native:
        artifact=Path(document["bundle"]["path"]);data=artifact.read_bytes();digest=hashlib.sha256(data).hexdigest()
        assert digest==document["bundle"]["sha256"],"Audit bundle changed; prepare again"
        runtime_source=document.get('runtime_artifact',source)
        assert hashlib.sha256(Path(runtime_source['path']).read_bytes()).hexdigest()==runtime_source['sha256']
        with zipfile.ZipFile(runtime_source["path"]) as original,zipfile.ZipFile(artifact) as bundle:
            assert all(original.read(n)==bundle.read(n) for n in original.namelist() if n.endswith('.class'))
        mods=directory/'mods';mods.mkdir(exist_ok=True)
        assert mods.resolve().is_relative_to((ROOT/'validation/runtime').resolve())
        companions=document.get('companions',[])+(document.get('client_companions',[]) if side=='client' else [])
        expected_names={artifact.name}|{Path(companion).name for companion in companions}
        # Private QA profiles may retain older remapped versions after a rebuild.
        for previous in mods.glob('*.jar'):
            if previous.name in expected_names:continue
            assert previous.name.startswith(('custommusicdisc-','customrecipe-','customloottables-','cloth-config-')),previous
            assert previous.resolve().parent==mods.resolve()
            previous.unlink()

        snapshot=mods/artifact.name
        if not snapshot.exists() or snapshot.read_bytes()!=data:snapshot.write_bytes(data)
        for companion in companions:shutil.copy2(companion,mods/Path(companion).name)
        assert {file.name for file in mods.glob('*.jar')}==expected_names
        companion_evidence=[{'name':Path(companion).name,'sha256':hashlib.sha256((mods/Path(companion).name).read_bytes()).hexdigest()} for companion in companions]
        classpath=spec['classpath']
        overrides={arg for arg in args if arg.startswith('--')}
        base=[];index=0
        while index<len(spec['args']):
            arg=spec['args'][index]
            if arg in overrides:
                index+=2 if index+1<len(spec['args']) and not spec['args'][index+1].startswith('--') else 1
                continue
            base.append(arg);index+=1
        args=[*base,*args]
        process_env=(process_env or os.environ).copy();process_env.update(spec.get('environment',{}))
    else:
        artifacts=[Path(part) for part in spec["classpath"].split(os.pathsep) if Path(part).name.startswith("custommusicdisc-") and part.endswith(".jar")]
        assert len(artifacts)==1, "Expected exactly one actual mod JAR on the test classpath"
        artifact=artifacts[0];data=artifact.read_bytes();digest=hashlib.sha256(data).hexdigest()
        snapshot=ROOT/"build/qa-artifacts"/digest/artifact.name;snapshot.parent.mkdir(parents=True,exist_ok=True)
        if not snapshot.exists():
            temporary=snapshot.with_suffix("."+str(uuid.uuid4())+".tmp");temporary.write_bytes(data);temporary.replace(snapshot)
        assert hashlib.sha256(snapshot.read_bytes()).hexdigest()==digest
        classpath=spec["classpath"].replace(str(artifact),str(snapshot))
    command=[str(JAVA),*flags,"-cp",classpath,spec["main"],*args]
    (EVIDENCE/(role+"-artifact.json")).write_text(json.dumps({"path":str(artifact),"runtime_path":str(snapshot),"bytes":len(data),"sha256":digest,"release_sha256":source["sha256"] if source else digest,"runtime_source":document.get("runtime_artifact",source),"companions":companion_evidence,"started_at":time.time()},indent=2),encoding="utf-8")
    process = subprocess.Popen(command, cwd=directory, env=process_env, stdout=log, stderr=subprocess.STDOUT,
                               creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    log.close()
    return process

def properties(folder, port=0):
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (folder / "server.properties").write_text(
        f"level-name=qa-world\nonline-mode=false\nserver-ip=127.0.0.1\nserver-port={port}\n"
        "view-distance=2\nsimulation-distance=2\nmax-players=4\nlevel-type=flat\n"
        "spawn-protection=0\nallow-flight=true\nwhite-list=false\nenforce-whitelist=false\ndifficulty=peaceful\nspawn-monsters=false\nspawn-animals=false\n", encoding="utf-8")

def run_case(mode):
    folder = RUNTIME / (("external-recovery-"+str(uuid.uuid4())) if mode=="external-recovery" else "core" if mode == "restart" else mode)
    properties(folder)
    config = folder / "config/mp3musicdiscs.json"
    config.parent.mkdir(parents=True, exist_ok=True)
    if mode in ["corrupt","external-recovery"]: config.write_text('{"schema_version":', encoding="utf-8")
    if mode == "future": config.write_text('{"schema_version":999,"future_content":[1,2,3]}', encoding="utf-8")
    if mode == "legacy": config.write_text('[{"id":"legacy-track","name":"Legacy disc"}]', encoding="utf-8")
    environment=None
    if mode.startswith('audio-'):
        environment=os.environ.copy()
        encoder=next(Path("C:/Users/isaac/AppData/Local/Microsoft/WinGet/Packages").glob("Gyan.FFmpeg_*/ffmpeg-*/bin/ffmpeg.exe"))
        empty=folder/'empty-path';empty.mkdir(exist_ok=True)
        environment['PATH']=str(encoder.parent)+os.pathsep+environment.get('PATH','') if mode=='audio-encoder' else str(empty)
    report = EVIDENCE / (mode + "-server-results.json")
    report.unlink(missing_ok=True)
    process = launch("server", mode + "-server", mode, folder, ["nogui"], {'cmd.qa.tone':RUNTIME/'tone.mp3'},environment)
    try: code = process.wait(timeout=180)
    except subprocess.TimeoutExpired:
        process.terminate();process.wait(timeout=15)
        raise RuntimeError(f"{mode}: server failed to finish; see {mode}-server.log")
    report = EVIDENCE / (mode + "-server-results.json")
    if code or not report.exists(): raise RuntimeError(f"{mode}: exit {code}; see {mode}-server.log")
    rows = json.loads(report.read_text(encoding="utf-8"))
    print(mode, {state:sum(r["status"]==state for r in rows) for state in ["PASS","FAIL"]}, flush=True)
    if any(row["status"]=="FAIL" for row in rows): raise RuntimeError(f"{mode}: assertions failed; inspect evidence")
    expected={"core":48,"restart":4,"corrupt":4,"future":4,"legacy":4,"null-placement":5,"null-table":5,"codec":10,"storage-bounds":6,"external-recovery":7}
    count=7 if mode.startswith("audio-") else 5 if mode.startswith("clt-") else expected[mode]
    if len(rows)!=count: raise RuntimeError(f"{mode}: incomplete run ({len(rows)}/{count} checks); inspect server log")

def network():
    # Only this harness's small control files are removed; never touch user profiles.
    for pattern in ["op-action*.json", "guest-action*.json", "op-response-*.json", "guest-response-*.json", "network-ready.json"]:
        for file in EVIDENCE.glob(pattern):
            assert file.resolve().parent == EVIDENCE.resolve()
            file.unlink()
    tone=RUNTIME/"tone.mp3"
    if not tone.exists():
        wav=RUNTIME/"tone.wav"
        with wave.open(str(wav),"wb") as stream:
            stream.setnchannels(1);stream.setsampwidth(2);stream.setframerate(22050)
            stream.writeframes(b"".join(struct.pack("<h",int(100*math.sin(i*2*math.pi*440/22050))) for i in range(22050*25)))
        ffmpeg=next(Path("C:/Users/isaac/AppData/Local/Microsoft/WinGet/Packages").glob("Gyan.FFmpeg_*/ffmpeg-*/bin/ffmpeg.exe"))
        subprocess.run([str(ffmpeg),"-v","error","-y","-i",str(wav),"-c:a","libmp3lame","-q:a","7",str(tone)],check=True)
    # Exercise stereo MP3 input; Minecraft's positional stream must downmix it to mono.
    stereo=RUNTIME/"stereo/tone.mp3";stereo.parent.mkdir(parents=True,exist_ok=True)
    encoder=next(Path("C:/Users/isaac/AppData/Local/Microsoft/WinGet/Packages").glob("Gyan.FFmpeg_*/ffmpeg-*/bin/ffmpeg.exe"))
    subprocess.run([str(encoder),"-v","error","-y","-i",str(tone),"-ac","2",str(stereo)],check=True)
    tone=stereo
    with socket.socket() as probe:
        probe.bind(("127.0.0.1",0));port=probe.getsockname()[1]
    folder=RUNTIME/"network";serverdir=folder/"server";properties(serverdir,port)
    with (serverdir/"server.properties").open("a",encoding="utf-8") as stream:stream.write("enforce-secure-profile=false\ngamemode=creative\nforce-gamemode=true\n")
    # Reset only the two explicitly owned QA players, so a past death cannot affect a new run.
    for name in ["CMD_QA_OP", "CMD_QA_GUEST"]:
        identity=str(uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:"+name).encode()).digest(),version=3))
        for suffix in [".dat", ".dat_old"]:
            player_file=serverdir/"qa-world/playerdata"/(identity+suffix)
            assert player_file.resolve().is_relative_to(RUNTIME.resolve())
            player_file.unlink(missing_ok=True)
    processes=[launch("server","network-server","network",serverdir,["nogui"],{"cmd.qa.tone":tone})]
    try:
        deadline=time.monotonic()+180
        while not (EVIDENCE/"network-ready.json").exists():
            if processes[0].poll() is not None:raise RuntimeError("Network server exited; inspect network-server.log")
            if time.monotonic()>deadline:raise RuntimeError("Network server did not become ready")
            time.sleep(0.2)
        for role,name in [("op","CMD_QA_OP"),("guest","CMD_QA_GUEST")]:
            if role == "guest":
                # Separate vanilla login handshakes; the scenario still has two concurrent clients.
                login_deadline=time.monotonic()+180
                while True:
                    server_log=(RUNTIME/"network-server.log").read_text(encoding="utf-8",errors="replace")
                    if any("CMD_QA_OP[" in line and "logged in" in line for line in server_log.splitlines()):break
                    if processes[0].poll() is not None:raise RuntimeError("Server exited while waiting for the first login")
                    if len(processes)>1 and processes[1].poll() is not None:raise RuntimeError("First native client exited; inspect op.log")
                    if time.monotonic()>login_deadline:raise RuntimeError("First native client did not finish login")
                    time.sleep(.2)
            profile=folder/role;profile.mkdir(parents=True,exist_ok=True)
            (profile/"options.txt").write_text("lang:en_us\nonboardAccessibility:false\nguiScale:2\nrenderDistance:2\nsimulationDistance:5\nmaxFps:30\npauseOnLostFocus:false\n",encoding="utf-8")
            user_id=str(uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:"+name).encode()).digest(),version=3))
            processes.append(launch("client",role,"network",profile,["--username",name,"--uuid",user_id,"--gameDir",str(profile),"--width","960","--height","600"],{"cmd.qa.address":f"127.0.0.1:{port}","cmd.qa.tone":tone,"cmd.qa.paint-before-connect":"true"}))
        deadline=time.monotonic()+420
        server_finished=None
        while any(p.poll() is None for p in processes):
            if time.monotonic()>deadline:raise RuntimeError("Network test timed out; inspect actor logs")
            if processes[0].poll() is not None:
                if server_finished is None:server_finished=time.monotonic()
                elif time.monotonic()-server_finished>15:raise RuntimeError("Server stopped before the clients completed; inspect server evidence")
            if processes[0].poll() is not None and any(p.poll() not in (None,0) for p in processes):raise RuntimeError("Network process failed")
            time.sleep(0.5)
        for p in processes:
            if p.returncode:raise RuntimeError(f"Network actor exited {p.returncode}")
        rows=json.loads((EVIDENCE/"network-server-results.json").read_text(encoding="utf-8"))
        print("network", {state:sum(r["status"]==state for r in rows) for state in ["PASS","FAIL"]},flush=True)
        if any(row["status"]=="FAIL" for row in rows): raise RuntimeError("Network assertions failed; inspect evidence")
        if len(rows)!=EXPECTED_NETWORK_CASES: raise RuntimeError(f"Incomplete network run: {len(rows)}/{EXPECTED_NETWORK_CASES} checks")
    finally:
        for p in processes:
            if p.poll() is None:p.terminate()

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument('--variant', choices=['candidate','companions'], default='candidate')
    parser.add_argument("cases", nargs="*", default=["core", "restart", "corrupt", "future", "legacy"])
    args=parser.parse_args()
    if args.variant!='release':
        RUNTIME=ROOT/('validation/runtime/deep-server-'+args.variant)
        EVIDENCE=RUNTIME/'evidence'
        LAUNCH=(ROOT/'build/deep-server-companions-project' if args.variant=='companions' else PROJECT)/('qa-launch-'+args.variant+'.json')
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    tone=RUNTIME/"tone.mp3"
    if not tone.exists():
        wav=RUNTIME/"tone.wav"
        with wave.open(str(wav),"wb") as stream:
            stream.setnchannels(1);stream.setsampwidth(2);stream.setframerate(22050)
            stream.writeframes(b"".join(struct.pack("<h",int(100*math.sin(i*2*math.pi*440/22050))) for i in range(22050*25)))
        encoder=next(Path("C:/Users/isaac/AppData/Local/Microsoft/WinGet/Packages").glob("Gyan.FFmpeg_*/ffmpeg-*/bin/ffmpeg.exe"))
        subprocess.run([str(encoder),"-v","error","-y","-i",str(wav),"-c:a","libmp3lame","-q:a","7",str(tone)],check=True)
    for mode in args.cases:
        if mode=="network":network()
        else:run_case(mode)
