# Minecraft 26.2 Feature Audit

**Historical baseline report.** Subsequent upstream-sync work fixes the three reproduced
runtime failures and adds lifecycle/creative-tab regressions. See [UPSTREAM_COMPARISON.md](UPSTREAM_COMPARISON.md)
for current results. The findings below are retained as evidence about `f30a18e`, not silently
rewritten as a certification of the current port.

Date: 2026-11-29. Baseline: `f30a18e`, branch `codex/neoforge-26.2`.

**Verdict: not ready to certify every feature as working.** Build and server startup pass,
but the expanded audit reproduces three gameplay/configuration failures and identifies
additional resource and lifecycle problems. Gameplay code was not changed during this audit.

## Evidence And Limits

- `./gradlew build runGameTestServer`: original build and grab/dismount test passed.
- Expanded `./gradlew runGameTestServer`: 14 tests executed, 11 passed, 3 failed.
  This includes Minecraft's built-in test: **13 mod tests, 10 passed, 3 failed**.
- Packet test successfully encoded and decoded **88 gameplay packet records** using their
  registered codecs, with equality and complete buffer consumption checks.
- `node scripts/audit-features.mjs`: inventories 124 Java sources and 152 resources,
  validates JSON and PNG signatures, checks referenced animations and sound files,
  and inventories configuration references. Full output: `audit/feature-assets.json`.
- Tests use real ServerPlayer behavior with outbound packets discarded by stub connections.
  They validate server state, not delivery, negotiation, rendering, or what a second client sees.
- No new two-client gameplay session or comprehensive visual/audio playthrough was performed.
  Previous client startup is not evidence of complete gameplay correctness.
- A referenced method, registered receiver, valid JSON file, or passing codec is not an
  end-to-end feature pass. Configuration reference counting does not prove the remaining
  settings are honored in every path.

## Confirmed Failures

1. **No-grief mode is incomplete (source-confirmed).** `MeteorStrikeHandler.impact` directly
   destroys blocks and creates TNT explosions without checking `noGriefMode` (lines 213-236).
   `GroundPoundHandler` also creates a TNT explosion at line 156 without that guard.
   Enabling no-grief mode therefore does not protect builds from all abilities.
2. **Shield-to-throw transition restores the rider but not the holder pose (runtime-confirmed).**
   `GrabMechanic.toggleShieldMode`, lines 803-817, restores `GRABBED` on the rider and sends
   the holding animation, but leaves the holder's authoritative pose at `NONE`.
   `shield_roundtrip` fails. Throw charging checks `GRAB_HOLDING`, so the restored state is inconsistent.
3. **Throw disable switch is ignored (runtime-confirmed).** `disabled_throw` still succeeds
   in throwing while `enableThrow=false`. The field has no consumers outside its declaration.
4. **Mahito disable switch is ignored (runtime-confirmed).** `disabled_mahito` still transfers
   the curse while `enableMahito=false`. Registration is unconditional and the transfer method
   does not read this setting.
5. **Missing/mismatched animations (resource-confirmed).** The controller references
   `ground_pound_dive` and `ground_pound_land`, which have no bundled definitions.
   `hug_start.json` defines `hug_starts`, but the controller requests `hug_start`.
   PAL's resource loader indexes the animation names from the parsed JSON, not the filenames.
6. **Broken resources (resource-confirmed).** `textures/mob_effect/mahito.png` contains WebP
   bytes rather than a PNG. `sounds.json` references missing `sounds/dap_hit.ogg`.
   Five sound subtitles use untranslated literal keys. The animation resource `dap _hold.json`
   and the MP3 path contain characters that are invalid in Minecraft resource identifiers.
   These latter files may be unused; their presence alone does not prove an active move is broken.
7. **Configuration coverage is misleading (source-confirmed).** 79 of 108 public configuration
   fields have no references outside `CoopMovesConfig`. Examples include shield enable/reduction,
   first-person enable, hug healing, particle density, sound volumes, mute, squash settings,
   throw power limits and grab cooldown. See the generated inventory for the complete list.

## Additional Risks Requiring Reproduction

- Disconnect cleanup does not call fusion/fused-pair, huddle, QTE-hug or dap-hold cleanup.
  Some handlers self-clean later, so missing calls alone do not establish a permanent leak.
  Disconnect during each phase and reconnect with both players to verify animation, freeze,
  invisibility, mounts and session state restoration.
- `/sit` is always registered, but `SitHandler.register()` runs only when `enableDap=true`.
  The command remains available with its maintenance tick/interaction receiver disabled.
- Mahito crafting cancels the normal result-update method and writes only `resultSlots`;
  its take hook clears the entire grid. Inventory synchronization, shift-click behavior,
  and excess ingredient consumption need actual container tests.
- Client initialization installs feature receivers and inputs unconditionally while server
  payload registration is conditional on local configuration. Matching and mismatched client/
  server configurations need connection tests; codec tests do not cover this.

## Full Feature Checklist

`Server pass` means only the stated server operation passed. `Review only` means the code/input
path was inspected and end-to-end behavior is unverified. `Fail` identifies a concrete problem.

| Feature | Result | Evidence / Remaining Verification |
| --- | --- | --- |
| NeoForge packaging and Java 25 build | Build pass | NeoForge metadata and mixin config packaged; test mod excluded from release JAR. |
| Dedicated-server loading | Server pass | Expanded suite starts and runs in a 26.2 server world. |
| Grab readiness, range and mounting | Partial server pass | `grab_dismount` tests real forced mounting; readiness input and boundary ranges still need client play. |
| Grabbed player manually dismounts | Server pass | Both server grab maps and poses reset. Remote visual correction still needs two clients. |
| Drop carried player | Server pass | `drop_escape` checks detach and both grab maps. |
| Escape from grab | Server pass | `drop_escape` checks rider escape and both grab maps. |
| Charged throw / yeet | Partial server pass; setting fail | Full-power throw detaches, applies velocity and enables thrown tracking. Charge input, landing and power bounds unverified. |
| Midair steering and elytra boost | Review only | Input, payloads and server branches exist; flight and landing behavior need play. |
| Throw power HUD and trajectory | Review only | Client HUD and extracted custom-geometry paths exist; visibility/framing not visually verified. |
| Carrying slowdown | Review only; numerical discrepancy | Constant says 0.6 multiplier, but applied total modifier is -0.04, giving about 0.96, not 0.6. |
| Human shield entry/cooldown/return | Fail | Entry, stand mount and immediate cooldown rejection pass; return-to-holding pose fails. |
| Shield damage redirection | Review only | Damage callback exists; chained shields, projectile hits and health/death need runtime tests. Settings unused. |
| Spin | Review only | Thrown-player input and start/stop/tick handlers wired; movement and timeout unverified. |
| Helicopter rider pickup and launch | Review only | Sweep, rider mount and detach paths exist; requires multiplayer spatial test. |
| Ground pound and mega pound | Fail / unverified physics | Dive and impact handlers wired, but dive/landing animation assets are absent and no-grief guard is missing. |
| Push | Review only | Entity-use callback, immunity and animation states wired; range, impulse and cooldown need play. |
| Falling catch | Review only | Ready mode, falling-player detection and catch animation wired; timing and fall-damage prevention unverified. |
| Mario jump | Review only | Jump request and player-below detection wired; bounce, sounds, cooldown and partner reaction need play. |
| Charged dap and timing tiers | Review only | G input, charge/release packets, cooldown and tier branches wired; no end-to-end timed dap executed. |
| Perfect/legendary dap | Review only | Special-hit/QTE/levitation branches exist; no complete success/failure sequence executed. |
| Perfect dap combo chain | Review only | G/H dispatch, chain stages and tick paths exist; the dedicated chain engine was not exercised end-to-end. |
| Face-to-face dap and looping | Review only | Right-click confirmation, facing-session and loop-hold paths exist; partner alignment and termination unverified. |
| Dap hold and group dap | Review only | Shared high-five/dap detection, J holds and group-join receiver wired; timing/group completion needs play. |
| Fire dap and J combo | Review only | Charge thresholds and J dispatch wired; explosion, timing, partner freeze and recovery need play. |
| Separate DivineFlamCombo implementation | Not wired | Its client registration is not called by TestCoopClient; no external start caller was found. Do not count this dormant implementation as a working additional move. |
| Separate FireSlapHandler implementation | Not wired | No external call site found. The active SlapHandler path is listed separately. |
| Heaven dap | Review only | Start/end, volume and impact payloads wired; whiteout, audio restoration and interruptions unverified. |
| Shared QTE engine | Server pass for one stage | Correct paired button requires both players and invokes success; timeout invokes failure and removes sessions. Multistage/HUD not verified. |
| Fusion window and cancellation | Partial server pass | Window includes both players; cleanup removes partner session. Walk/QTE/fused transformation not executed. |
| Unfuse | Review only | Defuse/fused-pair paths exist; visibility, health/effects and disconnect restoration need play. |
| Meteor strike | Partial server pass; no-grief fail | Grant-to-both and ability cleanup pass. Targeting, countdown and impact not executed; impact lacks no-grief protection. |
| High five | Partial server pass | Actual hand-raise request and cleanup pass. Partner contact, tier, timeout and sound unverified. |
| High-five combo / beam / aura | Review only | H-combo dispatch and delayed effects wired; no complete paired combo executed. |
| High-five sike | Review only | F/sike request, fake-out and movement modifiers exist; recovery and disconnect must be tested. |
| Hug with F / healing | Fail / review only | Post-high-five hug path exists, but start animation name mismatches; enable/healing settings unused. |
| High-five QTE hug | Review only | G dispatch and entry/inner-QTE state machine wired; synchronized timing and recovery not executed. |
| Huddle | Review only | F hold, joining, G/H QTE dispatch and stage animations wired; multi-participant success/failure need play. |
| Kick and drop kick | Review only | Input charge/release, server damage and HUD wired; target selection, damage and cooldown unverified. |
| Slap, camera flick and screen close | Review only | Release detection and client camera/screen handlers wired; impact delay and direction need play. |
| Clap and synchronized clap | Review only | V sends clap when not holding a player; receiver/tier/sync effects wired. Empty ClapClientHandler is not evidence of an unwired feature. |
| Falling dap and squash | Review only | Falling states, impact, item drops and squash animation wired; damage/drops/recovery need play. Squash configuration unused. |
| Sit and assisted stand-up | Review only; configuration risk | Command, F hold and pickup sequence exist; maintenance depends on enableDap. |
| Mahito potion/effect/curse | Partial server pass; fail | Curse transfer passes with default setting and fails the disabled-setting expectation. Potion icon invalid; crafting/drinking/death unverified. |
| First-person player animations | Review only | PAL controller factory and mode changes wired; camera/arm clipping and restoration not visually verified; enable switch unused. |
| Third-person poses and grabbed orientation | Review only | Avatar render-state snapshot and model/rotation mixins present; actual renderer output needs two clients. |
| Impact frames, whiteout and overlays | Review only | HUD layers and impact render mixin present; alternating silhouettes and fade/volume recovery not visually verified. |
| Sounds and subtitles | Fail / partial static pass | Bundled sound references checked; dap_hit.ogg absent and five subtitle keys missing. No auditory playthrough. |
| Configuration / no-grief | Fail | 79 unused fields, two ignored switches reproduced, destructive ability paths lack no-grief checks. |
| Disconnect, death, dimension change, reconnect | Review only | Existing disconnect cleanup audited; full interrupted-session lifecycle not exercised. |
| Network serialization | Server pass | 88 registered gameplay payload records round-trip. This does not verify real connections, authorization or observer delivery. |
| Debug commands | Review only | `/debugqte` and `/sit` registered; solo debug command not exercised as a connected player. |

## Reproduction

Use Java 25 in `JAVA_HOME`:

```sh
./gradlew build
node scripts/audit-features.mjs
./gradlew runGameTestServer
```

The expanded test task intentionally exits nonzero until the three reproduced defects are fixed.
Do not turn those tests into passes by changing their expected behavior to accept the bugs.
The packet test checks one representative valid value per record; malformed values, packet
flooding, cross-feature interruption, lag and packet loss are not covered.

For remaining end-to-end checks, use two real clients (three or more for huddles/groups),
an isolated disposable world, and both default and disabled-feature configurations. For each
move check initiator, partner and observer views, cancel/success/failure, landing, death,
disconnect/reconnect and dimension travel. Never test destructive moves near valuable builds:
the current no-grief setting is incomplete.
