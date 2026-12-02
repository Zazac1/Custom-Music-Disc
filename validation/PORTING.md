# Fabric 1.20.1 — patch 1.1.3, 2026-12-02

Patch to the previously published `1.1.2+1.20.1`. Historical evidence remains in that release tag; this report and [PORTING-AUDIT.json](PORTING-AUDIT.json) describe the newly tested artifact.

## Changes

- Restores disc-list double-click activation through the native legacy input bridge, verified alone and with the companion mods.
- Updates the mod-list icon and title/pause menu shortcut logos to the selected transparent 512-pixel equalizer design.

## Verified artifact and tests

- `custommusicdisc-1.1.3+1.20.1.jar`, 580336 bytes.
- SHA-256: `8020d90af63109e046b7652b52b3e418805f20e1c50c175bb9e9f9b72463b770`.
- **235 checks PASS** on this exact release: 51 unit regressions, 158 dedicated-server/network/companion checks, 24 cold painter checks, 2 pre-join previews.
- The native painter runs both alone and with Custom Recipe and Custom Loot Tables. Screenshot checks verify button labels and close-icon bounds. Logs are checked for invalid sound resources and failed mixin/reload initialization.
- Two separate native clients verify permissions, world catalogues, audio/texture transfer, positional jukeboxes, remote edits, uploads, portable sharing and recovery.

The previous and new JARs contain the same 175 production class names. Changed class bytes: `fr/zazac1/mp3musicdiscs/client/LegacyInputScreen.class`.

The clean distributed JAR also passed ordinary installed-server startup/shutdown; log SHA-256 `e469d60c4b7e6d07c4a655ae656748afdcea661cf6e369145ac20736958f1adb`.

Testing uses isolated Windows localhost profiles. This is targeted regression coverage, not a claim that every operating system, menu, modpack or MP3 encoding was tested. Install matching loader/game builds on both server and clients. Publication receipts are recorded only after both downloads are verified.
