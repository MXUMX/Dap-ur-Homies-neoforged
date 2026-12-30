# Full Port Verification Matrix

Updated 2026-12-30 UTC. This replaces neither the historical baseline audit nor hands-on testing.
The full official 3.1.1 source/assets are active. A feature appearing below is not automatically
certified: the evidence column states exactly which behavior was exercised.

Targets are NeoForge and Fabric on 26.1.2, 26.2 and 26.3. "All six" means exactly these
combinations, not other Minecraft releases. Upstream references are the pinned official
NeoForge 1.21.1 and modern Fabric 1.21.11 baselines in
[the source comparison](UPSTREAM_COMPARISON.md#source-and-binary-evidence); named handlers
refer to their classes/methods in those retained releases. The shared port sources preserve
those handler names. Local artifact reports pin the actual builds and test evidence.

Implementation and test status are distinct: **ported** means source is present and wired;
**passed** applies only to the stated flow, targets and artifacts; **failed** retains the
observed failure and any later correction; **untested** is not a pass; **blocked** requires
an explicit obstacle and next step. "Inventory" is untested gameplay, not parity evidence.
Inherited evidence is labelled and is not a fresh execution against a changed artifact.

Completion requires all six builds and defined smoke/feature checks to pass, parity for
reachable upstream behavior, and no known release blocker. Completing only the core queue
does not complete the port. Dormant upstream code is not an active feature to invent, and
remaining untested paths/non-blocking issues must be disclosed rather than described as perfect.

**Base feature completion is still open, not just edge-case certification.** Legendary
variations, remaining pact outcomes, rally flows and other inventory-only modes still need
normal-use completion and verification. Vanilla spear use-item coverage and the default T/chat conflict remain
normal-input gaps too. Modern spear and Sike flows pass within the fixture scopes below.
Other inventory-only modes below must not be treated as completed gameplay.

The remaining normal-use queue includes hand-spin Strength/monke branches, full Spin Yeet
throw/impact, dap-run/flair movement, earned meteor targeting/countdown, Rally revival,
flair-barrier combat and black-hood/cuff interactions. These systems have source present;
"open" means their complete ordinary multiplayer flow has not yet been established, not
that every listed system is absent. Optional integrations and unusual overlaps are separate
from this main-feature queue.

The latest earned Duo Pose checkpoint passes native G window earning, mutual F entry,
sustained idle, synchronized and one-sided release, original-clock ending and paired
healthy PAL/first-person/freeze/input recovery on all six targets. Both official
`DuoPoseHandler` implementations use the preserved window/hold/entry/grace/end clocks.
Production JARs are byte-identical to the preceding legendary checkpoint; server evidence
is inherited. Prepared Survival/no-grief/terrain and programmatic key inputs are explicit.
Four failed setup controls remain retained, including one traced 504ms release arriving
beyond the original 500ms pairing deadline; older untraced misses are not attributed to it.
Frozen initial passing inputs and later server-fenced/stable-client fixtures are distinct.
Exact artifacts, twelve passing workflows and limits: local `duo-core-matrix.json` and
[the checkpoint](FULL_PORT_PROGRESS.md#core-duo-pose-checkpoint).

The latest ordinary legendary checkpoint passes actual W/sprint/G charge, qualifying native
speed-history entry, the original both-charging fatal outcome and instance-replacing vanilla
respawn on all six targets. Prepared Survival/SpeedX/totem/no-grief/input fixtures are explicit.
The preceding JAR leaves first-person mode active after empty PAL and successful respawn;
local DAP_HIT expiry now stops that mode at the unchanged34-tick boundary. Both clients recover
normal input, animation and20 health. Only the client animation class/nested debug metadata
changes; headless server evidence is inherited. This does not certify other legendary/Heaven
or destructive branches. Strict local `dist/3.1.1-port.2/legendary-core-matrix.json`.

The preceding pact checkpoint passes native G/mutual-interaction entry, original hold/seal and
release clocks, paired messages/PAL/first-person/input recovery, real command-based status,
confirmation and manual betrayal, rejected repeated declaration and exact saved bond deltas
on all six targets. The existing mislabelled MP3 friendship asset is converted to Vorbis;
both native decoders now load it during seal/confirmation. Only that audio entry changes in
each production JAR; previous server profiles are inherited. No clock, pact state or counter
is seeded. The default 30-minute kept outcome, partner-kill betrayal, reload/reconnect and
individual reputation attribution remain open. Fixtures/limits and retained native failure
are in FULL_PORT_PROGRESS.md; strict local `dist/3.1.1-port.2/pact-core-matrix.json`.

The preceding Bros shield checkpoint passes projectile exhaustion/shatter, actual 18-point
magic damage to each Survival player, native push/walking return, early partial-strength
rejoin, real 45-second apart regeneration, full-strength reformation, resumed six-block Rush
and final paired PAL/first-person/input recovery on all six builds. Both players naturally
go from 20 to two health at shatter, then to four through ordinary Bros healing; no health,
position, motion, shield, session, memory or action clock is seeded after setup. Read-only
memory observers verify the original fraction/timestamp formula and native expiry. All
six production JARs match the preceding checkpoint byte-for-byte. Server profiles remain
inherited, not fresh complete headless runs. Fixtures/limits and other damage routes are
explicit in FULL_PORT_PROGRESS.md; strict local `dist/3.1.1-port.2/bros-shield-core-matrix.json`.

The preceding earned Todo checkpoint passes on all six packaged builds: native perfect G earns
the prerequisite effect, then R pickup/full mouse charge/throw and a real airborne-partner V
ray/swap enter the slide. Actual picked-target gameMode attack produces one delayed native
30-point kick request, original camera timing and rewards to both players. Both clients
recover PAL/first-person/camera/input/step state at 20 health/eight absorption. No player
position/motion/health/effect/statistic/action clock or slide state is seeded after earning.
Four archives match the preceding checkpoint exactly; Fabric 26.1.2/26.3 only lose a stale,
unreferenced legacy class, with every active entry unchanged and no incoming jdeps reference.
One pre-Black-Flash Fabric 26.1.2 entry miss remains unattributed despite an unchanged passing
retry. Explicit Survival/no-grief/terrain/roll/NPC/programmatic-input fixtures and limits are
in FULL_PORT_PROGRESS.md. Existing server profiles are inherited, not a new complete six-target
headless suite. Strict local evidence: `dist/3.1.1-port.2/todo-core-matrix.json`.

The preceding Bros checkpoint passes natural G/H entry, shared four-direction movement/sprint/
native mouse turning, actual Rush/Pulse damage, shield recharge/health costs, Bunker drain/
shove/mitigation, ordinary mob damage sharing, world-ticked arrow interception and Shift exit
on all six packaged JARs. Both end roles now start their original ten-tick clock, matching
modern official Fabric, and clear first-person state on expiry. The stop-only intermediate
failure is retained. Both clients finish at 18.54 health with native movement recovery; all
28 recharge ticks and ten/eleven-tick end observations are retained. Prepared Survival,
no-grief, goal-free physics-enabled NPC and synthetic key/mouse-accumulator inputs are fixtures.
Existing 425-case/178-codec/disabled/eight-QTE headless evidence remains inherited, not relabelled
as fresh. The newer shield checkpoint above separately covers the normal exhaustion/reformation
and memory route; other damage routes, physical/AI/acoustic/pixel checks and broader lifecycle/
overlap remain open. Strict local evidence: `dist/3.1.1-port.2/bros-core-matrix.json`.

The preceding Black Flash checkpoint passes two native workflows on all six then-new packaged JARs:
earned perfect-dap entry through G, all four re-dap links/rewards/stat writes, and unanswered
first-window expiry. The original 34-tick clip ended without clearing first-person mode;
the one-branch local cleanup fixes that native preceding-JAR failure. Both clients observe
ordered bursts/windows, per-link PAL/frozen-input samples and natural animation/first-person/
freeze/silence/input recovery. Prepared Survival actors, health/food/terrain and deterministic
test-only roll selection are explicit. No rewards, stats or action clocks are seeded.
Existing 425-case/178-codec/disabled/eight-QTE server evidence is inherited from the preceding
Mahito checkpoint with unchanged server logic, not described as fresh headless runs for
these JARs. Physical/acoustic/pixel checks, full leaderboard/reload and earned Todo slide/kick
are not certified. Strict local evidence: `dist/3.1.1-port.2/black-flash-core-matrix.json`.

The preceding Mahito checkpoint passes native potion/G curse transfer, full-duration PAL/marker
sampling, named native sound decoding, lethal magic damage, death cleanup and actual instance-
replacing respawn on all six packaged JARs. Milk-before-dap removal keeps both players healthy
and uncursed beyond the kill deadline. Three native negatives isolate the death-iterator crash,
MP3-disguised-as-Ogg decoder failure and premature facing-dap animation reset. Every target
passes 425 installed-server cases/178 codecs, disabled startup and eight separate QTE cases.
Survival/food/terrain/respawn/input fixtures and all audit corrections are explicit, including
later test-only random Black Flash exclusion with unchanged production probabilities/default
dap clocks. This is not acoustic, physical-input, shift-crafting or every-tier certification.
Strict local evidence: `dist/3.1.1-port.2/mahito-core-matrix.json`. Friendship-pact audio still
had a separate mislabeled MP3 asset, now corrected and natively decoded in the later pact checkpoint.

The preceding Sike checkpoint passes four native workflows on all six then-new packaged JARs: normal G
follow-up, unanswered timeout, mutual fake-out and fresh-use handshake arm/disarm control.
Pre-held use no longer accidentally arms handshake after H, and old stun/animation retirement
cannot clear a newer follow-up freeze. Paired PAL/prompt/flicker, sustained frozen input,
native damage/launch, health/landing and control recovery pass with unarmored Survival actors.
Every exact target also passes 419 server cases/178 codecs, disabled startup and eight separate
QTE cases. Food/terrain/programmatic-input fixtures and the three retained negatives are
explicit in FULL_PORT_PROGRESS.md. This is not a new paired-handshake, lifecycle, physical
input or pixel/audio certification. Strict local evidence: `dist/3.1.1-port.2/sike-core-matrix.json`.

The preceding modern-spear checkpoint passes on all six then-new packaged JARs, with fresh 415-case/
178-codec/disabled/eight-independent-QTE server suites. Native grab/charge/throw, held trident,
paired flying/render snapshots, acknowledged steering, speed-scaled ordinary/missile primary
damage and release/landing/control recovery pass. Spent missiles no longer fall through into
ordinary strikes. Creative actors, level launch/guided camera, 100-health helmeted NPC and
programmatic input are explicit fixtures. The detailed checkpoint retains failed controls,
audit corrections, unattributed misses and limits, including an uncertified passive ride-
history source concern. Strict local evidence: `dist/3.1.1-port.2/spear-core-matrix.json`.

The preceding focused air-control checkpoint passes on all six then-new packaged JARs, with fresh
403-case/176-codec/disabled/independent-QTE server suites. Native R/interaction/full mouse
charge/throw leads into four-direction bound steering, one final neutral packet and measured
zero added steering acceleration before landing. Elytra/Space keeps its original native
impulse, one-shot/repeat control and supported landing/PAL/first-person/input recovery.
Only GrabInputHandler changes in shipped archives; elytra gameplay is unchanged. Non-flying
Creative/input/terrain/camera fixtures and revised audit input/range/recovery contracts are
explicit in FULL_PORT_PROGRESS.md. First Fabric 26.3 slap-server and pre-boost flight-observation
misses remain unattributed despite unchanged passing retries. Strict local evidence:
`dist/3.1.1-port.2/air-controls-core-matrix.json`.

The preceding focused human-shield combat checkpoint passes on all six unchanged sit-checkpoint
JARs: native R/partner interaction/LMB entry, paired shield PAL/first-person playback through
a triggered native zombie hit and real moving-arrow collision, four-damage carrier-to-shield
redirection, LMB exit, unprotected carrier-hit control and R-drop/input recovery. Survival
health is checked separately on both clients. Prepared NPC/projectile fixtures and the existing
test-only local storage query are explicit, not combat-AI/physical-input certification. Local
`dist/3.1.1-port.2/shield-combat-core-matrix.json` inherits the identical-artifact 403-case server
checkpoint; it does not claim a new server-suite run or new production fix.

The preceding focused sit-assist checkpoint passes 403 installed-server cases and normal/range
native two-client Survival workflows on all six builds. `/sit`, registered F hold/release,
paired sit/reach/pickup/stand-up PAL, role-specific freezes/first-person state, default-clock
lift completion, command re-entry/toggle and original-height/full-health recovery pass.
Scripted fall debt is cleared at owned position boundaries, without immunity or health
restores; ordinary standing fall debt/damage remains a server control. Strict local evidence:
`dist/3.1.1-port.2/sit-core-matrix.json`. Physical F/offhand dispatch, interruption/lifecycle
and acoustic/pixel inspection remain open. The observer-order and loader-startup negatives
are retained separately from the preceding-JAR native fall-damage reproduction.

The preceding focused Heaven checkpoint passes 399 installed-server cases and two native
two-client Survival workflows on all six builds. Actual moving G charge, normal Heaven
readiness/speed gates, ascent/paired PAL, safe return, temporary-flight removal, full overlay
retirement and original nonzero/muted sound settings pass. Both players remain at 20 health
through the twenty-second recovery check. Granted Speed and prepared no-grief terrain are
fixtures; destructive terrain, cancellation and broader certification remain open. Strict
local evidence: `dist/3.1.1-port.2/heaven-core-matrix.json`.

The preceding focused dap-combo checkpoint passes 395 installed-server cases and three native
two-client workflows on all six builds: complete G-first and H-first chains, three rapid
presses, finale/recovery, and unanswered timeout. Client and server flair priority no longer
consume the active combo's G prompt. New configs enable chains, as requested; explicit
existing false values are retained. Strict local evidence: `dist/3.1.1-port.2/dap-combo-core-matrix.json`.
Creative prepared actors, selected button RNG and simulated keys are not full gameplay certification.

The preceding focused fall-dap/squash checkpoint passes 389 installed-server cases and native hit/miss
two-client workflows on all six local development builds. It adds swept descent contact detection;
eight two-tick fixtures distinguish missed crossings from endpoint/range/ascent/history controls.
Natural G charge, fall readiness, victim damage/drops/effects, full 25-second squash expiry and
both-client PAL/first-person/input recovery pass. The attacker is non-flying Creative and the
victim Survival; this is not Survival-attacker fall-damage certification. Exact local evidence:
`dist/3.1.1-port.2/fall-dap-core-matrix.json`. The preceding Survival spin/pound checkpoint's
381 cases and three eight-phase workflows retain their original artifacts and scope. Neither
replaces the older complete 132-phase runtime checkpoint or certifies every other ability.

The six artifacts recorded at the earlier Survival spin/pound checkpoint also pass fresh
natural moving-fire and sustained-hug workflows,
including both-client animation/control recovery and the audit's corrected long-R control.
The local `dist/3.1.1-port.2/core-fire-hug-matrix.json` closes the older reports' four missing
live targets; it is not a new complete runtime/lifecycle or Survival damage/healing matrix.

The published beta handoff added seven registered held-item boundary cases, expanding its suite to 328.
The candidate introduced overly broad empty-hand checks; comparison with the retained legacy
JAR proves four regressions. The correction restores preconfirmation/non-fish swaps while
retaining fish-only exclusions. See `audit/dap-item-baselines.json`, `audit/dap-item-handoff.json`
and `RELEASE_NOTES_26X.md` for the final artifact scope. Earlier 321/132 and 300/132 reports
below are frozen checkpoints, not results regenerated against the new source.

Post-publication checks now complete the full rendered-client/132-phase matrix on all six
unchanged published beta JARs. A separate actual server-stop/different-save/reconnect probe
then reproduced strong-slap neck/deafness leakage on both published 26.2 loaders. The local
server-owned-status correction passes all six installed server suites and world-switch probes,
plus all six full-duration same-server reconnect/cure controls and a fresh six-target complete
rendered-client/132-phase matrix. The local frozen `world-switch-complete-matrix.json` records
those strong-only binaries. A later two-client huddle probe reproduced a singleton cancellation
server crash and then a Fabric native-shutdown timer failure. The modern upstream minimum-two
guard and finite daemon effect timers now pass cancellation, normal completion/reward,
client recovery and clean process exits on all six local candidates. Their fresh installed-server
328-test/175-codec, disabled and independent-QTE suites also pass on all six targets. The local
frozen `huddle-two-player-matrix.json` records these exact artifacts, not full group validation.
The preceding full matrix does not certify these changed huddle binaries. An intermittent
NeoForge 26.1.2 hand-spin failure remains unclassified despite passing unchanged-binary controls.
See FULL_PORT_PROGRESS.md; these local fixes are not in the uploaded beta or frozen manifest.

The additional handshake/slap-bury systems from the official Fabric 1.21.11 variant are now
integrated. Its active Black Flash chrome/grade shader calculations and parameters match our
migrated resources; unused staged assets are not advertised as active features. See
UPSTREAM_COMPARISON.md and the per-checkpoint evidence before assuming complete parity.

The preceding ordinary-slap follow-up passes a six-target full packaged checkpoint: 300 server tests,
including 26 ordinary-slap core and seven boundary cases, and 132 two-client phases.
The strict evidence is [audit/ordinary-slap-current-matrix.json](audit/ordinary-slap-current-matrix.json).
Earlier 267-test reports retain their original scope. This is not full gameplay-parity certification.
The subsequent held-fish/configuration fix passes 321 development-server cases on all six
targets, plus focused actual two-client COD input with daps disabled at startup. The changed
mod JARs do not yet have a new six-target full 132-phase/reconnect matrix; the earlier complete checkpoint
and test-only QTE acknowledgement evidence below apply to their recorded older artifacts.
Both 26.2 loaders also pass all four raw fish through actual bound-G input with daps enabled.
`audit/slap-input-progress.json` records all fourteen focused two-client runs, six exact
development server XML suites, the old-JAR negatives and production change scope.
`audit/slap-input-packaged-progress.json` adds current full 132-phase/client and packaged
321-test/disabled/independent-QTE results for both 26.2 loaders only. Its component runs do
not establish the other four packaged targets or fresh separate reconnect scenarios.
The test-only aerial completion follow-up observes real impact/release instead of assuming
the look timer starts at attack entry, retains the three-second minimum and rejects an
intentional roughly 2ms release. The unrelated flair-handoff failure from that negative
control is retained without a cause/fix claim. See `audit/aerial-slap-epoch-verification.json`.

## Evidence Levels

- Server: the latest sit-assist checkpoint's 402 mod cases plus one built-in case run in native Minecraft GameTestServers
  on both loaders and all three versions. Watched charged-dap/generic-pose/shared-QTE/ordinary-timeline
  and flair-window/clean-tier/facing-perfect/non-facing-perfect fixtures capture outbound custom packets; ordinary/clean/facing cases also capture vanilla sound
  packets. Other fixture connections discard transport. Fixture players are not socket clients.
- Network: two independent Minecraft JVMs, one integrated host and one TCP loopback guest.
  Checks read each client's native passenger links, mod state and relevant animation/control state.
  Domain packets and programmatic bound-key state drive interactions; this does not test physical
  keyboard events or add-on compatibility. Charge/release clocks are controlled for the tier-1/clean/facing sequences; facing Black Flash chances are controlled too.
- GPU: an integrated Minecraft scene renders actual pipelines and captures engine screenshots.
- Inventory: static source/resource inventory, compilation and PAL parsing only.

All interaction code is shared across the six loader/version profiles. Native API/render
adapters are versioned and loader-specific. Both loaders ran the earlier expanded 321-test headless
development suite with exact enabled XML case sets; sit-assist ran 403 packaged cases, and
the later Mahito checkpoint ran 425. Later unchanged-server/client-or-audio-only checkpoints
explicitly inherit that server evidence rather than claiming a new full-suite execution.
The preceding packaged checkpoint also
passes disabled server profiles with exact XML case sets,
using installable mod/PAL jars and no loose main or Maven PAL classes. The disabled protocol
check is separate from the full suite: it runs one codec/Sit/charge-rejection case with 15 feature gates off.
Per-version execution results are recorded in [FULL_PORT_PROGRESS.md](FULL_PORT_PROGRESS.md).
The preceding six-profile full runtime checkpoint is [audit/ordinary-slap-current-matrix.json](audit/ordinary-slap-current-matrix.json),
including the 132-phase socket scenario, ordered burial-packet fences in the rendered client,
eight-case independent-QTE startup profiles and actual menu-disconnect recovery. Each target
also passes a separate 15-phase socket probe: natural strong-slap entry, real guest reconnect,
unchanged original three-minute expiry and native enchanted-apple cure of a separately seeded
second status. The old-connection callback is deliberately injected after a real reconnect,
not a captured naturally delayed callback. These are two scenarios, not one 147-phase run.
An initial separate Fabric 26.2 probe failed at a natural strong QTE input. Its diagnostic
rerun passed unchanged gameplay/windows. A later controlled NeoForge reproduction proves a
false audit rejection: native input advances the server, then the next window clears the flag
before the audit samples it. The test-only fix retains acceptance for that exact window.
All six unchanged installable mods pass separate focused 13-phase workflows with a 350ms
post-acceptance stall; both 26.2 loaders also pass no-trace/no-delay controls, and a 500ms
pre-input delay still fails on a genuine native missed window. The strict follow-up is
`audit/strong-qte-ack-verification.json`, not a new full 132-phase/reconnect matrix.
The original uninstrumented Fabric failure is consistent with, not directly attributed to,
this proven audit path (`audit/ordinary-slap-rejoin-qte-red.json`). The 26.1.2/26.3 rendered scenes
also wait for native Spin Yeet/fusion delivery fences before their original state assertions;
the earlier passing 26.2 scenes used fixed ticks. A three-image visual spot-check, not a
full visual audit, is retained in `audit/ordinary-slap-visual-spot-check.json`.
Earlier reports retain their original counts and limits.
The current report retains authoritative artifacts/XML/logs in `.audit-cache/`. Older temporary
diagnostics are explicitly listed as unavailable where applicable; full historical collector
replay is not claimed. The recreated official source comparison has separate provenance.
The normal-facing follow-up adds fourteen core and nine boundary cases on all six packaged
targets, with phases 93-103 observing real vanilla mutual confirmation, hold/release and
partner cancellation. Its earlier partial report remains historical. This does not certify
every pact/sealing path, physical input or actual lifecycle travel.
An earlier Fabric 26.1.2 H-key QTE timed out. The diagnostic rerun passed with unchanged clocks
and key-pulse behavior, but the cause remains unconfirmed and is not claimed fixed.

## Gameplay

| Feature | Exercised Evidence | Still To Exercise |
| --- | --- | --- |
| Grab ready / player mounting | Earlier all-six twenty-phase checkpoint: actual bound R/native partner interaction, real passenger/carry links and carrier PAL/first-person state, with no mount seeding (`dist/3.1.1-port.2/grab-push-input-matrix.json`). Latest spin/pound flows repeat native mounting on all six and add a late-ready visual relay guard after holding/drop; a controlled real-message negative and 374 server cases per build cover the correction | Physical key/crosshair acquisition, exact distance/item boundaries and third observers; the first untraced Fabric grab-animation mismatch remains unclassified |
| Manual dismount | Network vanilla shift-input packet; both clients clear passenger links, maps and poses | Third observer, lag and packet loss |
| Drop / escape | All six current candidates: real registered R drop and bound-Shift escape clear both clients' passenger links, maps, poses, PAL/first-person state and restore movement before natural re-entry | Arbitrary cross-feature overlap, lag and packet loss |
| Charged throw | All six current candidates: default-clock full right-mouse-poll charge/relay, real release, both-client throw PAL, actual flight and natural landing/control recovery. Accepted throw acknowledgement and network timer/trigger/first-person retirement fixed; new actual-payload regression passes within 348 installed tests. Existing velocity/configuration/power-bound fixtures retained | Physical mouse/HUD pixel inspection, survival hunger/damage, alternate powers/aims, steering, elytra, hazards and interruption/lifecycle variants |
| Air steering / elytra boost | All six: native R/interaction/full charged throw, actual W/A/S/D payloads and measured .025 steering acceleration, final neutral send and four zero-added-acceleration samples before throw retirement; actual elytra/Space glide start then original impulse, paired glide/repeat-Space proof, one request/boost, supported own-actor landing/PAL/first-person/input and server-map recovery. Only missing neutral-send behavior is changed; same-JAR controls resolve test input/range/recovery fixture problems. Fresh 403-case suites and local `air-controls-core-matrix.json`; two first-run Fabric 26.3 misses retained/unattributed despite passing unchanged retries | Survival damage/balance, diagonal steering, exact boost-window boundary, physical input, pixel/audio, third observers and lifecycle/overlaps |
| Carrying slowdown | Login/cleanup modifier tests | Movement-speed balance |
| Human shield | Earlier native entry/return/throw checkpoint fixes stale passenger PAL/first-person state. New all-six unarmored Survival workflow verifies native R/interaction/LMB shield, paired hold_shield/shield PAL through actual four-damage zombie-attack and world-ticked arrow redirection (carrier20/shield16 then20/12), local health transport, natural-cooldown exit, ordinary unprotected carrier hit (16/12), R drop/maps/mount/stand/PAL/first-person/input recovery. No new production change; exact preceding sit JARs and their 403-case server evidence retained in `shield-combat-core-matrix.json`. Prepared no-AI mob with triggered native attack, directed arrow/weapon stacks and test-only local-space query are fixtures | Other damage types/armor/source direction, chained shields, shield death/lifecycle, automatic combat AI, physical input and acoustic/pixel inspection |
| Thrown-player spin / helicopter pickup | All six: creative checkpoint followed by fresh unarmored Survival R/native interaction/default mouse-charge throw, bound Shift glide with measured falling-speed cap, release/landing recovery, native pickup and upward launch with both clients observing the passenger link; rider remains mounted through the shared dive. Ordinary spin release retains real vanilla fall damage; SpinHandler physics unchanged | Other Survival loadouts/balance, lateral approaches, repeated entry, rider escape, water/fire/elytra combinations, other interruptions, physical input and acoustic/pixel output |
| Ground pound / mega pound | All six: actual Shift normal dive and helicopter-release mega dive, native nearby-animal damage/impulse and no-grief floor check, both-client dive/landing PAL (at least four landing ticks), ground/pose/first-person/input recovery. Survival follow-up adds user-approved rider-only direct/blast/impulse protection and active-diver/mounted-rider FALL guard; immediate impact health 20/20, no seeded immunity/absorption, later unrelated damage and detached/finished fall controls. All six final arena runs finish normal/mega at 20/20; earlier detached-rider native fall loss remains separate. Strict local `spin-survival-core-matrix.json`: 381 server cases/176 codecs per build | Other Survival loadouts/balance, default terrain-destructive configuration, water/fire/elytra combinations, misses, repeated entry, lifecycle/ability overlaps and physical/acoustic/pixel validation |
| Push / ready push | All six current candidates: actual R/Shift/right-mouse-poll default arming, native partner interaction, medium boost with actual flight/landing, both-client PAL, server launch/immunity record, Shift disarm and final R/PAL/first-person/movement recovery. No launch motion or action clocks seeded | Low/high/carried boosts, ceiling cap, repeat/cooldown/immunity boundaries, damage and interruptions; old non-ready handler is dormant upstream and here |
| Fall catch | All six: actual R readiness, W walk off a ledge, native fall/damage hook, health stays 20 versus 11 in unready control; both-client catcher PAL, at least four playback ticks, first-person/state recovery and no miss cooldown. Fixed reset/playback packet order and missing completion; 365 server cases/176 codecs per target | Other heights/range misses, repeated entry, lifecycle/ability overlaps, physical input and acoustic/pixel output |
| Mario jump | All six: vanilla W/Space head bounce, two entries without clearing cooldown, actual rise/landing, jumper/partner PAL roles and recovery; two out-of-range inputs produce no requests or launches. Fixed loss of accepted horizontal momentum; 365 server cases/176 codecs per target | Other directions, sprint, throws/mounts/ability overlaps, fall-damage balance, physical input, lifecycle and acoustic/pixel output |
| Charged dap tiers | 22 input/matching cases; ordinary tier 0-2 delayed impact-sound/reset completion, cleanup and re-entry checks; shared positioning validity/identity/re-entry/timeout cases. Socket clients exercise bound G, unrelated results, pending cleanup/rejection, tier-1 PAL/first-person/movement recovery, and seeded ordinary-entry interruption preserving a replacement visual past the old reset | Default charge-window timing, complete tier 0/2 visual branches and higher-tier effects, exact audio/knockback/damage, broader interruption, physical input and real third observers |
| Clean mid-tier dap | 17 server cases: native sound/shake/freeze completion, positioning/fallback controls, cleanup/reentry/handoffs, invalid participants and preservation of newer freezes/flair. Two clients complete actual bound-G clean entry with controlled clocks, verify PAL playback and native movement/first-person recovery, then cancel a seeded clean entry and retain replacement visuals beyond the old deadline | Default charge/release timing, all particles/audio/damage/knockback, actual lifecycle travel, physical keys and real shield-mechanic interruption |
| Facing perfect dap | All six packaged profiles: 21 server cases, including real-time impact/completion, facing gate, target-distance clamp, coincident actors, cleanup/reentry/handoffs, invalid participants, new mounts/animations/freezes and charge rejection. Socket phases 63-72 observe bound-G entry, both PAL roles, native impact timestamp, rejected charge reentry and movement/first-person recovery, then seeded cancellation/replacement retained past 4083ms | Default charge/release timing and Black Flash rolls, actual lifecycle travel/reconnect, every aura/overlay frame, full auditory balance, physical keys and real shield ability interruption |
| Ready pose / charge boundary | All six packaged profiles: 13 server cases cover push-ready handoff/completion, original grab/catch-ready rejection, active-push exclusion, rejected item/cooldown preserving armed readiness, late poses, stale sender instances, arming cleanup and preservation of immunity/jump/cooldown history. Socket phases 73-82 verify bound-G push-ready handoff, actual PAL/first-person recovery, late-pose rejection and bound R/G grab-ready rejection/recovery | Default push-arm hold/input, full push-launch physics, catch execution, high-five readiness overlaps, actual reconnect/travel and physical key input |
| Non-facing perfect dap | All six packaged targets: 14 core cases (11 packaged-baseline failures plus three controls), five timing/release/turn boundary cases within 267 tests, and socket phases 83-92. Bound G, native impact, both PAL/first-person tracks, recovery and seeded interruption/replacement retention checked. Configuration-mutating QTE tests now use separate native environment batches after a traced interference reproduction | Default charge/release clocks and Black Flash rolls, airborne/underwater/shockwave physics, delayed positioning, real lifecycle travel, third observers and physical input; the first untraced re-entry failure is not directly attributed |
| Legendary / old extender | All six: real W/sprint/G movement/charge and retained native speed history select ordinary tier4; original both-charging fatal outcome defeats prepared offhand totems, then vanilla respawn replaces both player instances and recovers PAL/first-person/freeze/charge/input at20 health. Existing34-tick DAP_HIT expiry now stops local first-person mode; prior-JAR native failure retained. Explicit Survival/SpeedX/no-grief/terrain/input fixtures; only client animation code changes. Historical no-grief and extender ownership controls retained | Other legendary/Heaven branches, destructive damage/terrain, interruptions and physical/acoustic/pixel certification remain separate. No direct calls to the old private extender starter found in either inspected official source; it is not advertised as a reachable new QTE feature |
| Dap combo chain | All six: actual stationary held-G full charge and staggered releases on default clocks enter ordinary tier-3 chain; G-first/H-first button RNG controls, actual bound G/H single/three-press prompts, both-client extend/rapid/finale PAL, movement/first-person locks and full recovery; unanswered timeout. Native negative sends flair instead of QTE, client-only correction exposes server flair consumption, and two registered-router negatives isolate that server priority. New-config default enabled by user choice; explicit existing false preserved. Strict local `dap-combo-core-matrix.json`: 395 server cases/176 codecs per build. Input preflight requires 20 steady charged ticks; a separate traced 877ms-late simulated release is not a reason to widen gameplay windows | Survival balance, wrong/one-sided inputs, actual repeat/lifecycle/overlap and physical/acoustic/pixel output. Initial untraced entry miss and early-loader startup timeout remain unclassified. This does not certify the separate otherwise uncalled PerfectDapComboHandler entry |
| Normal-facing / looping dap | All six packaged targets: fourteen core cases (ten failures/four controls against the prior JAR), plus nine boundaries within 267 tests. A single coincident-player failure was reproduced separately and fixed. Full socket flows observe real vanilla mutual confirmation, held-G loop/ending playback, PAL/first-person/movement recovery and interrupted partner cleanup preserving replacement visuals | Raw physical input, default charge timing, long pact/sealing playthroughs, real reconnect/travel, third observers, optional add-ons and broader concurrency |
| Dap hold / group dap | Seeded interrupted three-player cleanup; source reachability check finds no external starter caller and an unregistered UNKNOWN hold binding, matching both inspected official builds | Legacy mode is dormant, not an active port-only omission; restoring a normal entry/control flow would be an extension. Native group completion remains unverified |
| Fire dap / G follow-up | Missing modern client registration and accepted-movement fixes retain their older 26.2 negatives/345-case checkpoint. All six current Survival-checkpoint artifacts now pass actual walking/held-G charge on default clocks, natural tier-5 release, timed G follow-up, both PAL roles and first-person/movement recovery with zero actor tracking losses. Strict local `dist/3.1.1-port.2/core-fire-hug-matrix.json` verifies unchanged 381-case/176-codec producers. Terrain-only movement sampling is deferred to the existing grounded preflight, not removed from gameplay checks | Survival damage/knockback balance, cancellation/timeout/overlap, mounted fire/Heaven, general mid-animation tracking replay, acoustic output and physical keys; earlier untraced misses remain unattributed |
| Heaven dap / crater | All six: native held-G/W buildup, actual five-second max-fire readiness and original speed gate, natural tier-5 Heaven entry, paired Y500 PAL/first-person/temporary Survival flight, original 11.5-second return, complete white-overlay phase sequence, original nonzero/muted master and music restoration and native movement recovery after twenty seconds, health 20/20. Granted Speed-8 ends at distance ten before settled walking contact; prepared no-grief runway, no action clocks/flight/session state seeded. Old-JAR native return inside floor causes later fall deaths; DONE remains active and volume becomes one. Actual-feet return anchor, retiring DONE and owned volume restoration correct them. Two old-JAR helper failures/two controls within 399 cases/176 codecs per build; strict local `heaven-core-matrix.json` | Default destructive crater and third-party damage/push, earned speed, creative-flight preferences, repeat/lifecycle/cancellation/overlap, natural disable-flag behavior and physical/acoustic/pixel output. Carved-floor fixture proves anchor arithmetic only; native tests use no-grief. The current natural entry's enableHeavenDap gating needs checking separately from command registration |
| Fusion / unfuse | Server window/pair cleanup; network client control delivery | Complete transformation/defuse; legacy entry is dormant upstream |
| Meteor strike (`MeteorStrikeHandler`) | Ported on all six; historical server grant/cleanup and actual no-grief impact controls | Normal earned targeting/countdown remains untested on all six; default destructive impact and audio also remain open |
| High five / normal / fast variants | All six current candidates: actual bound-H ordinary tier 0, mixed tier 1, paired sprint tier 2 and explosive tier 3 contacts, repeat ordinary entry, timed two-player H combo, both PAL clips and first-person/movement recovery with zero tracking losses. Accepted locomotion replaces impulse speed; three native-tick movement regressions fail on the old JAR. Passive trace reproduces a dedicated S2C animation echo overwriting fast PAL; receive-only playback fixes it and native callbacks are guarded against echoes. Each exact candidate passes 351 installed-server tests and 176 codecs. Frozen local matrix: `dist/3.1.1-port.2/highfive-motion-matrix.json` | Passing, ready-five, fake-outs, one-sided/missed combo, interruption/lifecycle, acoustic output and physical keys. Earlier uninstrumented sprint/combo misses remain unclassified; later traces/passes alone do not attribute them. Prepared creative arena; explosive fixture uses vanilla Speed amplifier 8 |
| Ready five | All six current candidates: actual R/H grounded contact and vanilla-jump airborne contact, impact callback, natural-cooldown repeat, both PAL clips, ready/final first-person and movement recovery. Early R cancellation at 100-199ms produces no later impact/movement or raised-hand lock. Pair-owned server cues replace detached threads; consumed H clears ordinary hand ownership. Fourteen direct pairing/config/handoff cases, with eleven old-JAR failures and a passing completion control among the original twelve. Each target passes 365 installed-server tests, 176 codecs and both startup profiles. Exact local matrix: `dist/3.1.1-port.2/readyfive-matrix.json` | Physical key dispatch, exact audiovisual output/air-arc balance, real lifecycle/observer and other ability overlaps. One measured out-of-window native attempt expires and retries without clock/state resets; an earlier uninstrumented repeat miss remains unclassified |
| High-five pass | Disabled switch, scheduled work and both players' slow cleanup | Full passing contact and camera interruption |
| High-five/dap combo | All declared client receivers installed | Full timed combo and cancellation |
| Directional handshake | Eight server cases: arming/expiry, all four combinations, input gates, clashes, watchdog, cleanup, reentry and invalid ordinal; packaged PAL/HUD scene; two-client bound-key/streak/cancellation flow | Banked follow-ups/perfect timing, physical input, third observers and repeated live interruption |
| Hype streak | Server stack and speed caps | Consecutive real high fives |
| Ready hug / healing | Earlier natural R/Shift watchdog desync is corrected by server healing pulses refreshing both existing client signals. All six current Survival-checkpoint artifacts pass native R/Shift entry, 6500ms paired PAL/regeneration-effect loop, Shift return to grab-ready and final R exit with first-person/movement recovery. Partner-specific refresh regression remains within 381 server cases/176 codecs and both startup profiles. Local `dist/3.1.1-port.2/core-fire-hug-matrix.json` also proves an audit-only R-release/Shift overlap with a controlled negative and the same corrected 240ms-R positive; default runs wait for actual R release. Grounded preflight still validates unlocked input before gameplay | Survival health restoration/damage, held-Shift/early cancellation, death/disconnect, watchdog fallback, stale packet overlap, repeated entry, physical keys and acoustic output; original untraced miss remains unattributed and no separate active QTE-hug entry is claimed |
| Huddle / free look | Server group/stand cleanup; seeded shared QTE/FAIL cleanup. Same-artifact Fabric 26.3 control/negative prove a singleton cancellation crash; a guard-only run exposes uncancelled timers at shutdown. Modern upstream minimum-two guard and one-shot timer fixes pass actual two-client entry/fill, cancellation, completion/break/two-level reward, client recovery, settled timers and clean native exits on all six exact candidate JARs. Fresh installed-server suites also pass; local raw evidence stays separate | New complete 132-phase/runtime/lifecycle matrix, three-to-ten players, free look, observers and physical Shift/tap/break input |
| Kick / drop kick | All six: native keyboard normal/short/full charge, 2/10 damage, knockback, both-client PAL, first-person/cooldown recovery; fixed stuck first-person state and single-player false miss | Default T/chat conflict (tests rebind K); misses, obstacles, armor, interruptions and acoustic/pixel feedback |
| Slap / strong slap | All six packaged targets pass 300 tests, retaining sixteen strong core cases (twelve old-JAR failures/four controls) and seventeen delayed/status boundaries. Server completion, interrupted fire/hit/reset, reentry, role exclusion, expiry/cure and loaded-connection resistance cooldown are exercised. Socket phases 108-120 complete actual /slap arming, bound G charge/release, all six green windows, native PAL charge/hit and first-person/role-movement recovery, neck/pitch/muted categories, real resistance damage and native golden-apple use restoring sound settings/look control. This workflow seeds no charge/QTE/charge-loop/hit clocks. Existing dap absorption is retained and included in damage accounting. Actual menu disconnect clears local effects/restores volumes; a separate packaged 15-phase run earns status, reconnects the guest, preserves the original full three-minute expiry and cures a seeded second status through native enchanted-apple use. A synthetic old-connection callback preserves the actual rejoined effect | Completed food consumption, acoustic output, physical input, remaining ordinary-slap variants, other lifecycle/observer/overlap paths, unresolved intermittent QTE input failure and optional add-ons |
| Ordinary slap follow-up | Preceding full packaged checkpoint: 26 core/seven boundary cases within 300 tests, plus phases 121-132. Owned delayed impacts/look release and front completion preserve newer interactions and recover PAL/first-person state. The changed held-fish input builds pass 321 development tests on all six targets, including 21 receiver/configuration cases with old-JAR fifteen-failure/six-control evidence. All six installable mods pass focused actual held-COD input with daps disabled at startup; both 26.2 loaders pass all four raw fish with daps enabled. Fourteen focused socket probes verify native inventory closure/camera/entity/flash and PAL/first-person/charge recovery. No native probe seeds the charge clock. Fish-only charges cannot pair into daps or build fire/Heaven readiness | Fresh complete six-target packaged/reconnect matrix for the changed input JARs, other fish native input on 26.1.2/26.3, broader configuration/ability overlaps, real lifecycle travel, exact effects/audio, airborne physics and observers |
| Aerial slap burial | Eight server cases: support blocks, drift/suffocation, jump gate, successful/canceled/creative mining, timeout, cleanup, invalid targets and disable; client push-out suppression/recovery; two-client aerial slap/jump/mining rescue | Full physical input, dimensions/respawn/reconnect, rapid repeated slaps and look-lock overlap |
| Sike / follow-up | All six: actual H with pre-held use, natural G prompt/follow-up, NOYA/flicker, more than 1700ms frozen-input observations across old stun retirement, native damage/launch and paired animation/first-person/health/landing/input recovery; unanswered timeout and active mutual fake-out. Fresh-use-after-H handshake arm/disarm remains reachable. Three native negatives isolate accidental handshake arming, false-freeze retirement and animation reset; four server ownership/ordinary-control/cancellation cases within 419 cases/178 codecs per exact target | Unarmored Survival/food/terrain/programmatic-input fixtures are explicit. Physical input, every follow-up frame, exact audiovisual effects, late prompts, repeat/lifecycle/overlap and complete paired-handshake follow-ups are not certified |
| Spear strike | All six: modern held-spear/trident/item-token and any-item rules, preserved saved tuning, actual grab/charge/throw, normal/missile flight, paired flying/render snapshots, client steering/server acknowledgement, native primary damage, spent-missile guard and release/landing/control recovery; 415 installed-server cases/178 codecs | Creative/input/camera/NPC fixtures are explicit; Survival balance, fire/nuke, jump-only missile entry, physical item-use dispatch, passive ride-history retention, chains and broader lifecycle/observer checks are not certified |
| Clap / synchronized clap / Todo swap | All six: actual bound V normal/medium/strong tiers, native delayed effects, synchronized two-player claps, live animal fear/movement, ray-selected grounded player swap and RMB two-target player/stand swap; both-client PAL/first-person recovery. Ported modern upstream busy guard, with an old-JAR failing grab-readiness control; 367 installed-server cases/176 codecs per target | This earlier clap workflow grants Todo as a prerequisite; the separate earned slide/kick checkpoint below now covers natural earning/airborne swap/attack. Target misses/obstructions, lifecycle combinations, physical input and acoustic/pixel output remain separate checks |
| Fall dap / squash | All six: actual held-G charge and W ledge walk-off, natural 20-block/750ms fall readiness, both PAL tracks, Survival victim's native 10-base-damage result including helmet mitigation, exact main/offhand/helmet drops, original status amplifiers and full 25-second expiry, attacker/victim state/first-person/input recovery; out-of-range miss restores normal charge before release. Creative non-flying attacker, prepared terrain/inventory. Eight two-tick cases prove the swept descent correction while preserving endpoint/circular range/ascent and retired-history controls; old JAR fails vertical/diagonal crossings only. Strict local `fall-dap-core-matrix.json`: 389 server cases/176 codecs per build. Natural positive runs hit within the original endpoint band; added crossing behavior is proven separately by the seeded regressions | Survival-attacker fall damage, other heights/loadouts, jump balance, repeated entry/lifecycle/overlap, physical input and acoustic/pixel output |
| Sit / assisted stand-up | All six: native `/sit` and registered F hold/release, actual paired sit/reach/pickup/stand-up PAL with four observed ticks per phase, role-specific first-person/input freeze, unchanged lift/reset timing, 20/20 health and original-height recovery, command re-entry/toggle. Range control preserves sitting and clears helper reach without pickup. Preceding Fabric JAR reproduces accumulated lift FALL damage; owned fall-distance resets correct it. Four seeded-debt/ordinary-damage server cases within 403 cases/176 codecs per build; strict local `sit-core-matrix.json`. Prepared unarmored Survival actors, native command packets/raw-key shim, no post-setup action clocks/states/motion seeded | Physical F/offhand-swap dispatch, pickup interruption/lifecycle and detached-cue ownership, acoustic/pixel output and third observers |
| Mahito | All six: completed native potion use to effect/bottle, real carried-slot and paired G transfer, original two/six-second curse clocks, continuous victim PAL/marker until actual death, both native sound decoders, magic death/reentrant cleanup, vanilla instance-replacing respawn and paired health/input recovery. Native milk use to bucket removes the effect before G and prevents curse/death beyond 6500ms. Three production corrections have retained native failures; six server boundaries within 425 cases/178 codecs per exact build. Earlier real crafting-menu result/take quantities remain historical evidence | Prepared unarmored Survival/food/terrain/respawn/input fixtures; later test-only random Black Flash exclusion is explicit. Physical/crosshair input, acoustic/pixel output, every dap tier, shift-crafting and broader observer/lifecycle/overlap checks are not certified |
| Black Flash | All six: native perfect G dap with test-only roll chance 1.0, three actual G re-dap presses, ordered four-link bursts/windows, paired PAL/first-person/frozen-input samples, earned rewards/stat writes and natural recovery; unanswered first window expires after one hit. Preceding JAR reproduces stuck first-person mode after empty PAL/no freeze; normal local 34-tick expiry now stops that mode. Existing server chance/zone and GPU registry/lightning/post evidence remains historical | Physical/acoustic/pixel checks, operator always-on control, desynchronized/missed later windows and broader observers/lifecycle/overlap remain separate. One later Fabric 26.1.2 pre-entry miss remains unattributed despite unchanged success. Both retained official variants' solo test helpers have no active registered entry; no separate active solo mode is promised |
| Todo slide / kick | All six: earned perfect-G Black Flash prerequisite and natural recovery, native R pickup/full RMB charge/throw, airborne still-thrown partner ray/V swap, original six-second slide, motion/FOV/step/aura and paired Todo PAL, actual picked-target gameMode attack, one delayed 30-point native mob-damage request, original 1750ms camera interval, both-partner rewards and supported 20-health/eight-absorption PAL/first-person/camera/input/step recovery. No player state/action clock/effect/slide ownership seed after earning. Strict local `todo-core-matrix.json`; no active production logic change | Prepared Survival/no-grief/terrain/rare-roll/NPC/programmatic-input fixtures. Four byte-identical JARs; two only remove a proven unreferenced legacy class. One retained pre-entry timeout remains unattributed. Actual fluid/step terrain traversal, fire immunity, missed/expired slide variants, physical/acoustic/pixel checks and broader lifecycle/observer/overlap remain separate |
| Black Flash rewards / stats | All six native paired workflows: actual per-link grants heal prepared 12-health Survival actors to 20, grant 8 absorption and stack Todo/Strength/Regeneration by the original 1200 ticks; server count deltas four for full chain and one for timeout. Exact final live UUID/name/count totals match the saved stats file, including runs loading existing totals. The earned Todo kick adds another reward to each partner while leaving dap/kick statistics at upstream's existing totals | Stacking cap, pre-existing higher/infinite effects, full leaderboard command/UI and restart/reconnect persistence are not certified |
| Hand spin (`spin.HandSpinHandler`) | Ported on all six; historical network C2S arming, sustained two-client orbit beyond watchdog/start/release and vanilla movement-lock recovery; GPU concurrent observer tracks/expiry | Normal Strength/monke/damage branches remain untested on all six; third observer and four real participants are separate |
| Spin Yeet (`meme.SpinYeetHandler`) | Ported on all six; historical network start, role-specific roll and release, server launched-state cleanup/no-grief | Normal full-speed throw/impact remains untested on all six; lifecycle transitions are separate |
| Bros | All six: native G/H arming, paired base/mirrored start/idle/end PAL, W/A/S/D/sprint and native mouse-turn callback, tap Rush/Pulse with distinct accepted 18/10 damage requests, original 6/8 shield costs, 28 recharge ticks at .5 shield/.05 health per bro, held-H Bunker drain/shove/mitigation, ordinary mob damage sharing, native arrow interception and Shift exit with timed first-person/input recovery. The separate shield checkpoint adds twenty real moving arrows exhausting 40 shield, accepted 18-point shatter damage to each player, push/native walking return, partial-strength rejoin using real memory timestamps, original 45-second apart regeneration, full-strength reformation and resumed six-block Rush for six shield. Both recover at four health through original passive healing, not seeded health. Exact byte-identical artifacts and strict `bros-shield-core-matrix.json` | Explicit Survival/no-grief/input/NPC/projectile fixtures; earlier retained test corrections. Bro-on-bro shatter, other damage/loadouts/terrain, physical/AI/acoustic/pixel output and broader lifecycle/observer/overlap checks remain open; no dedicated Bros jump input is promised. The normal projectile exhaustion/reformation route is verified, not every damage route |
| Flair | 23 server cases: tier 1-5 success/shake, clean/perfect/run buff values, input burn rules, cleanup/reentry/handoff and invalid participants. Two socket clients observe native prompt clocks, cancellation/replacement and perfect buffs | Full move entry, absorption caps, hidden speed effects, leg-boost expiry, blast damage/knockback, exact particles/audio/shake pixels, raw key input, disabled buff/blast switches and broader lifecycle playthroughs |
| Dap run (`DapRunHandler`) | Ported on all six; real openDapRun reward helper tested through flair windows, actual run movement remains inventory | Normal running/contact entry, movement, leg effects and expiry remain untested on all six; interruption is separate |
| Bully (legacy inactive) | In both retained official Fabric 1.21.11 and NeoForge 1.21.1 sources, `register()` installs an empty tick callback. `tryBullyDap`, `tickPrimedVisual`, `tickFallSessions` and `tickActiveDaps` have no callers; the port preserves this inactive state | Not a missing active upstream mode. Implementing a new starter/tick path would be an extension, not completion of existing gameplay |
| Duo pose (`DuoPoseHandler`) | Ported; all six pass earned native G -> mutual F entry, sustained idle, synchronized and one-sided release, original 200/1125/500/1625ms clocks, paired PAL/first-person/freeze/input recovery and supported 20/20 health. No production change; exact preceding JARs and inherited server evidence. Strict `duo-core-matrix.json` retains twelve passing workflows, four failed setup controls and explicit input-fixture versions | Physical F/offhand dispatch, acoustic/pixel output, third observers and lifecycle/overlap remain separate. Earlier untraced entry misses remain unclassified; the separate traced 504ms release correctly exceeds the original pairing deadline, not a Duo bug |
| Pact | All six: actual held-G full charge and native mutual interaction, normal face-dap hit/loop and original two-second seal, paired seal/confirmation messages and PAL, native release/recovery, second handshake confirmation, native status/record/manual-betrayal commands, rejected repeated declaration and exact saved deltas (+2 handshakes/+1 seal/+1 confirmation/+1 broken). Both recover at20 health without seeded clocks/state/counters. Native decoder failure of existing MP3-disguised-as-Ogg retained; format-only Vorbis correction preserves44.1k stereo/17.554286s and loads on both clients. Only this shared audio entry changes; strict `pact-core-matrix.json` | Prepared Survival/no-grief/terrain/programmatic-input fixtures. Default30-minute kept outcome, automatic partner-kill betrayal, active-pact persistence/reconnect and individual reputation attribution remain separate; no acoustic/pixel certification or fresh full headless suite claimed |
| Rally revival (`RallyBeaconHandler`) | Ported on all six; source inventory only | Normal earned beacon/death/revival/group health cost remains untested on all six; interrupted rally is separate |
| Flair barrier (`FlairBarrierHandler`) | Ported on all six; historical server enable-switch/radius controls | Normal native combat and expiry remain untested on all six |
| Black hood / cuffs (`BlackHoodHandler`, `CuffHandler`) | Ported on all six; source inventory and modern hood item model only | Normal equipment enforcement, feeding/carrying/restrictions and admin-command flows remain untested on all six |

## Cross-Cutting

| Area | Evidence | Limits |
| --- | --- | --- |
| Native loading / dependencies | Java 25; all six profiles build and start clients and native headless servers; exact target/PAL metadata; installable mod/PAL origins verified on both loaders' enabled, disabled and independent-QTE servers | Development loader launchers, not a Prism production installer; optional compatibility mods absent |
| Generic pose / animation relay | Eleven server cases: four C2S sender/UUID checks, same-UUID current-player-instance check, ordinal/progress domains, feature gates and positive relay. Client callback/native-transport malformed-input rejection; two-client bad-request isolation, valid relay and cancellation | Full per-ability authorization of valid self-reported states, real reconnect/respawn, arbitrary-byte fuzzing and integrated-server concurrency stress |
| Shared QTE routing | Eight server cases cover registered input/ticks with daps disabled: paired three-stage and solo completion, timeout, seeded strong-slap/huddle windows, disabled gates, invalid strings and current sender. Two clients use bound G/H in displayed windows and clear on default-clock success/timeout | Full QTE-consuming ability sequences, routing overlap, physical input, lag and reconnect; strong-slap windows and huddle session are seeded, not complete entry/animation paths |
| Dap positioning / ordinary cue ownership | Nineteen server cases: real-time tier 0-2 cue completion/cancel/re-entry/replacement, charge/partner handoffs; invalid/missing/dead/spectator/cross-world participants; same-UUID replacement before/after first tick; callback re-entry and timeout. Server poses no longer echo C2S animation updates; two clients retain a replacement visual after interruption and recover | Higher-tier deferred effects, queued slides/yaw ownership, full travel/reconnect, precise audiovisual/physics balance and every cross-feature overlap; UUID-only external positioning callers bind on first tick |
| Networking | Both loaders' shared suite has 175 gameplay codec round trips; 116 declared S2C receivers; 120-phase packaged two-client scenario and ordered burial delivery fences | Generic pose/animation ownership/domain checks, server-pose echo suppression, invalid QTE strings/stale senders, invalid handshake ordinal and late charge-animation packets checked; other malformed payloads, flooding, lag, packet loss and cross-loader sessions remain open |
| Lifecycle | Role-specific death/dimension/logout native-event regressions on both loaders; groups, pending throws and newer pair cleanup | NeoForge events are posted and Fabric events invoked; these are not full travel/respawn/reconnect sessions |
| Creative inventory | Duplicate creative-tab stack regression; client fixture opens and renders the native screen | Every tab/search/filter combination not exercised |
| Animation resources | PAL parses 153 files / 155 named animations; referenced IDs resolve | Every animation/camera/clothing combination not visually checked |
| Impact VFX | GPU flat silhouettes, chrome, grade, chroma, radial blur, lightning and aura | Armor/held-item tint, third-party shaderpacks and first-person coverage incomplete |
| Geometry / mixins | Immutable vertex capture/replay, transforms/attributes; 25 available configured targets; wide/slim inherited clothing transforms checked | Optional MCA target absent; member existence is not complete behavioral proof; clothing checks are not every animation/armor combination |
| Sound / subtitles | Referenced shipped paths/subtitles resolve; actual modern clean-dap/follow recordings restored with checksum evidence; Mahito's original mislabeled MP3 converted to Vorbis and decoded by both native clients on all six targets | No comprehensive auditory playthrough; `dap.hit` still uses a documented alias; separate `true_friendship.ogg` remains MP3-encoded and needs the normal pact/audio pass |
| Configuration | Disabled protocol profiles on both loaders/all versions, with 15 registration gates off; charge start/release explicitly rejected even when daps were disabled at startup; runtime pending-pair disable tested. Shared QTE startup/dispatch is independent of dap enablement | Other feature combinations, full QTE ability sequences and configuration values remain open; `enableDapFusion` remains a dormant upstream setting |
| Fabric client commands | All three versions execute shake/impact-frame toggles and reset with the native Fabric command source and feedback | Settings-screen mouse/keyboard navigation not fully exercised |
| No-grief | Actual ground-pound, meteor, thrown fire/wall/trail, Bros rush and Spin Yeet terrain tests | Not a general-purpose claim-protection integration; other mods can mutate terrain |
| Punchy / MCA / EMF / shaderpacks | Source adapters ported; EMF decompilation failure reconstructed | These add-ons were not installed or certified |

The remaining column is deliberate. The goal of full feature verification is still open;
passing these focused tests is not evidence that every gameplay branch has been played through.
