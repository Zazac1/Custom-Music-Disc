# Forge 1.18.2 — validation, 2 December 2026

Port of the complete Custom Music Disc 1.1.2 feature set through the verified Forge 1.19.2 port (`7326e24f`). Current Custom Recipe and Custom Loot Tables Forge 1.18.2 menus, save flow, compatibility renderers and loot hooks were consulted. Older reports remain historical; [PORTING-AUDIT.json](PORTING-AUDIT.json) records this target.

## Release artifact

- `custommusicdisc-1.1.2+1.18.2-forge.jar`, 547964 bytes.
- SHA-256: `5409d9b7231a0dd13f5b09535df8559533c0e9c2848069f7757d69913b4acf81`.
- Minecraft Java 17, Forge 40.3.12, ForgeGradle 6.0.54, Gradle 8.9.
- Install the matching build on both the server and every client. Configuration is available from the native Forge Mods screen.

## Adaptations and corrected regressions

The legacy renderer follows the matching companion adapters and preserves the disc menus, text fields, painting, item previews and centered button content. Native mouse callbacks retain double-click list activation. Components, registries, creative entries, item render transforms, command calls and loot contexts use this game's API.

The old jukebox has no native modern playback clock. A bridge persists its start time and playing state in NBT, restores them on load and observes changes from the server. A Forge item-handler capability retains hopper insertion and extraction; native upper/lower hopper ticks verify that the same custom record is inserted and extracted without duplication after playback stops.

Legacy packet writers bound encoded bytes. The compatibility writer first checks the shared character limit, then allows at most three UTF-8 bytes per UTF-16 character; readers retain their original character bounds. Native codec assertions exercise Unicode identifiers and malformed/oversized transfers.

Legacy Gson uses explicit catalogue/entry readers that call their constructors without changing Minecraft's shared Gson. The round-trip assertion covers names and excludes local source paths. The loot JSON hook preserves actual-resource injection and synthetic Custom Loot Tables wrappers. Append, replacement and empty overlays are verified without modifying companion files.

Windows renames preserve atomic replacement and retry only access-denied errors for at most 150 ms. Actual transient/permanent Windows sharing locks verify successful retry or preservation of both the old destination and source.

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

Actual companion JARs: Custom Recipe 1.5.4+1.18.2, Custom Loot Tables 1.2.6+1.18.2, Cloth Config 6.5.133 on the companion client classpath. Native screenshot checks confirm button labels and close-icon bounds. Logs contain no rejected sound-resource/volume warnings.

ForgeGradle remaps the clean SRG artifact to runtime SHA-256 `f1085aeb858264a5de641e960bf594b4e973f6846e03fabf8831860f65db457a`. QA bundle SHA-256 `cc94ffef129583f80c282956b2f497b29a4901c9ea9aee435abdece9ecfde2e0` preserves all 192 transformed production classes byte for byte. Helpers are excluded from the distributed JAR. Independently, the official Forge installer/server loads the clean SRG JAR and shuts down normally; log SHA-256 `7f87b606d0cdabca0f88d1a63465a6f75f8fc1be27faf8254d803768576f4387`.

See [the guide](../docs/GUIDE.md#validation) for current commands. Tests use isolated Windows localhost profiles and two native Java 17 clients. This coverage does not claim every operating system, menu, modpack or MP3 encoding. Publication receipts are recorded only after both downloads are verified.
