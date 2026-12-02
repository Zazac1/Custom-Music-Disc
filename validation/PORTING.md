# Fabric 1.21.1 — patch 1.1.3, 2026-12-02

Patch to the previously published `1.1.2+1.21.1`. Historical evidence remains in that release tag; this report and [PORTING-AUDIT.json](PORTING-AUDIT.json) describe the newly tested artifact.

## Changes

- Restores disc-list double-click activation through the native legacy input bridge, verified alone and with the companion mods.
- Uses a valid positive volume for the silent placeholder resource so Minecraft accepts sounds.json; the silent OGG audio bytes remain unchanged.
- Updates the mod-list icon and title/pause menu shortcut logos to the selected transparent 512-pixel equalizer design.

## Verified artifact and tests

- `custommusicdisc-1.1.3+1.21.1.jar`, 946493 bytes.
- SHA-256: `42baefc6a7410aa1dc98be304827493f5228a5f4b7bbe94028e37f7779fecfe6`.
- **232 checks PASS** on this exact release: 51 unit regressions, 155 dedicated-server/network/companion checks, 24 cold painter checks, 2 pre-join previews.
- The native painter runs both alone and with Custom Recipe and Custom Loot Tables. Screenshot checks verify button labels and close-icon bounds. Logs are checked for invalid sound resources and failed mixin/reload initialization.
- Two separate native clients verify permissions, world catalogues, audio/texture transfer, positional jukeboxes, remote edits, uploads, portable sharing and recovery.

The previous and new JARs contain the same 165 production class names. Changed class bytes: `fr/zazac1/mp3musicdiscs/client/LegacyInputScreen.class`.

The clean distributed JAR also passed ordinary installed-server startup/shutdown; log SHA-256 `849ca702ffdeea9e9d5f14fb8679d9dc88b7704b78704364c06f06440dd2e113`.

Testing uses isolated Windows localhost profiles. This is targeted regression coverage, not a claim that every operating system, menu, modpack or MP3 encoding was tested. Install matching loader/game builds on both server and clients. Publication receipts are recorded only after both downloads are verified.
