# NeoForge 26.1.2 — validation, 2 December 2026

Port of the complete Custom Music Disc 1.1.2 feature set. Derived from NeoForge 26.3 `2b5005c`, with Minecraft-specific classes from the validated Fabric 26.1.x port. The corresponding Custom Recipe and Custom Loot Tables NeoForge 26.1.2 implementations were consulted. Older 26.3 reports remain historical; [PORTING-AUDIT.json](PORTING-AUDIT.json) records this target's results.

## Release artifact

- `custommusicdisc-1.1.2+26.1.2-neoforge.jar`, 922549 bytes.
- SHA-256: `0f85f90417d01964575479c36b736b478ec55ff1b75d892d67f50e18ed0c18e1`.
- Java 25; NeoForge 26.1.2.124; NeoGradle 7.1.39; Gradle 9.2.1.
- Install this build on both the server and every client. Fabric API and Mod Menu are not dependencies; the native Mods screen exposes configuration.

## Adaptations

Retained the main libraries, painter, sharing/backups and full operator/server protocol. Adapted screen packages and navigation, GLFW window handling, framebuffer access and direct numeric loot providers. Custom tint registration uses the NeoForge event; deferred items are resolved after registration. The packaged logo uses the `iconFile` TOML field supported by this loader.

The native archive chooser packages TinyFD 3.4.1 and its platform libraries, matching Minecraft's LWJGL 3.4.1 core. Minecraft's LWJGL core is not duplicated. Cold tests verify the binding comes from the release-derived bundle and call a native function without opening a dialog. The placeholder resource declares positive volume for an unchanged silent OGG; client logs contain no invalid sound-resource warning.

## Observed results

**232 checks pass**, plus clean normal installed-server startup/shutdown:

| Area | Passed |
| --- | ---: |
| Unit regressions | 51 |
| Dedicated servers: configuration, permissions, loot, migration, corruption, future schema, bounds, recovery and restart | 92 |
| Two native clients: selection, catalogue/texture/audio transfer, permissions, positional jukeboxes, remote editing, uploads, sharing and recovery | 48 |
| Custom Loot Tables append, replacement and empty overlays | 15 |
| Cold painter and native archive-chooser binding, alone and with companions | 24 |
| Cold preview followed by successful native client join | 2 |

Actual companion JARs: Custom Recipe 1.5.4+26.1.2 and Custom Loot Tables 1.2.6+26.1.2. Screenshot checks confirm button labels and close-icon bounds. An initial visual interpretation of the preview was checked against the original PNG pixels: labels and icons are present; no rendering change was made on that basis.

The test-only bundle SHA-256 is `ef93e36d4e4bcdd08bcf729c9180032c12b26e493adab49835acd8f6b2c95af3`; all 164 production classes are byte-identical to the clean release. Instrumentation is excluded from the distributed artifact. The independent installed-server test loads the unmodified JAR in `mods` using the official NeoForge installer; its log SHA-256 is `90a41aec537b8a68a2b10f33fa3e5f0023b8a1fea3cb570ac1c844c4450c4f63`.

Reproduction commands are in [the guide](../docs/GUIDE.md#validation). Coverage is targeted Windows localhost testing with two native clients, not every operating system, menu, modpack or MP3 encoding. Publication receipts are recorded separately after download verification.
