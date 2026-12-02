# Fabric 1.21.8 — patch 1.1.3, 2026-12-02

Patch to the previously published `1.1.2+1.21.8`. Historical evidence remains in that release tag; this report and [PORTING-AUDIT.json](PORTING-AUDIT.json) describe the newly tested artifact.

## Changes

- Uses a valid positive volume for the silent placeholder resource so Minecraft accepts sounds.json; the silent OGG audio bytes remain unchanged.

## Verified artifact and tests

- `custommusicdisc-1.1.3+1.21.8.jar`, 518815 bytes.
- SHA-256: `09d5a6b84c65a7b6a857656cb2788c64cefaa1177d397d59e79cdda8d9e266ea`.
- **234 checks PASS** on this exact release: 51 unit regressions, 155 dedicated-server/network/companion checks, 26 cold painter checks, 2 pre-join previews.
- The native painter runs both alone and with Custom Recipe and Custom Loot Tables. Screenshot checks verify button labels and close-icon bounds. Logs are checked for invalid sound resources and failed mixin/reload initialization.
- Two separate native clients verify permissions, world catalogues, audio/texture transfer, positional jukeboxes, remote edits, uploads, portable sharing and recovery.

The previous and new JARs contain the same 165 production class names. Changed class bytes: none.

The clean distributed JAR also passed ordinary installed-server startup/shutdown; log SHA-256 `8b8432487c13e81d9fe43c05a4f6c0ad91a57aa7c51521fbb363802df84fdde9`.

Testing uses isolated Windows localhost profiles. This is targeted regression coverage, not a claim that every operating system, menu, modpack or MP3 encoding was tested. Install matching loader/game builds on both server and clients. Publication receipts are recorded only after both downloads are verified.
