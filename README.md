![Custom Music Disc banner](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.3/docs/images/banner.png)

# Custom Music Disc

**Create, paint, organize and play your own Minecraft music discs from local MP3 files — directly in-game.**

Custom Music Disc brings your music collection into Minecraft with an in-game disc library, a pixel-art texture editor and configurable loot placements. Keep a reusable Global Library and independent collections for each of your worlds.

[Download](https://modrinth.com/project/Lpon90Qx/versions) · [Report an issue](https://github.com/Zazac1/Custom-Music-Disc/issues) · [Source code](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.3)

## ✨ Features

- Import local MP3 files from their full file path.
- Give each disc a custom name and description.
- Paint a custom 16×16 texture with a live preview.
- Browse and search your music-disc collection in-game.
- Maintain a **Global Library** and independent **per-world libraries**.
- Copy discs between the Global Library and a world.
- Automatically copy selected global discs into local worlds with **All worlds**.
- Configure individual discs to appear in selected loaded loot tables.
- Open the editor from the title screen, the single-player pause menu, Mod Menu (Fabric), or the Mods screen (NeoForge/Forge).
- Keep shortcut buttons aligned above Custom Recipe and Custom Loot Tables when installed together.
- Edit dedicated-server discs as an operator, with synchronized catalogues, textures and MP3 audio.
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

![Disc texture painter](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.3/docs/images/texture-painter.png)

## 📚 Global and world libraries

| Target | Purpose |
| --- | --- |
| **Global Library** | Reusable discs to import into your local worlds |
| **World library** | Discs and loot placements belonging to a particular save |
| **All worlds** | Automatically copy a global disc into local worlds |

Copied discs can be edited independently. Opening the editor from the pause menu automatically selects and locks it to the current world.

![World libraries](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.3/docs/images/world-libraries.png)

## 🎁 Custom loot placements

Choose from the loot tables loaded by Minecraft and active datapacks, search for a table, then configure the disc's weight and quantity range. The active world's library determines which custom discs are added to that world's loot.

## 🎮 Getting started

1. Install the build for your Minecraft version and loader. **Fabric API** is required for Fabric builds; **Mod Menu** is optional on Fabric. NeoForge 26.3 requires **NeoForge 26.3.0.98 or later**. NeoForge 26.2 requires **NeoForge 26.2.0.93 or later**. NeoForge 26.1.2 requires **NeoForge 26.1.2.124 or later**. NeoForge 1.21.11 requires **NeoForge 21.11.45 or later**. NeoForge 1.21.1 requires **NeoForge 21.1.235 or later**. Forge 1.20.1 requires **Forge 47.4.10 or later**. Forge 1.19.2 requires **Forge 43.5.2 or later**. Forge 1.18.2 requires **Forge 40.3.12 or later**. Forge 1.16.5 requires **Forge 36.2.42 or later**.
2. Open the **CMD** button on the title screen or the single-player pause menu, or open the configuration from Mod Menu (Fabric) or the Mods screen (NeoForge/Forge).
3. Choose the Global Library or the world you want to edit.
4. Import an MP3 using its full local file path.
5. Rename the disc, paint its texture and save it.
6. Select a saved track with a Blank Music Disc, then use the resulting disc in a jukebox.

You can also open the editor with `/custommusicdisc`. Dedicated-server access requires operator permission.

## 📦 Compatibility

Published builds (choose the matching Minecraft version and loader):

| Minecraft | Loader | Java | Download |
| --- | --- | --- | --- |
| 26.3 | Fabric | 25 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/VSoZhb2f) |
| 26.3 | NeoForge | 25 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/GgxvfIR2) |
| 26.2 | Fabric | 25 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/8eXBWHPw) |
| 26.2 | NeoForge | 25 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/RuNV7Wnf) |
| 26.1.x | Fabric | 25 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/oHf9czpm) |
| 26.1.2 | NeoForge | 25 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/DHBTy7Dd) |
| 1.21.11 | Fabric | 21 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/Y5JZjwyZ) |
| 1.21.11 | NeoForge | 21 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/UkDBTcef) |
| 1.21.8 | Fabric | 21 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/XYKAXnmj) |
| 1.21.10 | Fabric | 21 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/vib0j1lM) |
| 1.21.1 | Fabric | 21 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/Cyb8WE4E) |
| 1.21.1 | NeoForge | 21 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/WvM4wPUA) |
| 1.20.1 | Forge | 17 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/jryWHSAd) |
| 1.19.2 | Forge | 17 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/XimyZmEw) |
| 1.18.2 | Forge | 17 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/IzvOl8cq) |
| 1.16.5 | Forge | 8 | [1.1.2](https://modrinth.com/mod/custom-music-disc-cmd/version/5e1W11H4) |
| 1.20.1 | Fabric | 17 | [1.1.3](https://modrinth.com/mod/custom-music-disc-cmd/version/jJtNzmhd) |

For multiplayer, install the matching Minecraft/loader build on **both the server and every client**. Operators open `/custommusicdisc` to import MP3s and edit the current server world; ordinary players receive the catalogue and audio automatically. Playback uses Minecraft’s **Records** volume and positional sound.

## 💾 Backups and sharing

Open **Backups & sharing** to export a ZIP containing the configuration, painted textures, loot settings and MP3s. Imports are validated and confirmed before replacing data. Local exports contain all libraries; server exports contain the current server-world library. Importing on a server replaces only that world, using the archive’s Global Library, matching server world or sole world library. Ambiguous multi-world archives are refused.

Saves keep the previous configuration, an independent recovery copy and up to **20 historical backups**. Missing or corrupt configurations can recover automatically; **Recover missing discs** merges missing entries while retaining existing edits. Cached audio is retained so those backups remain playable.

MP3 files are limited to **64 MiB each**; portable archives to **256 MiB**. Existing configuration and item identifiers remain compatible.

![Configuration backups and sharing](https://raw.githubusercontent.com/Zazac1/Custom-Music-Disc/fabric/26.3/docs/images/backup-sharing.png)

## 🔗 Links

- [Downloads and versions](https://modrinth.com/project/Lpon90Qx/versions)
- [Source code — Fabric 26.3](https://github.com/Zazac1/Custom-Music-Disc/tree/fabric/26.3)
- [Issue tracker](https://github.com/Zazac1/Custom-Music-Disc/issues)
- [User and development guide](https://github.com/Zazac1/Custom-Music-Disc/blob/fabric/26.3/docs/GUIDE.md)

**By Zazac1** · [MIT License](https://github.com/Zazac1/Custom-Music-Disc/blob/fabric/26.3/LICENSE)

## Development

```powershell
git clone --branch fabric/26.3 https://github.com/Zazac1/Custom-Music-Disc.git
cd Custom-Music-Disc
./gradlew.bat build
```

Requires JDK 25. The first build downloads Minecraft and Gradle dependencies. The normal mod JAR is generated under `build/libs/custommusicdisc-*.jar`.

`./run-local-test.ps1` starts an isolated local client/server setup. See [the development and validation guide](docs/GUIDE.md) for the reusable audit scripts and test scope.
