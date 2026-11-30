# Custom Music Disc 1.1.2 — issue #1 regression

Validated on 30 November 2026, Windows / JDK 25 / Fabric Minecraft 26.3.

Issue: https://github.com/Zazac1/Custom-Music-Disc/issues/1

The published 1.1.1 JAR reproduces `NullPointerException: Components not bound yet` when opening Paint on a fresh title-screen client before loading any world. Earlier menu audits had already initialized the item components and missed this cold-start case.

The painter now builds preview stacks with the display-safe helper used by the companion-mod conventions. Before world loading it prepares only missing display components; with a connection it resolves the current client registry. Already-bound components stay unchanged. The preview starts as `ItemStack.EMPTY`, and unavailable native previews fall back to the painted pixels.

Validation completed:

- **51 unit tests** passed.
- **11 fresh-client checks without companions**, and **11 with Custom Recipe / Custom Loot Tables**, passed: cold opening, rendering, model pixels, undo/redo, draft isolation, resize, empty-preview fallback and Apply.
- **48 dedicated-server/two-client checks** passed, including the painter after world connection with native jukebox components preserved.
- Both network clients opened a cold preview before joining, then received complete gameplay registry components.
- Two native cold-start screenshots were captured. [Standalone painter](../docs/images/paint-cold-start.png).
- Binary comparison against 1.1.1 confirms that only `DiscPaintScreen.class` and `MusicDisplayStacks.class` changed; the common gameplay/server classes remain identical. Audit classes are excluded from the production JAR.

Machine-readable proof: [AUDIT-1.1.2.json](AUDIT-1.1.2.json). Detailed runtime logs and JSON remain in the ignored `validation/runtime/issue-1/` and `validation/runtime/deep-server-candidate/` directories. The 1.1.1 validation remains historical.

To reproduce the focused audit, export the deep-audit client launch with `-PqaJar=<actual jar>` and `-PqaLaunchFile=qa-launch-paint-<phase>.json`; then run `python validation/Run-PaintRegression.py --phase baseline --expect-failure`, `--phase patched`, or `--phase companions` with the corresponding runtime. `python validation/Summarize-PaintRegression.py` verifies complete results and matching artifact hashes.

Artifact: `custommusicdisc-1.1.2+26.3.jar`, **979798 bytes**.

SHA-256: `f8db6c260c49b7d814f388186fe000867d9f6dfdaffa78861df0016696584d32`

SHA-512: `8ff73b9278919245fd868c55b27309cff90e1a8cf06c1e34e29a9091e63f26fb4cc178d5867f73407256d02262caba605fb3c0962465db772fb12012469f58db`
