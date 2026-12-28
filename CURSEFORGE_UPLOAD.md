# CurseForge Upload Checklist

Project: [Dap ur Homies (unofficially neoforged)](https://www.curseforge.com/minecraft/mc-mods/dap-ur-homies-unofficially-neoforged), ID `1597240`.

**Known-issue gate:** the six prepared Port 1 files are the original published beta, not the
subsequent local lifecycle-fix candidate. A native probe reproduced old strong-slap neck/deafness
status being re-applied after the host changes worlds. Keep the warning from the
[beta release notes](https://github.com/MXUMX/Dap-ur-Homies-neoforged/releases/tag/26x-3.1.1-port.1-beta)
in any upload changelog; do not advertise that these files contain the world-switch fix or
promote them to Release while its replacement is still being validated.

**Huddle warning:** subsequent two-client validation found a server crash when one player
leaves a two-player huddle and the remaining player fills its bar. The reproduced candidate
shares the uploaded beta's unchanged huddle code. Fabric 26.3 also hit the native shutdown
watchdog with uncancelled huddle effect timers. Local minimum-two and finite-timer fixes are
under validation and are not in the six Port 1 files. Add these warnings to any beta changelog;
do not advertise the local fixes as uploaded or remove known-issue gates prematurely.

## Files

Upload six normal mod JARs as separate main files, not as sources, development JARs or additional files.
The prepared folder is `dist/3.1.1-port.1/`; verify `manifest.json` and `SHA256SUMS.txt` before uploading.

| Minecraft | NeoForge File | Fabric File |
| --- | --- | --- |
| 26.1.2 | `coopmod-neoforge-3.1.1-port.1+mc26.1.2.jar` | `coopmod-fabric-3.1.1-port.1+mc26.1.2.jar` |
| 26.2 | `coopmod-neoforge-3.1.1-port.1+mc26.2.jar` | `coopmod-fabric-3.1.1-port.1+mc26.2.jar` |
| 26.3 | `coopmod-neoforge-3.1.1-port.1+mc26.3.jar` | `coopmod-fabric-3.1.1-port.1+mc26.3.jar` |

For each file, select its exact Minecraft version and exactly one loader. Do not label NeoForge files as Forge or Fabric.
Use a distinct display name, for example `3.1.1 Port 1 - MC 26.2 - NeoForge`.
Use **Beta** until the remaining playthrough/compatibility coverage is complete; do not advertise exhaustive feature parity.
Add the changelog from [RELEASE_NOTES_26X.md](RELEASE_NOTES_26X.md), then submit the files for moderation.
These are mod uploads, not a new project or a modpack submission.

## Dependencies

All profiles need **Java 25**, the matching mod JAR, and the exact tested **Player Animation Library 1.2.8 merged distribution** on client and server.

| Minecraft | Tested NeoForge | Tested Fabric Loader / API | Required PAL File |
| --- | --- | --- | --- |
| 26.1.2 | 26.1.2.130 | 0.20.1 / 0.155.2+26.1.2 | `PlayerAnimationLibMerged-1.2.8+mc.26.1.jar` |
| 26.2 | 26.2.0.93 | 0.20.1 / 0.161.0+26.2 | `PlayerAnimationLibMerged-1.2.8+mc.26.2.jar` |
| 26.3 | 26.3.0.118 | 0.20.1 / 0.167.0+26.3 | `PlayerAnimationLibMerged-1.2.8+mc.26.3.jar` |

Set [Player Animation Library](https://www.curseforge.com/minecraft/mc-mods/player-animation-library), project `1283899`, as a required dependency.
Set [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) as required **only on the Fabric files**. Avoid project-wide defaults that add Fabric API to NeoForge files.
NeoForge does not require Fabric API, Forgified Fabric API or Sinytra Connector.
Do not include PAL itself or thin Maven development libraries in this mod's upload.

**Installer check:** PAL's page currently lists newer 1.2.10 files, but these builds intentionally declare exact 1.2.8 requirements.
Test a fresh CurseForge-app profile. If it selects newer PAL automatically, explicitly select the matching 1.2.8 release.
Do not claim compatibility with 1.2.10 or loosen metadata without testing it. Pinned tested downloads are linked in `audit/pal-distributions.json`.

## Project Page

- Update the summary/description from a 1.21.1-only NeoForge port to unofficial 26.1.2/26.2/26.3 ports for NeoForge **and Fabric**. Keep the existing slug and historical 1.21.1 file.
- Explain that upstream now supplies native NeoForge 1.21.1; the maintained work here targets 26.x. Remove the blanket claim that the original mod still needs Connector.
- Add the dependency table above, Java 25, installation on both sides, and a warning not to install both loader JARs together.
- Link the [version branches](RELEASE_NOTES_26X.md#source-branches), [issue tracker](https://github.com/MXUMX/Dap-ur-Homies-neoforged/issues), and upstream author/project. A source link to historical `main` alone hides the 26.x code.
- Review the old keybind list against current Minecraft Controls. In this source, T is labelled `Kick (Hold)` and V `Clap / Shield`; older standalone descriptions are not a complete guide to contextual actions.
- Add current gameplay screenshots/video. Retained inventory/handshake audit frames are limited spot checks, not promotional proof of every ability.
- Preserve the Anteryo MIT notice and original credits. Check permissions/notices for all redistributed upstream assets and optional third-party content before publishing.
- Keep `Client & Server`. Do not mark optional MCA/Punchy/EMF/shader integrations as required or fully verified.

## References

File fields, version tags, relations and moderation: [CurseForge file types](https://support.curseforge.com/support/solutions/articles/9000197242-file-types-and-additional-fields).
Loader tags: [CurseForge modloader compatibility](https://support.curseforge.com/support/solutions/articles/9000202116-modloaders-for-minecraft).
Existing page: [project](https://www.curseforge.com/minecraft/mc-mods/dap-ur-homies-unofficially-neoforged).
