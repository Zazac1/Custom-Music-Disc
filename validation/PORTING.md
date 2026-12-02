# Forge 1.19.2 — validation, 2 December 2026

Port of the complete Custom Music Disc 1.1.2 feature set from Forge 1.20.1 `fbe1106`. Current Custom Recipe and Custom Loot Tables Forge 1.19.2 menus, save flow, compatibility renderers and loot hooks were consulted. Older 26.3/1.20.1 reports remain historical; [PORTING-AUDIT.json](PORTING-AUDIT.json) records the current target.

## Release artifact

- `custommusicdisc-1.1.2+1.19.2-forge.jar`, 546281 bytes.
- SHA-256: `fab81ffd3df63e5dc89a977dd58ef6b408d4723bb3e43b315273f031974d3083`.
- Java 17, Forge 43.5.2, ForgeGradle 6.0.54, Gradle 8.9.
- Install the matching build on both the server and every client. Configuration is available from the native Forge Mods screen.

## Adaptations and corrected regressions

The pre-1.20 renderer uses the companion projects' PoseStack adapters while preserving the disc menus, field placement, painting, item preview and centered button content. Native legacy mouse input recognizes double-click activation. Registries, creative inventory entries, item render transforms, command calls and loot contexts use the actual 1.19.2 API.

A Forge item-handler capability retains hopper jukebox insertion and extraction before vanilla supplied jukebox containers. An actual upper hopper inserts the custom record; a lower hopper extracts that same record after playback stops. The playback bridge uses the native 1.19.2 record and clock fields.

Legacy Gson cannot deserialize Java records automatically; this capability was [added in Gson 2.10](https://github.com/google/gson/blob/main/CHANGELOG.md#version-210). A catalogue round-trip assertion reproduced the failure with the game's older library. Explicit catalogue and entry readers now call their constructors without changing Minecraft's shared Gson. The same test and full remote catalogue/edit/upload/share flows pass on the final artifact.

The loot JSON hook applies to actual resource-manager tables and leaves synthetic CLT wrappers unchanged. CLT decodes its internal single-pool wrapper with a null manager; injecting another pool there caused its expected-single-pool check to fail. The guard preserves append, replacement and empty semantics without changing companion files.

Windows configuration renames retain atomic replacement and retry access-denied failures for at most 150 ms. Native transient/persistent sharing-lock tests verify successful retry or preservation of both the old destination and source. Old candidates `34c9aa73...` and `0ef756c9...` are not release evidence; all final checks were rerun on `fab81ffd...`.

## Observed results

**237 checks pass**, plus normal installed-server startup/shutdown:

| Area | Passed |
| --- | ---: |
| Unit regressions, including catalogue JSON round trip and source-path privacy | 51 |
| Dedicated servers: configuration, permissions, actual hoppers, loot, migration, corruption, bounds, recovery, restart and Windows sharing locks | 97 |
| Two native clients: selection, catalogue/texture/audio transfer, permissions, positional jukeboxes, remote editing, uploads, sharing and recovery | 48 |
| Custom Loot Tables append, replacement and empty overlays | 15 |
| Cold painter and native double-click, alone and with companions | 24 |
| Cold preview followed by successful native client join | 2 |

Actual companion JARs: Custom Recipe 1.5.4+1.19.2 and Custom Loot Tables 1.2.6+1.19.2; the client companion classpath includes Cloth Config 8.3.134. Screenshot checks confirm button labels and close-icon bounds.

ForgeGradle remaps the clean SRG artifact to runtime SHA-256 `f9501feca9832c064bfec4358fdd8390f0b12f842a37e55a00f34ac269566e92`. The QA bundle SHA-256 is `3b508b87e02f91d529264466b01e93f4bfa7b38de1fc9678e8479d5ceaf2bb9d`; all 190 transformed production classes remain byte-identical. Helpers are excluded from the distributed JAR. Independently, the official Forge installer/server loads the clean SRG JAR and shuts down normally; its log SHA-256 is `a3aa4e5de186c4aff22f068aca8bb920013e5aba77f50252596200cbe4b01496`.

See [the guide](../docs/GUIDE.md#validation) for current commands. Tests use isolated Windows localhost profiles and two native Java 17 clients. This coverage does not claim every operating system, menu, modpack or MP3 encoding. Publication receipts are recorded only after both downloads are verified.
