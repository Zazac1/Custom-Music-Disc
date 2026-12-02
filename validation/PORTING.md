# Fabric 1.21.8 — validation, 2 December 2026

This branch ports the full Custom Music Disc 1.1.2 feature set from Fabric 1.21.11 `c6903f2`. Older 26.3 release reports remain historical. The current machine-readable evidence is [PORTING-AUDIT.json](PORTING-AUDIT.json); publication is recorded separately after both downloads are verified.

## Release artifact

- `custommusicdisc-1.1.2+1.21.8.jar`, 518816 bytes.
- SHA-256: `586462568c6840e89a8c7ebddd1169c85edd653f2e5412e43fecda0b6b84c14a`.
- Minecraft 1.21.8, Fabric Loader 0.20.1, Fabric API 0.136.1+1.21.8; optional Mod Menu 15.0.2.
- Java 21 for compilation and Minecraft. Gradle 9.8.2 / Loom 1.19.6 run on JDK 25.

## Port changes

Adapted resource identifiers, command permissions, window handles, sound fields and the older native screen/input API while retaining the main menus and server protocol. Native buttons retain one centered icon/text rendering pass. Minecraft supplies TinyFD 3.3.3 and its platform natives; this JAR does not include duplicate LWJGL classes or libraries.

The legacy input bridge now recognizes close successive mouse clicks instead of hardcoding the double-click flag to false. A real native `Screen.mouseClicked(double,double,int)` regression opens the editor from a disc-library row before any world is loaded, both alone and with the companion mods.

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

Actual companion JARs: Custom Recipe 1.5.4+1.21.8 and Custom Loot Tables 1.2.6+1.21.8. Their current screen, save and world/loot implementations were consulted before adaptation. Native screenshots were inspected; label rendering and close-icon bounds also pass the image checks.

Loom remaps the clean release JAR to Mojang names for the regression launches. Each role records the distributed SHA, the transformed source SHA and an immutable runtime copy; the verifier checks all remapped production classes are unchanged and that each log names Minecraft 1.21.8 / Loader 0.20.1. Independently, the official Fabric installed-server launcher loads the unmodified distributed intermediary JAR from `mods`, with Fabric API and no QA helpers, and shuts down cleanly.

See [the guide](../docs/GUIDE.md#validation) for current commands. Tests ran on Windows with isolated localhost servers and two native Java 21 clients. This coverage does not claim every operating system, modpack, menu path or MP3 encoding was tested.
