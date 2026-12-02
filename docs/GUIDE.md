# Guide NeoForge 1.21.11

This branch uses Java 21, NeoForge 21.11.45, NeoGradle 7.1.38 and Gradle 8.14.3. Build with `./gradlew.bat build`; launch the local client/server with `./run-local-test.ps1 -Mode Client` or `-Mode Server`. Configuration is accessible from the native Mods screen. Fabric API and Mod Menu are not required.

Current target-specific checks and launch commands are documented in [validation/PORTING.md](../validation/PORTING.md). The inherited Fabric audit instructions below remain historical; do not use their results as NeoForge evidence.

## Historical Fabric guide

# Custom Music Disc — Fabric 26.3 guide

## Editing discs

Use the title-screen or pause-menu CMD shortcut, Mod Menu, or `/custommusicdisc`. The pause shortcut edits the current save. The title-screen entry remembers your selected library.

Import a local MP3 with its full path. Conversion runs in the background and the library shows the result. Open a disc to edit its name, description, texture and loot placements. Save the disc editor to persist changes.

Painting shortcuts: B pencil, E eraser, F fill, I colour picker, G grid, Ctrl+Z undo, Ctrl+Y or Ctrl+Shift+Z redo. Right click samples an opaque pixel. Apply stages the image in the editor draft.

## World libraries

Global discs are reusable templates. Import them into a world, export world discs back to Global, or mark a global disc All worlds. Copies have independent identifiers and settings while reusing cached audio.

## Multiplayer

Install the same 1.1.1+ build and Fabric API on the server and clients. Operators use `/custommusicdisc` or the server pause shortcut to edit the active server world. The editor uploads MP3 files, names, textures and loot settings; saves are accepted only with permission and the current catalogue revision. A conflicting edit requires reopening the editor before retrying.

Players select server tracks using a Blank Music Disc. Nearby clients download verified audio automatically and hear native positional playback on the Records channel. Two jukeboxes can play together; moving away, changing dimension, removing a disc or ending a track stops its sound. Returning listeners seek to the current playback time. FFmpeg is optional: the bundled decoder plays MP3 directly through Minecraft’s sound engine.

## Backups and portable sharing

Use **Backups & sharing** from the home menu. Export creates a `.zip` with a self-describing configuration and deduplicated MP3 files. Import validates the archive before displaying its disc count and a replacement confirmation. Local imports replace all stored libraries; on a server, only the current world is replaced, from the archive’s Global Library, its matching server world or its sole world library. Ambiguous multi-world archives are rejected. Imported server discs become independent world entries.

The configuration remains `config/mp3musicdiscs.json`. Each successful replacement preserves `.previous` and `.bak`; `mp3musicdiscs-backups/` retains 20 historical configuration files. `.last-known-good` retains a richer valid library even after deletions. If the primary file is missing or corrupt, a valid recovery copy can be restored; an unreadable original is preserved. A confirmed, validated external backup can repair an unreadable configuration while retaining its original bytes. Newer schema versions are never overwritten. **Recover missing discs** adds absent IDs and keeps existing edits.

Audio cache files are retained when discs are deleted; portable imports install immutable files named by SHA-256. Back up the configuration **and its audio directory** together when copying files manually. Limits: 64 MiB per MP3, 256 MiB per archive, 1024 discs per shared configuration; server catalogues are limited to 4 MiB of network metadata, including loot-table identifiers. Archive paths, duplicate entries, expanded sizes, audio checksums and MP3 decoding are checked before application.

## Compatibility during the rename

The visible product is **Custom Music Disc**. The internal Fabric identifier, registry namespace, Java package, existing configuration/cache paths and the legacy `/mp3musicdiscs` command remain compatible with earlier saves. `/custommusicdisc` is the documented command. Existing configurations migrate without changing the item namespace.

## Development setup

Install JDK 21 and run `./gradlew.bat build`. The bundled `libs/jlayer-1.0.1.jar` must remain available. Generated runtime profiles, caches, captured evidence and build outputs are ignored by Git.

## Validation

The JUnit suite covers disc drafts, pixel editing, configuration migration, world-library isolation and companion shortcut geometry. Use the dedicated audit tasks for actual Minecraft rendering and runtime checks:

- `validation/Capture-Menus.ps1 -Phase worlds-fr -CaptureSet worlds-1-1-1-paint`: complete menu and painting capture flow.
- `validation/Capture-ShortcutCompatibility.ps1`: installed companion-mod combinations.
- `validation/Test-WorldScope.ps1`: two independent dedicated-server world scopes.
- `python validation/Prepare-Logo.py`: regenerate packaged logo sizes from the tracked master under `art/logo/`.

- `validation/Run-PaintRegression.py --phase patched`: isolated title-screen painter regression after exporting its launch profile; see `validation/RELEASE-1.1.2.md`.
- `validation/Prepare-DeepAudit.ps1`, then `python validation/Run-DeepServerAudit.py --variant candidate core restart corrupt future legacy null-placement null-table codec audio-encoder audio-no-encoder storage-bounds external-recovery network`: dedicated servers and two separate native clients against the actual candidate JAR.
- `validation/Prepare-DeepAudit.ps1 -Companions`, then `python validation/Run-DeepServerAudit.py --variant companions core clt-append clt-replace clt-empty`: actual Custom Recipe/Custom Loot Tables compatibility.

The audit source sets are excluded from the normal mod JAR. They use disposable localhost profiles. Menu captures verify rendering and interaction; the deep audit separately verifies network editing, audio transfer/native playback, upload, sharing, recovery, permissions and invalid packets. Windows scripts currently point at the local JDK 21/FFmpeg installation and the adjacent companion projects; adjust those paths on another workstation. `--no-watch-fs` is required for isolated builds that use a source junction.

## Publication access

The Modrinth project is [Lpon90Qx](https://modrinth.com/project/Lpon90Qx). The API token is stored in the Windows **user** environment variable `MODRINTH_TOKEN`; read it directly with `[Environment]::GetEnvironmentVariable('MODRINTH_TOKEN', 'User')` when publishing. Never store its value in this repository or a log.
