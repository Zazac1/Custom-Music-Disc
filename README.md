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
- Open the editor from the title screen, the single-player pause menu or Mod Menu.
- Keep shortcut buttons aligned above Custom Recipe and Custom Loot Tables when installed together.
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

1. Install the matching Fabric build and **Fabric API**. **Mod Menu** is optional.
2. Open the **CMD** button on the title screen or the single-player pause menu, or open the configuration from Mod Menu.
3. Choose the Global Library or the world you want to edit.
4. Import an MP3 using its full local file path.
5. Rename the disc, paint its texture and save it.
6. Select a saved track with a Blank Music Disc, then use the resulting disc in a jukebox.

You can also open the editor with `/custommusicdisc`. Dedicated-server access requires operator permission.

## 📦 Compatibility

This development line targets **Fabric / Minecraft 26.3** and requires **Java 25**. Choose a download matching your Minecraft version.

This is an **alpha**. The current workflow focuses on local and single-player use; multiplayer catalog/audio synchronization and remote server editing remain in development.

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
