[![Modrinth Downloads](https://img.shields.io/modrinth/dt/1Ls2pii3?logo=modrinth&style=for-the-badge)](https://modrinth.com/mod/dap-ur-homies-unofficially-neoforged) [![CurseForge Downloads](https://img.shields.io/curseforge/dt/1597240?logo=curseforge&style=for-the-badge)](https://www.curseforge.com/minecraft/mc-mods/dap-ur-homies-unofficially-neoforged)

# Dap ur HOMIES

Cooperative Multiplayer Moves for Minecraft
This mod adds cooperative player-to-player interaction mechanics, with native NeoForge and Fabric builds. Dap your friends, high-five, hug, grab & throw, and pull off combo chains with perfectly timed QTEs.

Development targets Minecraft Java **26.1.2, 26.2, and 26.3** on both **NeoForge and Fabric**,
not 1.21.1. The full official 3.1.1 migration is active in this source tree. Gameplay and assets
are shared; loader-specific event, networking and rendering adapters use each loader's native API.
The default target is 26.2. Each loader/version produces a separate JAR.
These are development builds, not complete feature-parity certification; the progress report
records the runtime evidence and remaining work. For native NeoForge 1.21.1, use the
[official release](https://modrinth.com/mod/dap-ur-homies/version/2lJ9hXUx).
The previous 1.21.1 port remains on [`main`](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/main) as historical source.

## 26.x Handoff

Version-specific source branches contain both loaders and default both builds to their Minecraft version:
[26.1.2](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-26.1.2),
[26.2](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-26.2),
[26.3](https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-26.3).
See [release notes](RELEASE_NOTES_26X.md), [exact artifact/dependency manifest](release-manifest.json),
and the [CurseForge upload checklist](CURSEFORGE_UPLOAD.md).
These are beta handoff builds, not exhaustive all-feature/all-bug certification. PAL **1.2.8**
is an exact requirement; the newer 1.2.10 release is not a tested drop-in replacement.
The final item-boundary correction restores legacy held-item preconfirmation/release behavior
while keeping active fish charges out of dap matching. Current and historical verification
scopes are kept separate in the release notes and audit reports below.

**Published beta warning:** post-publication checks found strong-slap status leaking across
host world changes, a two-player huddle cancellation crash, and a Fabric 26.3 shutdown failure
from uncancelled huddle timers. Local ownership/minimum-two/finite-timer corrections are being
validated and are **not in the published Port 1 downloads**. Avoid huddles in that beta.
See [current validation progress](FULL_PORT_PROGRESS.md#post-publication-lifecycle-follow-up)
and the [live beta warnings](https://github.com/MXUMX/Dap-ur-Homies-neoforged/releases/tag/26x-3.1.1-port.1-beta).

Comparison also found additional directional-handshake and slap-bury systems in the official
Fabric 1.21.11 variant. Both are now integrated into the shared source. Its active Black Flash
chrome/grade shader calculations and parameters already match our migrated resources; extra
staged assets are not active Java features. Runtime evidence and remaining branches are tracked
separately; this is not complete parity certification for every feature or compatibility mod.
The preceding completed six-target full packaged checkpoint is [audit/ordinary-slap-current-matrix.json](audit/ordinary-slap-current-matrix.json):
300 server tests, 175 codec round trips, fenced client packet probes and a 132-phase
two-client scenario on all six packaged builds. A separate 15-phase socket probe per build
checks actual reconnect, the original three-minute strong-slap expiry and enchanted-apple cure.
The ordinary-slap follow-up covers owned delayed impacts, scoped aerial look release and
front-slap first-person recovery. All six packaged profiles now also exercise natural bound-G
weak/front/fish slaps, inventory closure, camera/flash/entity state and PAL recovery. Fish is
selected while G is held in that checkpoint. See
[ordinary-slap progress](FULL_PORT_PROGRESS.md#ordinary-slap-ownership-in-progress).
The subsequent held-fish input fix has fresh 321-case development server suites on all six
targets and focused installable two-client COD probes with `enableDap=false` from startup.
It accepts raw fish at charge start, maintains slap-only progress without dap fire/Heaven
readiness, and prevents that charge from pairing into a dap. This earlier scoped report
predates the final handoff; post-publication full client/network checks now pass on all six
published binaries. Later local fixes have separate artifact-specific evidence. See
[held-fish input progress](FULL_PORT_PROGRESS.md#held-fish-and-independent-slap-input).
Both 26.2 loaders also pass native held-fish input with daps enabled for COD, salmon,
pufferfish and tropical fish. The exact scoped results, changed-class inventory, old-JAR
regressions and installed artifact checks are in [audit/slap-input-progress.json](audit/slap-input-progress.json).
The preceding [disconnect checkpoint](audit/strong-disconnect-current-matrix.json) and
[development-server evidence](audit/ordinary-slap-progress.json) remain historical.
The earlier [test-only QTE acknowledgement fix](audit/strong-qte-ack-verification.json)
passes focused 13-phase strong-slap workflows on all six then-current, pre-input-fix installable mods, plus
two no-trace/no-delay controls. A controlled missed input still fails. This is not a new
132-phase/reconnect matrix or a gameplay-window change; the original uninstrumented Fabric
failure remains consistent with, not directly attributed to, the reproduced audit race.
The current 26.2 installable mods on both loaders also pass the complete 132-phase network
scenario, rendered client/disconnect checks, 321-case server suites and disabled/independent-QTE
startup profiles. This is a two-target refresh, not a six-target reconnect checkpoint:
[audit/slap-input-packaged-progress.json](audit/slap-input-packaged-progress.json).
A test-only aerial completion correction aligns its assertion with actual impact/release and
retains the original three-second hold. Measured stall and premature-release controls are in
[audit/aerial-slap-epoch-verification.json](audit/aerial-slap-epoch-verification.json).
Nineteen ordinary-dap/positioning cases cover
completion, interruption, re-entry, player replacement and handoffs. Shared QTE input/maintenance
is independent of dap startup; dedicated configuration profiles check this separately. The
socket scenario includes bound G/H, default QTE clocks and interrupted ordinary-dap recovery.
Twenty-three flair cases cover tier scaling, clean/perfect/run buff values, input burn rules,
replacement and participant invalidation. Both socket clients also observe flair prompt
cancellation/replacement and perfect buffs. Flair entry/delays are seeded and its socket input
uses the real payload, not raw keyboard events; blast physics and full dap-run entry remain open.
Seventeen clean mid-tier cases cover completion, cancellation, reentry and ownership of freezes
and flair windows. Two clients also complete clean tier through bound G, recover first-person
and movement state, and retain a replacement visual past the retired unfreeze deadline.
Charge/release clocks are controlled for that branch; its 210ms impact and 880ms freeze stay unchanged.
Twenty-one facing-perfect cases cover impact/completion, positioning, cleanup/reentry, invalid
participants and preservation of newer interactions/freezes. Both clients observe the actual
paired PAL roles, impact payload, rejected charge reentry, movement/first-person recovery and
replacement retention past the retired 4083ms completion. Charge/release classification and
Black Flash chances are controlled; original animation/effect durations are retained. The
dormant extender still needs fuller coverage.
Thirteen readiness/charge cases preserve grab/catch-ready exclusion, retire push readiness on
accepted charge, and reject late poses or superseded senders. Both clients verify PAL/first-person
recovery through bound G and R. Push arming and charge clocks are seeded, not full push/catch
playthroughs. Disabled-feature and independent-QTE startup use installable JARs on both loaders.
An earlier Fabric 26.1.2 H-key QTE timed out; the unchanged diagnostic rerun passed, but its
cause remains unconfirmed and is not claimed fixed.
Charge clocks and expected QTE buttons are controlled; key pulses are programmatic. This is
not every ability's complete playthrough or full gameplay parity certification.
Fourteen non-facing perfect cases and five timing/release/turn boundary cases pass on all six
packaged targets, including the expanded socket flow. The earlier
[partial report](audit/perfect-dap-progress.json) is historical. Current evidence is retained
in `.audit-cache/`, outside Gradle build cleanup. Some older temporary diagnostics are no longer
available; the current report lists those gaps and does not claim to replay the full historical
red-log collector. Official binaries were restored and checksum/source checks repeated separately.
The [ready-charge report](audit/ready-charge-verification.json) preserves the preceding checkpoint.
Fourteen normal-facing core cases and nine boundary cases now pass on all six targets.
Both socket clients complete actual vanilla mutual confirmation, held-G looping, release,
PAL/first-person/movement recovery and interrupted partner cleanup preserving replacement
playback. Charge age and the second entry are seeded; the hold/release clocks are unchanged.
The [normal-facing partial report](audit/normal-facing-progress.json) and preceding
[perfect checkpoint](audit/perfect-dap-current-matrix.json) remain historical.
Sixteen strong-slap core cases and seventeen delayed/status boundaries pass on all six targets.
All packaged socket flows also pass real bound G in the default type-1 green window and partner
cancellation, after porting the missing official modern Fabric QTE/G-window routing.
The [strong-slap partial report](audit/strong-slap-progress.json) and preceding
[normal-facing checkpoint](audit/normal-facing-current-matrix.json) remain historical.
All six packaged builds additionally complete actual `/slap` arming and G charge/release,
all six default-clock green windows, native PAL charge/hit and first-person/movement recovery,
neck resistance and native golden-apple use restoring sound settings and look control.
This new workflow does not seed charge/QTE/hit clocks. Earlier dap absorption is preserved and
included in damage accounting. The [107-phase checkpoint](audit/strong-slap-current-matrix.json)
remains historical. Native world disconnect now restores strong-slap sound preferences and
clears local movement/look/neck/flash state without curing the server status. All six builds
also pass actual guest reconnect with the original earned expiry clock, natural three-minute
expiry and native enchanted-apple use against a separately seeded second status. A synthetic
old-connection callback does not erase the rejoined effect. Only the strong-slap client class
changed in each release JAR. The two socket scenarios are separate, not one 135-phase run.
The [preceding workflow checkpoint](audit/strong-workflow-current-matrix.json) remains historical.
Acoustic output, physical input and other broad feature/lifecycle/compatibility paths are not
yet certified.
The [facing-dap](audit/facing-dap-verification.json), [clean-dap](audit/clean-dap-verification.json), [flair-window](audit/flair-window-verification.json), [ordinary-timeline](audit/ordinary-dap-timeline-verification.json), [QTE](audit/qte-routing-verification.json), [pose-packet](audit/pose-packet-verification.json), [live-charge](audit/live-charge-verification.json),
[charged-dap](audit/charged-dap-verification.json), [server-suite](audit/server-suite-verification.json) and
[modern-variant](audit/modern-variant-verification.json) reports remain historical checkpoints.

Local kick/dropkick fixes now pass normal, short-charge and full-charge native keyboard checks
on all six targets, including damage, knockback, both-client PAL and first-person/cooldown
recovery, plus 365 installed-server cases per build. Single-player dropkick hits now acknowledge
success instead of reporting a miss. Tests rebind the mod action to K: the inherited default T
also opens Minecraft chat and remains unchanged pending the key preference. See the scoped
[kick checkpoint](FULL_PORT_PROGRESS.md#core-kick-and-dropkick-checkpoint); this is not full-feature certification.

Local fall-catch fixes also pass ready/unready natural falls on all six targets, including
damage prevention, catcher PAL observed by both clients, and first-person/state recovery.
Readiness reset no longer cancels the catch animation; completion now follows the existing
clip's length. See the [fall-catch checkpoint](FULL_PORT_PROGRESS.md#core-fall-catch-checkpoint)
for the prepared-ledge scope, negative controls and remaining checks.

Mario-style head jumps now also pass actual W/Space approach, repeated bounce, both PAL roles,
rise/landing/recovery and out-of-range controls on all six targets. The launch preserves
accepted horizontal movement instead of zeroing it; the original vertical impulse, cooldown
and role durations remain unchanged. See the [Mario-jump checkpoint](FULL_PORT_PROGRESS.md#core-mario-jump-checkpoint)
for exact artifact-specific evidence and remaining checks.

Clap timing tiers, synchronized claps, animal reaction and grounded Todo swaps now pass on all
six development builds. Clapping also respects active grab/catch readiness on the server,
matching the modern official busy guard. See the [clap checkpoint](FULL_PORT_PROGRESS.md#core-clap-and-todo-checkpoint)
for the granted-effect fixture and other limits; the separate earned Todo checkpoint below
now covers the normal airborne slide/attack loop.

Thrown-player spin, normal ground pound and helicopter-to-mega-pound flows now pass on all six
development builds. The rider stays aboard through the shared dive, throw cleanup no longer
clears dive/landing playback, and late ready-animation relays cannot overwrite a holding or
released pose. See the [spin/pound checkpoint](FULL_PORT_PROGRESS.md#core-spin-and-ground-pound-checkpoint)
for the creative-arena scope and controlled relay reproduction. A subsequent
[Survival checkpoint](FULL_PORT_PROGRESS.md#survival-spin-and-rider-protection) passes all six
builds with rider-only shared-impact protection, an active-dive fall guard, native animation/
control recovery and 381 server cases per build. Ordinary spin and detached riders retain
vanilla fall damage; broader interruption and terrain-destructive checks remain separate.

Natural moving-fire charge/follow-up and sustained R/Shift hugs now also pass on all six of
those same builds, including paired animations, regeneration effects and control recovery.
See the [fire/hug follow-up](FULL_PORT_PROGRESS.md#fire-and-hug-cross-version-follow-up) for
the creative-fixture scope and the separate audit-input corrections; this is not full parity certification.

Fall dap and squash now pass natural G/walk/fall hit and miss controls on all six development
builds: victim damage/items/effects, full 25-second expiry and both-client animation/control
recovery. Fast descending contacts are checked between ticks within the original reach.
See the [fall-dap checkpoint](FULL_PORT_PROGRESS.md#core-fall-dap-and-squash-checkpoint)
for the Creative-attacker/Survival-victim fixture and 389-case installed-server evidence;
Survival-attacker fall damage and broader feature certification remain open.

Ordinary dap combo chains now also pass G-first/H-first complete rapid chains and unanswered
timeout on all six builds, including paired animation and control recovery. Active combo G
prompts no longer get consumed as flair on the client or server. New configs enable chains;
existing explicit disabled settings are preserved. See the [combo checkpoint](FULL_PORT_PROGRESS.md#core-dap-combo-chain-checkpoint)
for the 395-case installed-server evidence and remaining checks.

Natural Heaven dap now passes on all six builds in a no-grief Survival fixture, including
ascent, paired animation, safe return, temporary-flight cleanup and normal/muted sound
restoration. Returning inside the floor and forcing master volume to 100 percent are fixed;
the finished overlay also retires. See the [Heaven checkpoint](FULL_PORT_PROGRESS.md#core-heaven-dap-checkpoint)
for the Speed-effect prerequisite, 399-case server evidence and remaining terrain/cancellation checks.

Native `/sit` and F-assisted stand-up now pass on all six builds in Survival, including paired
animations, full control recovery and command re-entry/toggle. The scripted lift no longer
accumulates fall damage; ordinary fall damage is retained. See the
[sit-assist checkpoint](FULL_PORT_PROGRESS.md#core-sit-assist-checkpoint) for 403-case installed-server
evidence, the range control, fixture details and remaining interruption/lifecycle checks.

Human-shield combat now also passes on all six unchanged builds: native melee and moving-arrow
redirection, paired animations, normal damage after shield exit and complete drop/control recovery.
See the [combat checkpoint](FULL_PORT_PROGRESS.md#core-human-shield-combat-checkpoint) for the
Survival fixtures, inherited server evidence and remaining damage/lifecycle checks.

Air steering now sends neutral input when W/A/S/D is released, stopping further steering
acceleration without cancelling momentum. All six packaged builds pass native charged throw,
four-direction steering, release and landing recovery, plus the existing elytra/Space boost
and recovery. The [air-control checkpoint](FULL_PORT_PROGRESS.md#core-air-controls-checkpoint)
records Creative fixtures, fresh 403-case server suites, audit-only corrections and two
unresolved first-run Fabric 26.3 misses with unchanged passing retries.

Modern spear input now requires a held spear/trident, with configurable item-ID matching and
an opt-in any-item setting. Client steering acknowledgement and networked flying poses are
implemented too; saved spear tuning is preserved. All six targets pass native normal/missile
throw, impact and recovery checks, plus 415 installed-server cases. Spent missiles no longer
fall through into ordinary strikes. The [spear checkpoint](FULL_PORT_PROGRESS.md#core-modern-spear-checkpoint)
records Creative/input/camera fixtures, failure controls and remaining modes. Main-feature
work still remains; this is not a finished base-feature release.

Sike now distinguishes pre-held right-click plus H from a fresh handshake-arm click after H.
Its longer G follow-up also keeps its own freeze when the earlier stun/animation timer ends.
All six targets pass native follow-up, timeout, mutual fake-out and handshake input controls,
plus 419 installed-server cases. The [Sike checkpoint](FULL_PORT_PROGRESS.md#core-sike-follow-up-checkpoint)
records Survival/input fixtures, damage/launch/recovery evidence and limits.

Mahito now completes native potion use, G curse transfer, full-duration animation/sound decode,
death cleanup and vanilla respawn on all six targets; milk-before-dap removal passes too.
This fixes the normal death crash, early animation reset and incorrectly encoded sound,
with 425 installed-server cases per target. The [Mahito checkpoint](FULL_PORT_PROGRESS.md#core-mahito-checkpoint)
records fixtures, exact-JAR evidence and limits. Legendary outcomes
and other inventory-only modes still need normal-use work;
vanilla spear-use coverage and the default T/chat conflict remain open too.

The earned paired Black Flash chain now passes on all six targets, including all four links,
real rewards/saved-stat writes, unanswered-window expiry and first-person/input recovery.
Normal Black Flash expiry now clears the first-person mode it previously left active.
The [Black Flash checkpoint](FULL_PORT_PROGRESS.md#core-black-flash-checkpoint) records the
deterministic-roll/Survival/input fixtures, retained failure and inherited headless evidence.
That checkpoint alone does not certify Todo or complete the remaining base-feature work;
the later earned Todo checkpoint covers its normal slide/kick flow separately.

Bros normal entry, cooperative movement, Rush, Pulse, recharge, Bunker, basic shield combat
and Shift exit now pass on all six targets. Both end roles start their original ten-tick
clock and restore first-person/input state; the clock initialization matches modern Fabric.
The [Bros checkpoint](FULL_PORT_PROGRESS.md#core-bros-checkpoint) records the native damage,
health costs, exact artifacts, fixture corrections and remaining shatter/reformation scope.

Bros projectile-exhaustion shatter and timed reformation now also pass on all six targets.
Native arrows exhaust the shield; both players take the intended 18 damage, recover input,
walk back, rejoin with partial strength, wait the real 45-second regeneration interval, and
reform at full strength before resuming Rush. The
[shield reformation checkpoint](FULL_PORT_PROGRESS.md#core-bros-shield-reformation-checkpoint)
records actual memory fractions, paired recovery and unchanged production JARs. Other damage
routes and broader certification remain separate; this is not whole-mod completion.

Todo now passes the full earned Black Flash -> native pickup/charged throw -> airborne V
swap -> moving slide -> picked-target kick -> paired rewards/recovery loop on all six targets.
No player state, effect or action clock is seeded after earning. The
[earned Todo checkpoint](FULL_PORT_PROGRESS.md#core-earned-todo-checkpoint) records native
damage, both clients' recovery, exact artifact comparisons and explicit fixtures/limits.
One pre-entry Fabric 26.1.2 timeout remains unattributed despite an unchanged passing retry.
No active production logic changes in this validation pass, and the published beta and
whole-mod completion status remain unchanged.

# Current Port Features

Earned post-dap Duo Pose now passes native G/F entry, sustained idle, synchronized and
one-sided release, original ending timing and healthy paired animation/input recovery on
all six development builds. No production change is needed. The
[Duo checkpoint](FULL_PORT_PROGRESS.md#core-duo-pose-checkpoint) records exact unchanged
artifacts, fixtures, retained setup misses and limits. Legacy Bully code is inactive in
both inspected official versions, not a missing active port mode. Other normal feature
checks remain open in [the parity checklist](FEATURE_VERIFICATION.md); this is not completion
of the base feature set or the full port, and the published beta remains unchanged.

Ordinary charged legendary entry and its intentional paired-death outcome now pass on all
six development builds, including actual vanilla respawn. A missing first-person cleanup at
the existing34-tick dap-hit expiry is corrected. The
[legendary checkpoint](FULL_PORT_PROGRESS.md#core-legendary-checkpoint) records the preceding
failure, granted-Speed/no-grief/input fixtures and remaining branches. This does not make
legendary deaths nonlethal or certify every legendary variation.

The normal pact seal/confirmation/manual-betrayal flow now passes on all six development
builds, including saved record deltas and paired animation/input recovery. The existing
friendship cue is corrected from mislabeled MP3 to Ogg Vorbis and decodes natively on both
clients. The [pact checkpoint](FULL_PORT_PROGRESS.md#core-pact-checkpoint) records the failure,
exact audio-only archive change and remaining kept/death/reload/reputation checks. This is
not a new stable-release or whole-mod completion claim.

This source includes the official 3.1.1 systems below. Some paths and optional integrations
still need validation; see [the current progress report](FULL_PORT_PROGRESS.md),
[upstream comparison](UPSTREAM_COMPARISON.md), [feature verification matrix](FEATURE_VERIFICATION.md),
and [historical feature audit](FEATURE_AUDIT.md).

- Charged dap with `G`  
- Dap timing tiers  
- Dap combo chain  
- Dap hold/group dap (legacy hold input is unbound; not certified reachable)
- Face-to-face / normal dap  
- Fire dap and combo follow-up using `G`
- Heaven dap through high-speed Heaven-ready `G` contact
- High five with `H`  
- Directional handshake with timed movement-key combinations
- High five combo and ready hug; no separate active QTE-hug input
- Huddle  
- Grab readiness with `R`; the partner right-clicks to be picked up
- Throw grabbed players by holding and releasing right-click
- Human shield mode with left-click while carrying a player
- Spin/helicopter-style grab  
- Ground pound  
- Push interaction  
- Fall catch  
- Fall dap  
- Squash animation  
- Mario jump off another player  
- Kick/drop kick  
- Clap  
- Hug by both entering grab-ready with `R`, then holding `Shift` face-to-face
- Sit mechanic with `/sit`  
- Mahito (potion effect)  
- First-person animation support  
- Custom sounds  
- Custom player animations through Player Animation Library  
- Config file: `config/coopmoves.json`
- Black Flash, repeated dap chains, Todo slide/kick, lightning, aura and post effects
- Ready-five/hug/push, high-five pass and hype streaks
- Hand Spin, Spin Yeet and Bros paired movement/abilities
- Dap flair, run, bully interactions and duo poses
- Strong slap, sike follow-up and spear strike
- Aerial slap burial, timed jump escape and mining rescue
- Pact records, rally revival and flair barriers
- Black hood and cuffs
- Updated huddle, free look, impact compositing and optional compatibility hooks

See [the complete keybind list](KEYBINDS.md) for contextual controls and inactive legacy inputs.
The current local `port.2` candidate fixes moving fire charge and restores the G follow-up;
both 26.2 loaders pass the focused two-player workflow. Core ordinary/repeat/combo high fives
also pass on both loaders. A later local candidate fixes sustained-hug watchdog desynchronization
and passes both 26.2 loaders' native entry/healing/cancellation recovery and 346 installed-server
tests. These checkpoints cover their own exact binaries, not every feature or other versions'
playthroughs. None of these fixes is in the published `port.1` beta.

The subsequent shield/throw visual fixes pass a twenty-phase natural grab/escape/drop,
shield/return, full charged throw/landing and ready-push/landing/recovery workflow on all six
targets. Each exact candidate also passes 348 installed-server tests and both startup profiles.
This remains focused core-workflow evidence, not every ability variant or compatibility add-on.

The latest local high-five fixes correct 26.x speed detection and prevent client echoes from
replacing fast animations. All six targets pass native ordinary/mixed/sprint/explosive contacts,
repeat entry, timed combo and animation/control recovery, with 351 installed-server tests per
candidate. Passing, fake-outs and broader interruption variants remain separate checks.
These fixes are not yet in the published beta; see [full progress](FULL_PORT_PROGRESS.md).

Ready-five now also passes grounded/airborne R-ready/H contact, repeat entry and early R
cancellation on all six targets. The local fixes retire cancelled pair actions and acknowledge
the ordinary hand state, preventing delayed effects and lingering input ownership. Each exact
candidate passes 365 installed-server tests. Full-mod validation remains open.

### Requirements

Java 25 is required. Use the matching Minecraft, loader and PAL versions:

| Minecraft | NeoForge Minimum | Exact PAL Release |
| --- | --- | --- |
| 26.1.2 | 26.1.2.130 | [1.2.8+mc.26.1](https://modrinth.com/mod/player-animation-library/version/QmAdOGjK) |
| 26.2 | 26.2.0.93 | [1.2.8+mc.26.2](https://modrinth.com/mod/player-animation-library/version/ZMIJpO9T) |
| 26.3 | 26.3.0.118 | [1.2.8+mc.26.3](https://modrinth.com/mod/player-animation-library/version/xJ30QmpE) |

Install the matching mod and PAL on both the server and each client. The NeoForge build does
not require Fabric API, Forgified Fabric API or Sinytra Connector.
Use PAL's installable `PlayerAnimationLibMerged` release, not its thin Maven development JAR.
The merged release bundles its animation core and runtime libraries; it does not require
Fabric API when running on NeoForge. Archive/checksum evidence is in [audit/pal-distributions.json](audit/pal-distributions.json).
High-five passing is optional and now honors `enableHighFivePass` in `config/coopmoves.json`.

Fabric builds require **Fabric Loader 0.20.1 or newer**, the same exact PAL releases above,
and the matching Fabric API:

| Minecraft | Fabric API Minimum |
| --- | --- |
| 26.1.2 | 0.155.2+26.1.2 |
| 26.2 | 0.161.0+26.2 |
| 26.3 | 0.167.0+26.3 |

Use matching loader/version builds throughout a multiplayer session. Cross-loader multiplayer
compatibility is not certified.

### Building

With JDK 25 selected in `JAVA_HOME`, run `./gradlew build`.
The current development JAR is written to `build/libs/coopmod-3.1.1-port.2+mc26.2.jar`.
Development clients and servers use separate directories under `build/run-26.2/`.

Run `./gradlew runGameTestServer` for the server regression suite. It checks grab/dismount,
shield return, lifecycle events, interrupted groups, creative-tab duplication, feature switches,
and packet codecs. These tests do not replace a two-client visual/audio playthrough.
The development test mod is excluded from the release JAR.

Version-specific builds use `./gradlew -Ptarget_minecraft=26.1.2 build` or
`./gradlew -Ptarget_minecraft=26.3 build`, with isolated outputs under `build/versions/`.
These profiles are under validation, not a claim of release readiness.

Build Fabric with `sh fabric/gradlew build`, adding `-Ptarget_minecraft=26.1.2` or
`-Ptarget_minecraft=26.3` for the other versions. Its JARs are written under
`build/fabric/<version>/libs/`. The separate wrapper uses Gradle 9.5.1 for Fabric Loom;
the NeoForge wrapper remains on Gradle 9.2.1.

`sh fabric/gradlew runClientGameTest` runs the native command, creative inventory and GPU scene.
Then run `sh fabric/gradlew -I ../scripts/verify-fabric-network.gradle verifyNetwork` for two
independent loopback clients. `sh fabric/gradlew verifyRelease` checks the exact current
artifact's metadata, mixins, effects and absence of NeoForge/test bytecode. It also runs during
Fabric builds. The underlying `node scripts/audit-fabric-release.mjs <minecraft> <mod-version+mcSuffix> [jar]`
supports explicitly checking retained artifacts without selecting an older JAR accidentally.

The geometry, mixin, post-effect and PAL parsing checks are available as
`verifyGeometry verifyMixinTargets verifyPostEffects verifyAnimations` Gradle tasks.
`verifyRelease` checks the packaged JAR's metadata, version adapters, resources and SHA-512.

Run `./gradlew -I scripts/verify-disabled-features.gradle runGameTestServer` to verify packet
registration with features disabled, using a separate generated test configuration.

Run `./gradlew -I scripts/verify-network.gradle verifyNetwork` for the isolated two-client
loopback regression. Run the target's `runGameTestServer` first to generate its fixture world.
`runClientVerification` opens the creative inventory and captures the VFX/animation scene.
Run one target's audit at a time: Gradle task history can clean a previous target's class
outputs when switching profiles, and the network fixture uses the same loopback port.
