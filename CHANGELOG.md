# Custom Music Disc — changelog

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
