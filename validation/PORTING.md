# Fabric 1.21.10 — validation, 2 December 2026

This branch ports the full Custom Music Disc 1.1.2 feature set from Fabric 1.21.11 `c6903f2`. Older 26.3 release reports remain historical. The current machine-readable evidence is [PORTING-AUDIT.json](PORTING-AUDIT.json); publication is recorded separately after both downloads are verified.

## Release artifact

- `custommusicdisc-1.1.2+1.21.10.jar`, 513357 bytes.
- SHA-256: `dfed525da7c9532f542122b0e7b2a761a9195f083959f722c0bc90321590278c`.
- Minecraft 1.21.10, Fabric Loader 0.20.1, Fabric API 0.138.4+1.21.10; optional Mod Menu 16.0.0.
- Java 21 for compilation and Minecraft. Gradle 9.8.2 / Loom 1.19.6 run on JDK 25.

## Port changes

Adapted resource identifiers, command permissions, window handles, sound fields and the older native screen/input API while retaining the main menus and server protocol. Native buttons retain one centered icon/text rendering pass. Minecraft supplies TinyFD 3.3.3 and its platform natives; this JAR does not include duplicate LWJGL classes or libraries.

Minecraft 1.21.10 supplies native input event objects; single/double-click events open a saved library row in the editor before joining a world, alone and with companions. Screen constructors, outline submission, window handles, sound fields and direct numeric loot providers are adapted to the actual 1.21.10 API.

The initial candidate exposed an `Invalid sounds.json / Invalid volume` warning because the placeholder declared volume zero. The final artifact declares volume one for the unchanged silent OGG. Its decoded 1408 PCM samples are all exactly zero; the file SHA-256 is `22db9cab199355fcd169759edad8d0a9a41729bf9edb5213090d8fe72a1ac1e8`. The verifier rejects this resource warning and nonpositive declared volumes. All reported runtime checks were rerun on the corrected final artifact; the original `b40b836d...` candidate reports are not accepted.

## Observed results

**234 checks pass**, plus normal installed-server startup/shutdown:

| Area | Passed |
| --- | ---: |
| Unit regressions | 51 |
| Dedicated servers: configuration, permissions, loot, migration, corruption, future schema, bounds, recovery and restart | 92 |
| Two native clients: selection, catalogue/texture/audio transfer, permissions, positional jukeboxes, remote editing, uploads, sharing and recovery | 48 |
| Custom Loot Tables append, replacement and empty overlays | 15 |
| Cold menus/painter, TinyFD and native double-click, alone and with companions | 26 |
| Painter before join, followed by two successful native client connections | 2 |

Actual companion JARs: Custom Recipe 1.5.4+1.21.10 and Custom Loot Tables 1.2.6+1.21.10. Their current screen, save and world/loot implementations were consulted before adaptation. Native screenshots were inspected; label rendering and close-icon bounds also pass the image checks.

Loom remaps the clean release JAR to Mojang names for the regression launches. Each role records the distributed SHA, the transformed source SHA and an immutable runtime copy; the verifier checks all remapped production classes are unchanged and that each log names Minecraft 1.21.10 / Loader 0.20.1. Independently, the official Fabric installed-server launcher loads the unmodified distributed intermediary JAR from `mods`, with Fabric API and no QA helpers, and shuts down cleanly.

See [the guide](../docs/GUIDE.md#validation) for current commands. Tests ran on Windows with isolated localhost servers and two native Java 21 clients. This coverage does not claim every operating system, modpack, menu path or MP3 encoding was tested.
