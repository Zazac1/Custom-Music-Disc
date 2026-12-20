# Issue #2 — Fabric 26.3 missing jukebox-song registry

Verified on 20 December 2026. The exact tested `1.1.5+26.3` JAR was published
on Modrinth at 09:37 UTC that day:
[Fabric 26.3 release](https://modrinth.com/mod/custom-music-disc-cmd/version/cC2UlZzJ).
The public download was re-downloaded and matched against both local SHA-256
and SHA-512. See [PUBLICATION-1.1.5.json](PUBLICATION-1.1.5.json).

## Reproduction and correction

[Issue #2](https://github.com/Zazac1/Custom-Music-Disc/issues/2) includes a client
report from Minecraft 26.3 / Custom Music Disc 1.1.3+26.3 on macOS. Its connection
identifies the server as Paper (Velocity). The client fails while finishing
configuration because `mp3musicdiscs:custom_disc` is absent from the received
`minecraft:jukebox_song` registry. The exact Minehut backend/lobby path remains
unconfirmed; the reporter has been asked for startup logs and connection details.

The original 1.1.3 JAR reproduces the same exception on a graphical Windows client
joining a local Fabric backend without Custom Music Disc. The decisive stack
trace is preserved in [issue-2/baseline-excerpt.txt](issue-2/baseline-excerpt.txt).
The failure therefore does not require either macOS or Minehut.

The item previously used `Item.Properties.jukeboxPlayable`, whose delayed
initializer calls `getOrThrow` on the custom registry key. It now resolves the
component with an optional lookup. When available, the backend's original holder
is retained, including any data-pack customization. When missing, an inline song
and inline silent sound holder preserve the existing 86401-second placeholder
and comparator output of 1 without requiring custom backend registry entries.

The registered item IDs, song data file, network protocol and storage format are
unchanged. Of 164 production classes, only `Mp3MusicDiscsMod` and its nested
`RegistryHolder` differ from 1.1.4. No audit helper is included in the release JAR.
This permits connecting to a backend without the mod; custom discs still require
an appropriately modded server for multiplayer use.

## Artifact and observed validation

- JAR: `custommusicdisc-1.1.5+26.3.jar`, 1,045,601 bytes.
- SHA-256: `228b35b03d0c7f9cc033266cf9b4b2d9932853a8e2b6db726465eb6e30e01639`.
- Environment: Windows, Adoptium Java 25.0.5.10002, Loader 0.19.5, API 0.161.0+26.3.
- 63 JUnit checks; 6 native connection checks without the backend mod; 5 with it.
- 48 two-client multiplayer checks and 2 pre-join painter checks.
- 43 dedicated-server checks, 4 persistence/restart checks and 11 cold-painter checks.
- Total: **182 positive assertions PASS, 0 FAIL**, plus a separate ordinary
  installed-server smoke test. The expected failing 1.1.3 reproduction is separate.
- The normal installed server contains only the distributed mod JAR and Fabric
  API, starts a fresh ordinary world, saves all three dimensions and stops with
  exit code 0 and no ERROR lines.

The multiplayer run exercises server-authoritative editing, denied guest writes,
catalogue and audio transfers, real jukebox insertion/removal, positional audio,
end-of-track handling, multiple jukeboxes, remote imports, sharing and recovery.
The test entrypoints are explicitly isolated by mode to prevent an unrelated
client audit from initiating a second connection.

[The compact audit](issue-2/AUDIT-1.1.5.json) records the artifact and each result
file. Detailed raw logs remain in `validation/runtime/issue-2/`.

## Limits and diagnostic observations

No macOS, Minehut or Velocity instance was exercised. Other Minecraft and loader
branches are unchanged. After the verified Modrinth publication, the maintainer
posted [the download link](https://github.com/Zazac1/Custom-Music-Disc/issues/2#issuecomment-7884344421)
and closed issue #2 as completed, as explicitly requested by Isaac. Confirmation
on the reporter's particular connection path remains outstanding; the closing
comment invites a new report if the error persists. No GitHub release was created.
The compact test audit retains its historical pre-publication status; the
publication receipt records the subsequent release and closure separately.

The synthetic flat-world QA template emits `No key layers in MapLike[{}]` while
creating test worlds; this is recorded rather than presented as a clean log.
The separate fresh normal-world installed-server test has zero ERROR lines.
The rollback check deliberately blocks its temporary save path, producing a
logged save error; rollback and subsequent 120 concurrent additions pass.

Two preliminary harness attempts are excluded: one never reached connection
because of fresh-profile UI, and one was rejected by the isolated test server's
whitelist. The final baseline and both corrected connection runs use the same
working test setup. These diagnostic attempts are not included in PASS totals.

## Re-running the checks

From the project directory, build with Java 25 and export the isolated QA launch
before starting graphical clients:

```powershell
./gradlew.bat build --no-daemon --console=plain
./gradlew.bat -p build/deep-server-project exportQaLaunch '-PqaJar=../../build/libs/custommusicdisc-1.1.5+26.3.jar' '-PqaLaunchFile=qa-launch-issue2-patched.json' --no-daemon --console=plain
python validation/Run-RegistryCompatibility.py --jar build/libs/custommusicdisc-1.1.5+26.3.jar --launch build/deep-server-project/qa-launch-issue2-patched.json
python validation/Run-RegistryCompatibility.py --jar build/libs/custommusicdisc-1.1.5+26.3.jar --launch build/deep-server-project/qa-launch-issue2-patched.json --server-modded
python validation/Run-Issue2Regression.py --launch build/deep-server-project/qa-launch-issue2-patched.json
```

On a fresh checkout, first prepare the QA project with
`validation/Prepare-DeepAudit.ps1`. The regression wrapper selects the Java
executable from PATH; `--java` can select an explicit Java 25 executable. Each
run creates a fresh owned runtime instead of overwriting prior evidence.
