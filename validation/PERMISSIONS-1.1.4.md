# Custom Music Disc 1.1.4+1.21.11-neoforge — permission patch

Validated on 11 December 2026 for NeoForge / Minecraft 1.21.11. The current clean release JAR has SHA-256 `5802deb18f06ec928e16b2a24be9500bce8e7c37f53c077bb238880853867df9`.

## Behavior

Operators and the actual solo/LAN world owner can grant access to the complete current-world disc library without granting Minecraft operator status. The owner keeps access with cheats disabled. Recipients must be online with Custom Music Disc installed when granted access. Delegates can import MP3s, edit existing discs and textures, configure loot, recover backups and share collections, but cannot delegate access.

```mcfunction
/custommusicdisc permissions grant PlayerName
/custommusicdisc permissions revoke PlayerName
/custommusicdisc permissions list
```

Revocation accepts saved offline names or UUIDs, closes editor forms/confirmations, cancels incoming/outgoing transfers and invalidates queued asynchronous commits. UUID grants survive restarts and remain in the world save's `data/custommusicdisc-permissions.json`. Permission data is excluded from disc collection exports and automatic library recovery. Invalid or future-version data disables delegated access on world load while preserving the original file.

## Current validation

- 63 unit tests, including 12 new persistence, UUID, isolation, corruption/future-data and failed-write cases: no failures, errors or skips.
- 29 native network checks and five real-restart/offline-revocation checks per exact game version listed in the JSON report.
- Two real modded clients exercise initial denial, a full-library grant, edits to a preexisting server disc, MP3 upload, denied onward delegation, a partially received upload, revocation, rejection of remaining chunks and forged saves, stale asynchronous sharing callbacks, regranting and automatic closure of the editor and an unsaved-changes modal.
- A clean distributed JAR starts, saves its worlds and stops on a normal installed NeoForge dedicated server. Forge 1.16.5 runs with Java 8.
- The equalizer icon and the three permission classes are present. QA instrumentation is excluded from the release JAR.

The precise observations, timestamps, artifact fingerprints and clean-server receipts are in [PERMISSIONS-AUDIT-1.1.4.json](PERMISSIONS-AUDIT-1.1.4.json) and `permissions-1.1.4/`. Earlier `PORTING-*` reports remain historical and are not included in these counts.

A controlled background sharing completion is released only after revocation. The previous JAR reopened a stale confirmation (28 PASS / 1 targeted FAIL); the fixed JAR must keep the editor closed. Native file chooser callbacks also require their original screen to remain active, preventing a pending remote import from falling back into a local library.

## LAN and e4mc scope

The main Fabric 26.3 integrated-server harness separately passes 30 checks with the actual owner, cheats disabled and a native LAN guest. A second 30-check run passes through an actual public e4mc domain using official e4mc 6.2.3 (Modrinth version RNDvrMAd). The guest's connection log confirms that domain as its target, and both native clients complete the grant/edit/import/revoke scenario through the public relay. This public-tunnel run is specific to Fabric 26.3; it is not presented as an Internet test on every loader/version. Permission decisions use the server player UUID and world ownership, not the remote IP. The test uses disposable synthetic accounts and a copied QA world; no production authentication settings are changed.

e4mc is an optional host mod and must support the chosen Minecraft version. Its official version list has no 1.16.5 release; do not force its metadata to install it there. Standard LAN and dedicated-server permissions remain available for Forge 1.16.5.

This is targeted Windows regression coverage, not an exhaustive guarantee for all operating systems, modpacks, concurrent edits or tunnel services.



An earlier run passed all 34 assertions but its verbose Log4j extended throwable renderer initialized optional Unix Netty classes on Windows and emitted AppenderLoggingException/NoClassDefFoundError. Those raw logs remain archived locally. A complete repeat with the same clean release JAR and an explicit standard INFO console using plain %ex stack traces passed all 34 checks with no fatal-signature matches. WARN, ERROR and FATAL remain visible; no production code or error-detector exemption was added. See permissions-1.1.4/logging-observation.json.
