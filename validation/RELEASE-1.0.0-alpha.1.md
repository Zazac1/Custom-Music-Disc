# Custom Music Disc 1.0.0-alpha.1 — Fabric 26.3

Validation performed on 30 November 2026, with Java 25.

- Normal offline build succeeded. 23 JUnit tests passed, with no failures or errors.
- Full menu/painting audit: 31 screenshots and 79 interface/interaction checks passed at 320×240, 480×270 and 640×360 logical sizes.
- Two real dedicated-server launches verified per-world libraries, reloaded loot and the new editor command with its legacy alias sharing the same action and permission predicate.
- One additional real client launch with Custom Recipe, Custom Loot Tables and Mod Menu verified title/pause geometry, native click/back, current-world targeting and Mod Menu configuration open/back. Three native screenshots recorded the new branding.
- Public screenshots were inspected and copied under `docs/images/`.
- Packaged metadata, EN/FR title, icons and absence of audit classes checked in the normal JAR. No earlier product name remains in packaged class/JSON text.

Normal build: Loader 0.19.5 / Fabric API 0.161.0+26.3. Companion captures: Loader 0.20.1 / Fabric API 0.165.0+26.3 / Mod Menu 21.0.0 / Custom Recipe 1.5.3+26.3 / Custom Loot Tables 1.2.6+26.3.

JAR: `custommusicdisc-1.0.0-alpha.1+26.3.jar` (410990 bytes).
SHA-256: `dfa0ded0930b6373df79318ed42a9505b385d9663fe6e261f0d3ebcf5f796843`.

Raw evidence remains ignored under `validation/runtime/publication/`, `validation/runtime/world-scope/`, `validation/menu-audit/2026-11-29/worlds-publication-paint/` and `validation/menu-audit/2026-11-30/publication-brand/`. The first capture attempt with an unsupported set name selected the shorter audit flow; its screenshot-count check rejected it. The capture selector was generalized and the complete dated publication audit above then passed.

These checks validate menus, rendering, world scope and command registration. Audio playback and multiplayer audio sharing were not retested; the release remains an alpha and documents the incomplete multiplayer workflow.
