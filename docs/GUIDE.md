# Custom Music Disc — Fabric 26.3 guide

## Editing discs

Use the title-screen or pause-menu CMD shortcut, Mod Menu, or `/custommusicdisc`. The pause shortcut edits the current save. The title-screen entry remembers your selected library.

Import a local MP3 with its full path. Conversion runs in the background and the library shows the result. Open a disc to edit its name, description, texture and loot placements. Save the disc editor to persist changes.

Painting shortcuts: B pencil, E eraser, F fill, I colour picker, G grid, Ctrl+Z undo, Ctrl+Y or Ctrl+Shift+Z redo. Right click samples an opaque pixel. Apply stages the image in the editor draft.

## World libraries

Global discs are reusable templates. Import them into a world, export world discs back to Global, or mark a global disc All worlds. Copies have independent identifiers and settings while reusing cached audio.

## Compatibility during the rename

The visible product is **Custom Music Disc**. The internal Fabric identifier, registry namespace, Java package, existing configuration/cache paths and the legacy `/mp3musicdiscs` command remain compatible with earlier saves. `/custommusicdisc` is the documented command. Existing configurations migrate without changing the item namespace.

## Development setup

Install JDK 25 and run `./gradlew.bat build`. The bundled `libs/jlayer-1.0.1.jar` must remain available. Generated runtime profiles, caches, captured evidence and build outputs are ignored by Git.

## Validation

The JUnit suite covers disc drafts, pixel editing, configuration migration, world-library isolation and companion shortcut geometry. Use the dedicated audit tasks for actual Minecraft rendering and runtime checks:

- `validation/Capture-Menus.ps1 -Phase worlds-fr -CaptureSet worlds-publication-paint`: complete menu and painting capture flow.
- `validation/Capture-ShortcutCompatibility.ps1`: installed companion-mod combinations.
- `validation/Test-WorldScope.ps1`: two independent dedicated-server world scopes.
- `python validation/Prepare-Logo.py`: regenerate packaged logo sizes from the tracked master under `art/logo/`.

The audit source sets are excluded from the normal mod JAR. They use disposable profiles and do not validate audio playback or multiplayer audio sharing by themselves.

## Publication access

The Modrinth project is [Lpon90Qx](https://modrinth.com/project/Lpon90Qx). The API token is stored in the Windows **user** environment variable `MODRINTH_TOKEN`; read it directly with `[Environment]::GetEnvironmentVariable('MODRINTH_TOKEN', 'User')` when publishing. Never store its value in this repository or a log.
