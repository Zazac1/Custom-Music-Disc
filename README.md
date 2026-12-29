![Custom Music Disc banner](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.4/docs/images/banner.png)

# Custom Music Disc

**Create, paint, organize and play your own Minecraft music discs from local MP3 or Ogg Vorbis files — directly in-game.**

Custom Music Disc brings your music collection into Minecraft with an in-game disc library, a pixel-art texture editor and configurable loot placements. Keep a reusable Global Library and independent collections for each of your worlds.

[Download](https://modrinth.com/project/Lpon90Qx/versions) · [Report an issue](https://github.com/Zazac1/Custom-Music-Disc/issues) · [Source code](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.4)

## ✨ Features

- Import local MP3 or Ogg Vorbis files from their full file path.
- Give each disc a custom name and description.
- Paint a custom 16×16 texture with a live preview.
- Browse and search your music-disc collection in-game.
- Maintain a **Global Library** and independent **per-world libraries**.
- Copy discs between the Global Library and a world.
- Automatically copy selected global discs into local worlds with **All worlds**.
- Configure individual discs to appear in selected loaded loot tables.
- Open the editor from the title screen, the single-player pause menu, Mod Menu (Fabric), or the Mods screen (NeoForge/Forge).
- Keep shortcut buttons aligned above Custom Recipe and Custom Loot Tables when installed together.
- Edit server-world discs as an operator or authorized player, with synchronized catalogues, textures and audio.
- Hear positional jukebox audio together, including multiple jukeboxes and listeners arriving mid-track.
- Export/import portable configuration backups containing the disc audio.
- Recover missing discs from automatic backups without replacing existing edits.
- Use explicit saves and confirmations for unsaved changes.
- Use the interface in English or French.

## 🎨 Paint your disc

Start with a Minecraft disc template, then draw your own design:

| Tool | What it does |
| --- | --- |
| **Pencil** | Draw with 1–3 pixel brushes |
| **Eraser** | Make pixels transparent |
| **Fill** | Recolour a connected area |
| **Colour picker** | Sample a colour from your drawing |
| **Palette and hex colour** | Choose the colour you need |
| **Undo / redo** | Revisit complete brush strokes |

Toggle the grid, restore the base texture or clear the canvas. **Apply** returns the drawing to the disc draft; **Save** in the disc editor stores your changes.

![Disc texture painter](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.4/docs/images/texture-painter.png)

## 📚 Global and world libraries

| Target | Purpose |
| --- | --- |
| **Global Library** | Reusable discs to import into your local worlds |
| **World library** | Discs and loot placements belonging to a particular save |
| **All worlds** | Automatically copy a global disc into local worlds |

Copied discs can be edited independently. Opening the editor from the pause menu automatically selects and locks it to the current world.

![World libraries](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.4/docs/images/world-libraries.png)

## 🎁 Custom loot placements

Choose from the loot tables loaded by Minecraft and active datapacks, search for a table, then configure the disc's weight and quantity range. The active world's library determines which custom discs are added to that world's loot.

## 🎮 Getting started

1. Install the build for your Minecraft version and loader. **Fabric API** is required for Fabric builds; **Mod Menu** is optional on Fabric. NeoForge 26.3 requires **NeoForge 26.3.0.98 or later**. NeoForge 26.2 requires **NeoForge 26.2.0.93 or later**. NeoForge 26.1.2 requires **NeoForge 26.1.2.124 or later**. NeoForge 1.21.11 requires **NeoForge 21.11.45 or later**. NeoForge 1.21.1 requires **NeoForge 21.1.235 or later**. Forge 1.20.1 requires **Forge 47.4.10 or later**. Forge 1.19.2 requires **Forge 43.5.2 or later**. Forge 1.18.2 requires **Forge 40.3.12 or later**. Forge 1.16.5 requires **Forge 36.2.42 or later**.
2. Open the **CMD** button on the title screen or the single-player pause menu, or open the configuration from Mod Menu (Fabric) or the Mods screen (NeoForge/Forge).
3. Choose the Global Library or the world you want to edit.
4. Import an MP3 or Ogg Vorbis file using its full local file path.
5. Rename the disc, paint its texture and save it.
6. Select a saved track with a Blank Music Disc, then use the resulting disc in a jukebox.

You can also open the editor with `/custommusicdisc`. Server and LAN access requires operator, world-owner or explicitly delegated library access (see below).

## Player access (1.1.4 and later)

Operators and the single-player world owner can grant access to the **entire current world's disc library** without making the recipient a Minecraft operator:

```mcfunction
/custommusicdisc permissions grant PlayerName
/custommusicdisc permissions revoke PlayerName
/custommusicdisc permissions list
```

The recipient must be connected and have Custom Music Disc installed when access is granted. They can then open `/custommusicdisc`, import audio, edit existing discs and textures, configure loot, and use that world's backups and sharing. They cannot grant access to anyone else. Revocation also accepts a saved offline player name or UUID, closes the editor, and cancels pending edits and uploads. Late file-chooser results and background sharing previews cannot reopen a revoked editor or switch into a local import.

Grants follow the player's UUID, survive restarts, and belong only to that save. They are stored separately in `data/custommusicdisc-permissions.json` inside the world folder. Disc collection exports and library recovery do not transfer or restore access rights. An unreadable permission file disables delegated access until it is repaired and the world reopened; operators and the world owner keep normal access.

The same commands apply to dedicated servers and worlds opened to LAN, including those shared through [e4mc](https://modrinth.com/mod/e4mc) on its supported Minecraft versions. The single-player owner can manage these grants with cheats disabled. Both host/server and editor clients need Custom Music Disc; e4mc itself is only needed on the host. e4mc has no official Minecraft 1.16.5 build, so that target supports ordinary LAN and dedicated-server access.

For Minecraft 26.4, use Fabric Loader 0.20.1 or later and Fabric API 0.169.4+26.4. Mod Menu 22.0.0-rc.1 is an optional prerelease. At the 16 December 2026 verification, official Custom Recipe and e4mc builds did not declare Fabric 26.4; no forced installation or upstream support claim is made; the unchanged generic e4mc candidate is observed separately below. Dedicated servers and ordinary LAN are supported. NeoForge 26.4 is still beta and is excluded from this release.

## 📦 Compatibility

Current release: [Custom Music Disc 1.3.1 — Fabric / 26.4](https://modrinth.com/mod/custom-music-disc-cmd/version/Lnh3JqIj).

Published builds (choose the matching Minecraft version and loader):

| Minecraft | Loader | Java | Source branch | Download |
| --- | --- | --- | --- | --- |
| 26.4 | Fabric | 25 | [fabric/26.4](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.4) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/Lnh3JqIj) |
| 26.3 | Fabric | 25 | [fabric/26.3](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.3) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/a2WeYXjk) |
| 26.3 | NeoForge | 25 | [neoforge/26.3](https://github.com/Zazac1/Custom-Music-Disc/tree/neoforge/26.3) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/cZA8afl4) |
| 26.2 | Fabric | 25 | [fabric/26.2](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.2) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/rWkFLxp6) |
| 26.2 | NeoForge | 25 | [neoforge/26.2](https://github.com/Zazac1/Custom-Music-Disc/tree/neoforge/26.2) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/2gWYiHQ2) |
| 26.1.x | Fabric | 25 | [fabric/26.1.x](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.1.x) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/9Yq4jMmM) |
| 26.1.2 | NeoForge | 25 | [neoforge/26.1.2](https://github.com/Zazac1/Custom-Music-Disc/tree/neoforge/26.1.2) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/A0nTV3vG) |
| 1.21.11 | Fabric | 21 | [fabric/1.21.11](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/1.21.11) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/v3Gf8DMk) |
| 1.21.11 | NeoForge | 21 | [neoforge/1.21.11](https://github.com/Zazac1/Custom-Music-Disc/tree/neoforge/1.21.11) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/ym4b9cnz) |
| 1.21.8 | Fabric | 21 | [fabric/1.21.8](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/1.21.8) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/LWleRAdB) |
| 1.21.10 | Fabric | 21 | [fabric/1.21.10](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/1.21.10) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/YkRjmkOv) |
| 1.21.1 | Fabric | 21 | [fabric/1.21.1](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/1.21.1) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/2Jzyua4G) |
| 1.21.1 | NeoForge | 21 | [neoforge/1.21.1](https://github.com/Zazac1/Custom-Music-Disc/tree/neoforge/1.21.1) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/RKVyI9OY) |
| 1.20.1 | Forge | 17 | [forge/1.20.1](https://github.com/Zazac1/Custom-Music-Disc/tree/forge/1.20.1) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/DKRX3N0R) |
| 1.19.2 | Forge | 17 | [forge/1.19.2](https://github.com/Zazac1/Custom-Music-Disc/tree/forge/1.19.2) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/wSRchnk8) |
| 1.18.2 | Forge | 17 | [forge/1.18.2](https://github.com/Zazac1/Custom-Music-Disc/tree/forge/1.18.2) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/csGrFhrB) |
| 1.16.5 | Forge | 8 | [forge/1.16.5](https://github.com/Zazac1/Custom-Music-Disc/tree/forge/1.16.5) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/ck7BLN6U) |
| 1.20.1 | Fabric | 17 | [fabric/1.20.1](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/1.20.1) | [1.3.1](https://modrinth.com/mod/custom-music-disc-cmd/version/IXfqSrVt) |

For multiplayer, install the matching Minecraft/loader build on **both the server and every client**. Operators and authorized players open `/custommusicdisc` to import audio and edit the current server world; ordinary players receive the catalogue and audio automatically. Playback uses Minecraft’s **Records** volume and positional sound.

## 💾 Backups and sharing

Choose **?** on the Custom Music Disc home screen to replay the eight-step tour, find instructions or [ask on Discord](https://discord.gg/fw6J3wuNUC).

Open **Backups & sharing** and select libraries or individual discs. The ZIP includes audio, painted textures and loot settings. Preview the targets and conflicts before importing. **Merge** preserves local edits and skips duplicates. **Keep both** assigns new IDs to conflicting copies. **Replace** overwrites the listed libraries after confirmation and backup. A partial selection will therefore replace an entire target library if you choose Replace. Use Merge for multiple batches.

**For modpack authors**, select **Export for modpacks** and choose one library. Put the intact ZIP in `config/custommusicdisc/modpacks/` inside the distributed instance. Copying an audio folder alone leaves old paths in the configuration. Players can review, install, defer or decline each collection. Open **? → Modpack collections** to revisit it. An updated ZIP is offered again. Import Global templates into a world or enable **All worlds** for automatic local copies.

**On a server**, use `/custommusicdisc` in game as an authorized player. The import targets only the active world and selects the archive’s Global Library, matching world or sole world library. Ambiguous archives are refused. Each player needs the mod. Only the editor needs the ZIP.

Saves keep the previous configuration, an independent recovery copy and up to **20 historical backups**. Missing or corrupt configurations can recover automatically; **Recover missing discs** merges missing entries while retaining existing edits. Cached audio is retained so those backups remain playable.

Each audio file can be up to **64 MiB**. The default ZIP and expanded size limit is **2 GiB** including configuration. Set the JVM option `-Dcustommusicdisc.shareMiB=2048` to change it (1–65536 MiB). The lower client/server limit applies. Allow temporary disk space for the archive and extracted audio. Each archive supports up to 1024 discs and 256 worlds, with a 32 MiB configuration limit and a 4 MiB multiplayer catalogue limit. Existing configuration and item identifiers remain compatible.

![Configuration backups and sharing](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.4/docs/images/backup-sharing.png)

## 🔗 Links

- [Downloads and versions](https://modrinth.com/project/Lpon90Qx/versions)
- [Source code — Fabric 26.4](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.4)
- [Issue tracker](https://github.com/Zazac1/Custom-Music-Disc/issues)
- [User and development guide](https://github.com/Zazac1/Custom-Music-Disc/blob/fabric/26.4/docs/GUIDE.md)

**By Zazac1** · [MIT License](https://github.com/Zazac1/Custom-Music-Disc/blob/fabric/26.4/LICENSE)

## Development

```powershell
git clone --branch fabric/26.4 https://github.com/Zazac1/Custom-Music-Disc.git
cd Custom-Music-Disc
./gradlew.bat build
```

Requires JDK 25. The first build downloads Minecraft and Gradle dependencies. The normal mod JAR is generated under `build/libs/custommusicdisc-*.jar`.

`./run-local-test.ps1` starts an isolated local client/server setup. See [the development and validation guide](docs/GUIDE.md) for the reusable audit scripts and test scope.

Known Minecraft 26.4 incompatibility: the unchanged official e4mc 6.2.3 modern JAR crashes during its own network/login mixins. The failure is reproduced both with and without Custom Music Disc. Ordinary LAN and dedicated-server tests pass. No e4mc tunnel was established; wait for an e4mc build that supports 26.4. This failed addon test is recorded separately and is excluded from passing assertion counts.

## Audio formats (1.2.0 and later)

Paste the path to an MP3 or a mono or stereo Ogg Vorbis file (`.ogg`, 8–192 kHz). Vorbis files are decoded directly using [J-Ogg Vorbis](https://github.com/stephengold/j-ogg-all), without FFmpeg or re-encoding. An Ogg container carrying Opus is unsupported. Playback mixes stereo to mono for positional sound. Multiplayer transfers and shared collections keep the original file bytes.

Update both the server and clients before using Vorbis. Existing MP3 discs and archives still work. The legacy configuration key `source_mp3` stores the original file path for either format.
