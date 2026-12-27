# Custom Music Disc — changelog

## Custom Music Disc 1.3.1

Custom discs no longer turn up in every matching chest just because they are the only disc on the loot table. You can now set how often they appear separately from which disc gets picked.

### Loot settings

- Open **Loot** in the disc editor, select a table and set **Chance (%)** from 0 to 100. Apply the change and save the disc.
- **Weight** picks one eligible disc. **Chance (%)** then decides whether it drops. If the roll fails, no other disc takes its place.
- Set every disc on a table to **10%** for about one drop in ten rolls, whether you have one disc or fifty. Set a disc to **0%** to exclude it from the draw.

### Updating existing worlds and modpacks

- New placements and older libraries or ZIPs without a chance setting default to **10%**. Set all active placements to **100%** to keep the previous behavior.
- Backups and modpack exports keep your custom percentages. Test changes with newly generated loot. Chests that already contain loot stay unchanged.

### Multiplayer

Install the matching 1.3.1 build on the server and every client. Older clients can lose the new setting when saving a disc.

**Fabric API** is required. **Mod Menu** is optional. e4mc 6.2.3 modern is incompatible with Minecraft 26.4.

## 1.1.2 — Fabric / Minecraft 26.3

- Fixed the Disc Paint client crash when opened from the title screen before loading any world (GitHub #1).
- Prepared display-safe item components for cold-start previews and used the active client registry after joining a world/server.
- Kept the preview initialized and provided a pixel fallback when a native item preview is unavailable.
- Added fresh-profile painter regressions without companion mods, with both companions and across a server connection.

## 1.1.1 — Fabric / Minecraft 26.3

- Added server-authoritative multiplayer catalogues, painted item metadata and audio synchronization.
- Added operator editing, MP3 uploads, permission checks and revision conflict protection.
- Added native positional jukebox playback on the Records channel, concurrent jukeboxes, late-listener seeking and actual track durations.
- Added portable ZIP configuration sharing with bundled MP3s, import confirmation and validation.
- Added transactional saves, previous copies, an independent recovery mirror, 20 historical backups and recovery of missing discs.
- Fixed loot weights and quantity ranges using the current Custom Loot Tables injection conventions; malformed placements no longer break all loot reloads.
- Rejected invalid audio instead of advertising silent playable discs; FFmpeg remains optional for playback.
- Preserved automatic world copies when editing a remote server.
- Added matching backup/sharing menus, native file dialogs and a server pause shortcut for operators.

Requires the mod on both server and clients for multiplayer. Existing namespaces, saved discs and legacy command aliases remain compatible.

## 1.1.0 — Fabric / Minecraft 26.3

### Custom Music Disc

- New Custom Music Disc identity with the violet/turquoise CMD logo and banner.
- In-game disc library with MP3 import, custom names and descriptions.
- Pixel texture painter with pencil, transparent eraser, fill, colour picker, palette, hex colours, grid and undo/redo.
- Global and independent world libraries, imports/exports and automatic All worlds copies.
- World-specific loot placements with updated disc appearances.
- Menus and shortcut buttons matching Custom Recipe and Custom Loot Tables.
- `/custommusicdisc` command, with compatibility for previous configurations and item identifiers.
- English and French interfaces, explicit saves and unsaved-change confirmations.

Requires Fabric API; Mod Menu is optional. This release targets Fabric / Minecraft 26.3. Multiplayer catalog/audio synchronization and remote server editing remain in development.

## 1.0.0-alpha.1 — Fabric / Minecraft 26.3

### New

- Rebranded the mod as **Custom Music Disc**, with the new CMD logo in Mod Menu and the title/pause shortcuts.
- Added a pixel-art disc texture painter: pencil, transparent eraser, flood fill, colour picker, brush sizes, palette, hex colours, grid and undo/redo.
- Added a Global Library and independent world collections, with imports, exports and automatic copies for discs marked All worlds.
- Added the `/custommusicdisc` editor command.

### Improved

- Reworked menus, lists, forms, scrollbars, tooltips and save confirmations to match Custom Recipe and Custom Loot Tables.
- Aligned shortcut buttons above the companion mods with matching sizes and spacing.
- Improved text alignment, clear buttons, modal dialogs and compact layouts.
- Applied painted pixels consistently to previews, native disc items and loot appearances.
- Scoped active discs and injected loot to the running world.

### Compatibility

- Existing item identifiers and configuration files remain compatible with earlier saves.
- Existing customized colour/pattern appearances convert to editable pixel textures.
- The earlier editor command remains available as an alias.
- Requires Fabric API; Mod Menu is optional.

This remains an **alpha** focused on local/single-player authoring. Multiplayer catalog/audio synchronization and remote server editing are still in development.
