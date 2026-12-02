# Fabric 26.2 — patch 1.1.3, 2026-12-03

Patch to the previously published `1.1.2+26.2`. Historical evidence remains in that release tag; this report and [PORTING-AUDIT.json](PORTING-AUDIT.json) describe the newly tested artifact.

## Changes

- Uses a valid positive volume for the silent placeholder resource so Minecraft accepts sounds.json; the silent OGG audio bytes remain unchanged.
- Updates the mod-list icon and title/pause menu shortcut logos to the selected transparent 512-pixel equalizer design.

## Verified artifact and tests

- `custommusicdisc-1.1.3+26.2.jar`, 932577 bytes.
- SHA-256: `1c74206ddbcf578fde53f5b9f2f4e25a936e54b559a2c74cc161ffa516907b8e`.
- **230 checks PASS** on this exact release: 51 unit regressions, 155 dedicated-server/network/companion checks, 22 cold painter checks, 2 pre-join previews.
- The native painter runs both alone and with Custom Recipe and Custom Loot Tables. Screenshot checks verify button labels and close-icon bounds. Logs are checked for invalid sound resources and failed mixin/reload initialization.
- Two separate native clients verify permissions, world catalogues, audio/texture transfer, positional jukeboxes, remote edits, uploads, portable sharing and recovery.

The previous and new JARs contain the same 161 production class names. Changed class bytes: none.

The clean distributed JAR also passed ordinary installed-server startup/shutdown; log SHA-256 `b2a0048fdfc0d77da47ffe860b6a72c74a48df1f3e75143884385f7dc60de166`.

Testing uses isolated Windows localhost profiles. This is targeted regression coverage, not a claim that every operating system, menu, modpack or MP3 encoding was tested. Install matching loader/game builds on both server and clients. Publication receipts are recorded only after both downloads are verified.
