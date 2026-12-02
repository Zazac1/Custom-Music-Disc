# Forge 1.20.1 — patch 1.1.3, 2026-12-03

Patch to the previously published `1.1.2+1.20.1-forge`. Historical evidence remains in that release tag; this report and [PORTING-AUDIT.json](PORTING-AUDIT.json) describe the newly tested artifact.

## Changes

- Restores disc-list double-click activation through the native legacy input bridge, verified alone and with the companion mods.
- Updates the mod-list icon and title/pause menu shortcut logos to the selected transparent 512-pixel equalizer design.

## Verified artifact and tests

- `custommusicdisc-1.1.3+1.20.1-forge.jar`, 580859 bytes.
- SHA-256: `1800c70ea6fb67b1eebb55f917910a92868274caeafb15821b2a7bfe835b02f5`.
- **235 checks PASS** on this exact release: 51 unit regressions, 158 dedicated-server/network/companion checks, 24 cold painter checks, 2 pre-join previews.
- The native painter runs both alone and with Custom Recipe and Custom Loot Tables. Screenshot checks verify button labels and close-icon bounds. Logs are checked for invalid sound resources and failed mixin/reload initialization.
- Two separate native clients verify permissions, world catalogues, audio/texture transfer, positional jukeboxes, remote edits, uploads, portable sharing and recovery.

The previous and new JARs contain the same 175 production class names. Changed class bytes: `fr/zazac1/mp3musicdiscs/client/LegacyInputScreen.class`.

The clean distributed JAR also passed ordinary installed-server startup/shutdown; log SHA-256 `d9ec208d9898885f4d5e51a809de2670e69fce0b91afd2daa8e2162f8145b056`.

Testing uses isolated Windows localhost profiles. This is targeted regression coverage, not a claim that every operating system, menu, modpack or MP3 encoding was tested. Install matching loader/game builds on both server and clients. Publication receipts are recorded only after both downloads are verified.

## Test observations

- An initial simultaneous login attempt timed out for the operator before play state while the guest joined. Its cause was not established; the failed-attempt logs and a Java thread dump were retained locally.
- A second complete run returned 47/48 PASS: the blank-disc selector did not open. That attempt did not record the held item at dispatch, so inventory timing remains a hypothesis rather than a proven cause.
- The test helper now waits for the actual server-provided blank in the client hand before performing exactly one native use-item click, with a 200-tick failure bound. The final run passed all 48 network assertions, observed zero inventory-wait ticks, and opened the real selector containing the server track.
- All three attempts used the same clean release JAR. These diagnostics changed only the test helper; no production networking change was inferred from them.
