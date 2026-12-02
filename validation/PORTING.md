# Forge 1.16.5 — validation, 2 December 2026

Port of the complete Custom Music Disc 1.1.2 feature set through the verified Forge 1.19.2 port (`7326e24f`). Current Custom Recipe and Custom Loot Tables Forge 1.16.5 menus, save flow, compatibility renderers and loot hooks were consulted. Older reports remain historical; [PORTING-AUDIT.json](PORTING-AUDIT.json) records this target.

## Release artifact

- `custommusicdisc-1.1.2+1.16.5-forge.jar`, 616403 bytes.
- SHA-256: `c5936a178bdfe171e14b89d35e11191dd9511dba3951047ac5893a9c2cb7f7ef`.
- Minecraft Java 8, Forge 36.2.42, ForgeGradle 6.0.54, Gradle 8.9.
- Install the matching build on both the server and every client. Configuration is available from the native Forge Mods screen.

## Adaptations and corrected regressions

The legacy renderer follows the matching companion adapters and preserves the disc menus, text fields, painting, item previews and centered button content. Native mouse callbacks retain double-click list activation. Components, registries, creative entries, item render transforms, command calls and loot contexts use this game's API.

The old jukebox has no native modern playback clock. A bridge persists its start time and playing state in NBT, restores them on load and observes changes from the server. A Forge item-handler capability retains hopper insertion and extraction; native upper/lower hopper ticks verify that the same custom record is inserted and extracted without duplication after playback stops.

Legacy packet writers bound encoded bytes. The compatibility writer first checks the shared character limit, then allows at most three UTF-8 bytes per UTF-16 character; readers retain their original character bounds. Native codec assertions exercise Unicode identifiers and malformed/oversized transfers.

Legacy Gson uses explicit catalogue/entry readers that call their constructors without changing Minecraft's shared Gson. The round-trip assertion covers names and excludes local source paths. The loot JSON hook preserves actual-resource injection and synthetic Custom Loot Tables wrappers. Append, replacement and empty overlays are verified without modifying companion files.

Windows renames preserve atomic replacement and retry only access-denied errors for at most 150 ms. Actual transient/permanent Windows sharing locks verify successful retry or preservation of both the old destination and source.

Compilation uses JDK 17 with Jabel 1.0.0 and Java 8 API/bytecode targeting. Unit tests, native Minecraft clients and installed servers run on Java 8. Records and newer collection/file helpers are adapted without bundling replacement Minecraft libraries.

## Observed results

**237 checks pass**, plus normal installed-server startup/shutdown:

| Area | Passed |
| --- | ---: |
| Unit regressions, including catalogue JSON round trip and source-path privacy | 51 |
| Dedicated servers: configuration, permissions, native hoppers, loot, migration, corruption, bounds, recovery, restart and Windows sharing locks | 97 |
| Two native clients: selection, catalogue/texture/audio transfer, permissions, positional jukeboxes, remote editing, uploads, sharing and recovery | 48 |
| Custom Loot Tables append, replacement and empty overlays | 15 |
| Cold painter and native double-click, alone and with companions | 24 |
| Cold preview followed by successful native client join | 2 |

Actual companion JARs: Custom Recipe 1.5.5+1.16.5, Custom Loot Tables 1.2.6+1.16.5, Cloth Config 4.17.132 on the companion client classpath. Native screenshot checks confirm button labels and close-icon bounds. Logs contain no rejected sound-resource/volume warnings.

ForgeGradle remaps the clean SRG artifact to runtime SHA-256 `8ed6a048e0c9fcde95de06330e2fdefa3236a1620952cad60c80a7c81f49f3c6`. QA bundle SHA-256 `8d77a62fb8b8776a3eb476f13f279ca88c0ba23b9d2ee51f0ee45e5da43ed366` preserves all 203 transformed production classes byte for byte. Helpers are excluded from the distributed JAR. Independently, the official Forge installer/server loads the clean SRG JAR and shuts down normally; log SHA-256 `19ec447b76dbe8f663d071e430c27393227ef00199673764a9487ff8cc955f41`.

See [the guide](../docs/GUIDE.md#validation) for current commands. Tests use isolated Windows localhost profiles and two native Java 8 clients. This coverage does not claim every operating system, menu, modpack or MP3 encoding. Publication receipts are recorded only after both downloads are verified.

## Additional official-companion multiplayer coverage

A second network run installs CMD, official Custom Recipe 1.5.5 and Custom Loot Tables 1.2.6 on the server and both graphical Minecraft clients. All 48 network assertions and two cold pre-join previews pass, in addition to the 237 standard assertions above. The exact companion hashes and per-actor provenance are recorded in [PORTING-COMPANION-NETWORK.json](PORTING-COMPANION-NETWORK.json).

When combining this port with Custom Recipe, use **1.5.5 or later**. The official 1.5.4 server reload defect was independently reproduced without CMD; the owner reviewed and fixed it in [the official 1.5.5 release](https://modrinth.com/mod/custom-recipes-mod/version/wC5NJgOb). Final companion tests use that downloaded public JAR, not the earlier private test copy.

The transparent 512-pixel equalizer logo is included in both icon.png and the title/pause shortcut texture. Metadata and both compiled shortcut references are verified; [BRANDING-EQUALIZER.json](BRANDING-EQUALIZER.json) records the exact PNG and JAR hashes.
