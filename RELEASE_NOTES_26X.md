# 3.1.1 Port 1: Minecraft 26.x

Unofficial NeoForge and Fabric builds for Minecraft **26.1.2, 26.2 and 26.3**. Java 25 is required.
Use one loader-specific mod JAR and the matching pinned dependencies; install them on client and server.
The historical 1.21.1 branch/file is not replaced.

## Source Branches

| Minecraft | Branch | Contents |
| --- | --- | --- |
| 26.1.2 | [codex/minecraft-26.1.2](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-26.1.2) | Shared source and both loaders; defaults to 26.1.2 |
| 26.2 | [codex/minecraft-26.2](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-26.2) | Shared source and both loaders; defaults to 26.2 |
| 26.3 | [codex/minecraft-26.3](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-26.3) | Shared source and both loaders; defaults to 26.3 |

From the repository root, `./gradlew build verifyRelease` builds NeoForge. From `fabric/`, `sh ./gradlew build` builds Fabric.
Both use the branch's `minecraft_version` in root `gradle.properties`; `-Ptarget_minecraft=<version>` explicitly overrides it.
Runtime dependencies, filenames and publication steps are in [CURSEFORGE_UPLOAD.md](CURSEFORGE_UPLOAD.md).

## Changes

- Migrates the official 3.1.1 gameplay/assets to native NeoForge and Fabric 26.x adapters.
- Includes directional handshakes and slap burial from the inspected modern official Fabric variant.
- Synchronizes grab/dismount cleanup for both participants.
- Hardens charged input, delayed effects, session ownership, pose validation and animation/first-person recovery.
- Allows slaps independently of dap startup configuration and accepts all four raw fish at charge start.
- Keeps fish-only charges out of dap pairing/fire/Heaven readiness.
- Restores legacy normal-facing preconfirmation with held items and non-fish item-swap releases without reopening fish-charge pairing.
- Keeps the original animation/protocol ordinals and gameplay timing constants.

## Verification And Limits

**Post-publication warning:** the original Port 1 binaries do not contain the local
strong-slap world-ownership or huddle corrections. Validation reproduced status leaking across
host world changes and a two-player singleton huddle cancellation crash; Fabric 26.3 also
failed the native shutdown watchdog with huddle timer threads alive. Avoid huddles in this
beta and retain these warnings in upload changelogs. The live GitHub release notes contain
the current warnings; the originally uploaded source/manifest/assets remain historical.

The final handoff manifest records the exact JAR hashes and current verification scope.
Seven registered item-boundary cases compare the retained legacy and candidate JARs, exposing four over-broad-guard regressions while retaining fish-charge exclusions.
The earlier six-target **321-test / 132-network-phase** checkpoint is immutable in `audit/slap-input-current-matrix.json` and predates the final item-boundary correction.
The expanded suite has **328 required tests**, including the seven new cases; current results are recorded separately, not substituted into older reports.

Programmatic keys, native socket clients, rendered scenes and server fixtures are not exhaustive manual playthroughs of every ability.
Optional add-ons, acoustic output, every observer/overlap case, and complete world-switch/lifecycle behavior are not certified.
Earlier unrelated flair/QTE diagnostics remain documented; later passing suites are not retroactive proof of their cause.
The existing test-only storage workaround avoids a captured vanilla macOS `getfsstat` wait and is not included in release JARs.
Use Beta release labels while these coverage limits remain. Do not describe this handoff as proof that every possible bug is fixed.
