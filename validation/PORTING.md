# Custom Music Disc 1.1.4 — Fabric 26.4

Validated on 16 December 2026. Base: Fabric 26.3 at commit 41bd7e7, with the complete 1.1.4 feature set, equalizer branding and world-local delegated library access. This port targets Minecraft **26.4 only**.

Release JAR: `custommusicdisc-1.1.4+26.4.jar`. SHA-256: `9682e4f78f277572097269f5af9acb8f251339486004eb6e8c8567e8118770f5`.

## Runtime and build

- Java 25; Fabric Loader 0.20.1; Fabric API 0.169.4+26.4.
- Loom 1.20.2 and Gradle 9.9.4. Loom 1.20.2 requires at least Gradle 9.9.0; the previous wrapper was rejected before compilation.
- Mod Menu 22.0.0-rc.1 is optional and is itself a prerelease. It is installed in the isolated menu capture profile.

## Port changes

- GUI extraction receives a single GuiGraphicsExtractor; mouse positions and partial ticks come from that extractor. Draw-only layers keep their existing order through an accessor to Screen.renderables, without adding interactive dummy widgets.
- Modal parent rendering uses extractWithoutMouse. Widget visibility uses setVisible. Existing positions, typography, button geometry, hover delays and input capture are preserved.
- TextureProvider2d reads mod/resource-pack icons. World thumbnail providers reopen their PNG on resource reload; normalized full-image UVs scale the complete thumbnail instead of cropping its upper-left corner.
- Painted item tint codecs register in BuiltInClientRegistries. The populated runtime sound event is selected through the new resolveAndSelectSound callback, preserving native positional MP3 streaming.
- Jukebox observation targets tickWithRecord and tickWithoutRecord. Original insertion/change, duration and listener logic remains active.
- Commands use Fabric PermissionPredicates and the new serializable StringArgument/ServerOnlyCustomSuggestion APIs. The actual operator/world-owner/full-library grant decisions remain in DiscEditorPermissions. Grants retain UUID persistence, offline revocation, per-world isolation and cancellation of stale asynchronous editor callbacks.

## Current validation

- 63 unit assertions, no failures, errors or skips.
- 106 dedicated-server/storage/audio assertions, including corrupt/future data, legacy migration, bounded storage, external recovery and imports with/without FFmpeg.
- 48 assertions with two real graphical clients, plus two independent pre-join painter checks. These cover catalogue/audio synchronization, mono positional decoding, actual jukebox insertion/end, a second listener, returning listeners, simultaneous jukeboxes, remote edits, imports, sharing, recovery and rejected unauthorized/stale/checksum-invalid operations.
- 29 permission assertions and five after a real restart; full-library grant, existing-disc edits, upload, rejected onward delegation, immediate editor/modal closure, interrupted uploads, stale sharing completion and durable offline revocation.
- 30 assertions with an actual integrated-server owner, cheats disabled and a second native LAN client.
- 11 cold-painter assertions, two screenshot icon checks and one full-colour world-thumbnail check.
- 34 native menu captures and 85 interaction assertions, including compact windows, confirmations, sharing, painting and keyboard focus.
- The unchanged official e4mc 6.2.3 modern candidate is **incompatible with 26.4**. Its network/login mixins fail before game initialization, both with Custom Music Disc and in a separate control without this mod or its QA entrypoints. The first failing hook differs by class-loading order: ConnectionMixin/killDoubleEncryption with the music mod, and ClientHandshakePacketListenerImplMixin/handleHello without it. No tunnel is established, no e4mc permission assertions pass, and none are included in the total. See [the isolated incompatibility evidence](port-26.4/e4mc-incompatibility/). Use ordinary LAN or a dedicated server and wait for an e4mc build supporting this game. The permissive >=26.1- metadata was not edited.

- Clean distributed-JAR startup, world saves for all three dimensions and shutdown on the official installed Fabric server; no QA instrumentation in the release JAR.

Total: **382 current assertions**, plus 34 captured screens and the installed-server smoke. Every actor identifies the same clean release SHA. See [PORTING-AUDIT.json](PORTING-AUDIT.json) and [compact evidence](port-26.4/).

## Observed regressions and scope

The initial server boot exposed the removed jukebox tick target and then rejected the old command predicates, argument and suggestion types. The initial renderer exposed missing mod icons (zero red/green icon pixels) and cropped world thumbnails (zero fixture-colour pixels). A native network run reproduced five audio failures out of 48 checks because the old sound resolution method was no longer called. These were fixed and the final artifact was retested. Failed diagnostic attempts remain archived locally and are documented in [PORT-26.4-OBSERVATIONS.json](PORT-26.4-OBSERVATIONS.json); they are not counted as current PASS.

The historical MenuVisualAudit item probe also attempted to create a gameplay stack before title-screen components were bound. It now uses the same display-safe stack factory as the real GUI. The independent cold-boot test still verifies the unbound state and the actual painter path.

This is targeted Windows coverage, not an exhaustive guarantee for every platform, modpack or media file. No official Custom Recipe Fabric 26.4 artifact was declared in the metadata checked; the previously recorded official Custom Loot Tables project lookup returned 404. Their metadata was not changed and companion integration is not claimed. NeoForge 26.4 contained only beta builds at the upstream check, latest `26.4.0.34-beta`, so no NeoForge 26.4 worktree or release was created. Primary metadata is retained in [UPSTREAM-26.4.json](UPSTREAM-26.4.json).

The inherited 26.3 AUDIT/PERMISSIONS/PUBLICATION reports remain dated historical evidence. They do not validate this new port.

## Reproduce the current checks

Use the Java 25 toolchain. Build the production JAR first, then prepare the QA classpath before opening clients:

```powershell
.\gradlew.bat build --no-daemon --no-watch-fs --console=plain
.\validation\Prepare-DeepAudit.ps1
Copy-Item build/deep-server-project/qa-launch-candidate.json build/deep-server-project/qa-launch-paint-patched.json
python validation/Run-PaintRegression.py --phase patched
python validation/Run-PortMenus.py
python validation/Run-PortRegression.py
python validation/Run-PortE4mc.py # expected startup failure for this exact old e4mc candidate
python validation/Control-E4mcOnly.py # independently reproduces its own login-mixin failure
python validation/Verify-Fabric264.py
```

The e4mc observer requires the SHA-512-verified official candidate described in E4MC-CANDIDATE-26.4.json. All profiles are disposable. At most two graphical QA clients run together; do not run the historical companion capture flags with 26.3 companion JARs on this game.
