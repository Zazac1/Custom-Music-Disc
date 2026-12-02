# NeoForge 26.2 — validation, 2 December 2026

Port of the complete Custom Music Disc 1.1.2 feature set. Derived from NeoForge 26.3 `2b5005c`, with Minecraft-specific classes from the validated Fabric 26.2 port. The corresponding Custom Recipe and Custom Loot Tables NeoForge 26.2 implementations were consulted. Older 26.3 reports remain historical; [PORTING-AUDIT.json](PORTING-AUDIT.json) records this target's results.

## Release artifact

- `custommusicdisc-1.1.2+26.2-neoforge.jar`, 923433 bytes.
- SHA-256: `387643a9b37f4f33585df6cecefa2c64f2738eebe7ff792eccfe13af445abf8a`.
- Java 25; NeoForge 26.2.0.93; NeoGradle 7.1.39; Gradle 9.2.1.
- Install this build on both the server and every client. Fabric API and Mod Menu are not dependencies; the native Mods screen exposes configuration.

## Adaptations

Retained the main libraries, painter, sharing/backups and full operator/server protocol. Adapted screen packages and navigation, GLFW window handling, framebuffer access and direct numeric loot providers. Custom tint registration uses the NeoForge event; deferred items are resolved after registration. The packaged logo uses the `iconFile` TOML field supported by this loader.

The native archive chooser packages TinyFD 3.4.1 and its platform libraries, matching Minecraft's LWJGL 3.4.1 core. Minecraft's LWJGL core is not duplicated. Cold tests verify the binding comes from the release-derived bundle and call a native function without opening a dialog. The placeholder resource declares positive volume for an unchanged silent OGG; client logs contain no invalid sound-resource warning.

Configuration renames retry only access-denied failures, at most four waits totalling 150 ms, while retaining atomic replacement and the previous destination on persistent failure. Interruption preserves the thread's interrupted status. The native regression opens a real Windows handle that forbids deletion: a transient lock is released, and a persistent lock proves both the old destination and replacement source are preserved. The 120 concurrent additions then persist successfully. This addresses an observed intermittent access-denied rename in the initial `152ab756...` candidate; all final checks were rerun on `387643a9...`.

## Observed results

**234 checks pass**, plus clean normal installed-server startup/shutdown:

| Area | Passed |
| --- | ---: |
| Unit regressions | 51 |
| Dedicated servers: configuration, permissions, loot, migration, corruption, future schema, bounds, recovery, restart and Windows sharing locks | 94 |
| Two native clients: selection, catalogue/texture/audio transfer, permissions, positional jukeboxes, remote editing, uploads, sharing and recovery | 48 |
| Custom Loot Tables append, replacement and empty overlays | 15 |
| Cold painter and native archive-chooser binding, alone and with companions | 24 |
| Cold preview followed by successful native client join | 2 |

Actual companion JARs: Custom Recipe 1.5.4+26.2 and Custom Loot Tables 1.2.6+26.2. Screenshot checks confirm button labels and close-icon bounds.

The test-only bundle SHA-256 is `0a5c452f7015d18cf9abf8807945b2870eb391e1e78e3666ca846cba316c4fed`; all 164 production classes are byte-identical to the clean release. Instrumentation is excluded from the distributed artifact. The independent installed-server test loads the unmodified JAR in `mods` using the official NeoForge installer; its log SHA-256 is `d697ae196c07061728e509188a89c3163a10aa62a58241e33aa06c896b2bf643`.

Reproduction commands are in [the guide](../docs/GUIDE.md#validation). Coverage is targeted Windows localhost testing with two native clients, not every operating system, menu, modpack or MP3 encoding. Publication receipts are recorded separately after download verification.
