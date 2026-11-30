# Custom Music Disc 1.1.1 — release validation

Validated on **30 November 2026**, Fabric / Minecraft **26.3**, Windows and JDK 25.

The normal production JAR was built without audit source sets. All final dedicated-server and network runs verified the same SHA-256 artifact, with immutable per-hash runtime copies so rebuilding cannot alter a running test.

| Validation | Completed |
| --- | ---: |
| JUnit regression tests | 51 |
| Dedicated-server and network checks | 211 |
| Menu layout/interaction checks | 85 |
| Full menu screenshots | 34 |
| Companion shortcut combinations | 5 |
| Shortcut checks / screenshots | 16 / 11 |
| Native multiplayer screenshots | 3 |

Every required check passed. Machine-readable counts and artifact hashes: [AUDIT-1.1.1.json](AUDIT-1.1.1.json).

## Fixes and coverage

- **Loot:** weighted shared pools, exact and ranged quantities, count/weight bounds, disabled and malformed placements, preserved vanilla loot, and real Custom Loot Tables append/replace/empty overlays. Statistical fixtures include 10,000 rolls for a 1:3 pool and 1,000 dungeon samples.
- **Storage:** restart persistence, world isolation, legacy migration, corrupt and future schemas, failed temporary writes, 120 concurrent configuration changes, bounded history, independent recovery copies and safe oversized-write refusal.
- **Portable backups:** all libraries, painted pixels, settings and deduplicated MP3 files; rejected traversal, unknown/missing archive entries, invalid formats, missing audio and unsafe source references. Explicit external recovery repairs an unreadable primary while preserving its original bytes; newer schemas stay protected. Ambiguous multi-world imports are refused before replacement.
- **Multiplayer:** two separate native clients connected to an isolated localhost dedicated server; permissions, active-world catalogue, names, held-hand checks, unavailable IDs/audio, packet spam, operator saves, observer catalogue refresh, stale/forged/corrupt writes, valid and invalid MP3 uploads, export/import, deletion and recovery.
- **Audio:** validated mono/stereo MP3 fixtures, Unicode filenames, with and without FFmpeg; decoded PCM fed through Minecraft's native positional Records sound channel, two concurrent jukeboxes, a nearby observer, range exit/return, actual track completion and independent ejection.
- **UI:** 320×240, 480×270 and 640×360 logical viewports; bounds, overlap, centered contents, text fields, modal input isolation, painter interactions and the new backup/sharing screens. All five installed companion combinations were launched, including Mod Menu.

Release dependency baseline: Loader 0.19.5 / Fabric API 0.161.0+26.3. Companion runtime: Loader 0.20.1 / API 0.165.0+26.3, Custom Recipe 1.5.3+26.3, Custom Loot Tables 1.2.6+26.3 and optional Mod Menu 21.0.0.

The audio fixture is a 25-second low-volume tone. Native sound-engine activity and nonempty decoded PCM were checked; this is an automated localhost regression matrix, not a claim to have tested every possible MP3 or deployment environment.

## Reproduction

```powershell
./validation/Build-Release.ps1
./validation/Prepare-DeepAudit.ps1
python validation/Run-DeepServerAudit.py --variant candidate core restart corrupt future legacy null-placement null-table audio-encoder audio-no-encoder codec storage-bounds external-recovery network
./validation/Prepare-DeepAudit.ps1 -Companions
python validation/Run-DeepServerAudit.py --variant companions core clt-append clt-replace clt-empty
./validation/Capture-Menus.ps1 -Phase worlds-fr -CaptureSet worlds-1-1-1-paint
./validation/Capture-ShortcutCompatibility.ps1 -CaptureSet release-1-1-1-shortcuts -LogoCapture
python validation/Summarize-ReleaseAudit.py
```

These scripts use isolated profiles under ignored `validation/runtime/`. Adjust workstation-specific JDK/FFmpeg paths and adjacent companion-project locations where necessary. Native logs, detailed per-case JSON and original PNGs stay in the local validation folders; the public summary is tracked. Partial runs and mismatched artifacts fail validation.

## Artifact

- File: `custommusicdisc-1.1.1+26.3.jar`
- Size: **978701 bytes**
- SHA-256: `776dd7ed50f3158a05556026044be75a71450ac5ba40f333fc0b7a9fa3e71f09`
- SHA-512: `53385ad36407934d3b91fa403ca2d5cb57630180678abc25743a44f4c5acffd9211420ccf7c690c5e77cb105967ba8a6ce82f198c92abbf7f65babaeac295b2c`

Existing item/configuration namespaces and the legacy command alias remain compatible. Version 1.1.1 is required on both server and clients for the new multiplayer protocol. The previous 1.1.0 release is retained; the two earlier alphas were already removed during the 1.1.0 publication.
