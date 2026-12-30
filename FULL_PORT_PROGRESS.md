# Full 3.1.1 Port Progress

Updated 2026-12-30 UTC. Versioned 26.x source handoff; full feature certification remains open.

## Current Priority: Core Gameplay

The user has prioritized completing the main interactions before broader optional-mode and
edge-case certification. The six-target Survival spin/pound, moving-fire and sustained-hug
follow-ups are complete within their stated scopes. Fall-dap/squash now also passes all six
within the fixture scope below, and the ordinary three-stage dap combo now passes natural
entry/success/timeout on all six too. Natural Heaven entry/return and nonzero/muted sound
recovery now pass all six within the no-grief Survival fixture below. Native sitting and
F-assisted stand-up now pass all six too, including a scripted fall-distance correction.
Basic human-shield melee/projectile redirection and exit/drop recovery now pass all six too.
Air steering/release and elytra boost/recovery now pass all six within the Creative control
fixture below. Modern spear behavior now passes normal/missile flows on all six within the
Creative input/camera fixture below. Sike entry/follow-up, timeout, mutual fake-out and a fresh-
use handshake input control now pass all six in Survival too. Native Mahito potion/curse/
death/respawn and milk-before-dap removal now pass all six in Survival as well.
Earned paired Black Flash, all four re-dap links/rewards/stat writes, unanswered-window expiry
and normal first-person/input recovery now pass all six too.
Bros natural arming, cooperative movement, all four normal abilities, basic shield combat
and timed exit recovery now also pass all six within the fixture scope below.
The earned Black Flash -> throw -> airborne V swap -> Todo slide/kick/reward/recovery flow
now also passes all six without directly granting its prerequisite effect.
Bros projectile-exhaustion shatter, early partial-strength rejoin, real 45-second apart
regeneration, full-strength reformation and resumed Rush now also pass all six.
Earned post-dap Duo Pose entry, sustained idle, synchronized and one-sided release, and
healthy paired animation/input recovery now also pass all six.
The remaining queue includes legendary outcomes and default-input gaps. Existing test inventories
must not be described as completed
playthroughs. The published `port.1` beta remains unchanged.

**The base feature set is not complete yet, even excluding edge cases and optional add-ons.**
Normal-use work still includes remaining legendary/pact outcomes, rally flows and other inventory-only modes.
Remaining inventory-only modes in FEATURE_VERIFICATION.md
also are not certified normal playthroughs. Some have implementation and partial tests;
that is not a claim that their complete gameplay works. Modern Fabric's held-spear/item
eligibility and `spearAnyItem` option now replace the older empty-hand gate on both client and
server. Normal vanilla weapon-use coverage for spear and the default T/chat conflict also
remain open; the completed spear fixture polls the mod's input, not vanilla use-item dispatch.
Finishing and checking these core paths takes priority over
optional MCA/Punchy/EMF/shader integrations or unusual overlaps. The unreachable legacy group
dap starter is also absent in both inspected official builds; it is not an unimplemented
active upstream mode to silently promise in the port.

The legacy Bully mode is also inactive in both inspected official versions. Their
`BullyDapHandler.register()` registers an empty server-tick callback; a full source-tree
search finds no caller of `tryBullyDap`, `tickPrimedVisual`, `tickFallSessions` or
`tickActiveDaps`. This corrects the earlier combined "Bully / duo pose" inventory entry:
the active post-dap Duo Pose is a separate feature, not evidence that Bully has an entry.
No new Bully controls or behavior are added to make an inactive upstream mode reachable.

### Core Duo Pose Checkpoint

All six targets now pass two ordinary earned Duo Pose workflows. Upstream references are
`DuoPoseHandler.onDapEnded`, `onFHold`, `startDuoPose`, `tickSession` and `endDuoPose` in both
retained official NeoForge 1.21.1 and Fabric 1.21.11 sources. Both use the same three-second
earned window, 200ms mutual F hold, five-block range, 1125ms entry, 500ms release grace and
1625ms ending. The port preserves these clocks and both ending branches.

Actual registered G charge/release earns the window; no window/session starter is called by
the driver. Both clients hold F through normal polling and `HuddleFHoldPayload`, enter
`duo_pose`, reach `duo_pose_idle`, sustain it for at least thirty client ticks, and observe
`duo_pose_end`. Both synchronized release and one-player release use the native server
branch; the latter waits beyond the original 500ms grace while the partner still holds F.
Both clients verify movement locks during playback and normal input after ending. Native
session/index cleanup, empty PAL, stopped first-person mode, cleared freezes, supported
landing and 20/20 health pass in both workflows on every target.

Fixtures are prepared unarmored Survival actors, food/terrain, empty inventories and
no-grief configuration. G uses its registered binding; F uses an explicitly programmatic
raw-key shim, not OS key events or vanilla offhand-swap dispatch. After setup, no player
position/motion/health, pose, earned window or action clock is seeded. Passive observers
read native windows, holds, stage transitions and ending state; they do not run gameplay
starters. This is not acoustic/pixel, physical-input, third-observer or lifecycle/overlap
certification.

The first two NeoForge 26.3 attempts select facing-perfect instead of the intended clean
entry and never earn this window; those untraced misses remain unclassified. The driver
then coordinates its second simulated release after observing the first native server
receipt, without changing gameplay timing. The earlier four passing NeoForge 26.1.2/26.2
flows are frozen and not repeated. A first Fabric 26.3 one-sided attempt also never pairs;
it lacks a complete receipt trace and remains unclassified. A separate traced run proves
its own second release arrives 504ms after the first, beyond the unchanged 500ms pairing
deadline: native pending/charge state correctly clears without entering Duo. This does
not directly attribute the earlier untraced failure. The final driver adds a five-second
client warm-up and at least 1.5 seconds of stable native client ticks before releasing G.
The final Fabric 26.3 one-sided run observes 72 steady ticks on each client and a native
91ms release gap, then completes the earned pose and release normally.

No production code or asset changes are needed for this checkpoint. Every production JAR
matches its preceding legendary-checkpoint artifact byte-for-byte. The final shared audit
also compiles on NeoForge; no new full headless suite is claimed. The existing 425-case,
178-codec, disabled-startup and eight-QTE server evidence remains inherited. Strict local
`dist/3.1.1-port.2/duo-core-matrix.json` retains all six target results, twelve workflows,
installed artifacts/PAL/configs/logs, four negative controls, frozen initial passing inputs,
upstream handler sources and the lineage to preceding evidence. Replay the collector with
`node scripts/collect-duo-progress.mjs --all`. The base-feature queue and whole-port goal
remain open; the published beta is unchanged.

### Core Legendary Checkpoint

All six targets now pass ordinary charged tier4 entry, its intended fatal outcome and real
vanilla death/respawn recovery. Both retained official sources require average charge >=.8
and recent combined speed >=25 blocks/second before selecting tier4, unless both fire values
select tier5 first. Their ordinary both-charging, non-Heaven branch deliberately explodes,
removes held totems and kills both players. This pass preserves that behavior rather than
turning the intentional deaths into a survival outcome.

The prepared unarmored Survival actors have offhand totems and a granted SpeedX effect.
Actual W/sprint movement while holding G builds recent speed history. They stop and turn
toward each other, then release G within native reach and release windows. There is no
injected velocity, history sample, charge age, readiness, health or death state after setup.
Native entry records full charge, roughly16.8 blocks/second per player, zero fire, both
charging and no Heaven readiness. Five corrected runs have perfect release timing and the
Fabric26.1.2 run is non-perfect; both ordinary outcomes correctly kill the pair.

The preceding pact-checkpoint JAR completes entry/deaths and actual instance-replacing
respawn, but both clients then retain first-person animation mode with empty PAL tracks and
normal health. The retained negative pins that JAR, both logs, config and fixture source.
Ordinary DAP_HIT's existing34-tick expiry now stops local first-person mode before retiring
its animation state. No duration, server decision, death handling or respawn behavior is
changed. All six corrected runs recover empty PAL, first-person/freeze/charge/input state,
supported positions and20 health through vanilla respawn. Server reference-identity checks
prove both player instances were replaced; entity IDs are reused and are not that proof.

Strict local `dist/3.1.1-port.2/legendary-core-matrix.json` records exact installs, ordered
paired observations, real speed/charge entry, native deaths/respawn and the preceding failure.
Archive differences are restricted to CoopAnimationHandler and its nested debug metadata;
nested disassembly is unchanged. The inherited425-case/178-codec/disabled/eight-QTE server
profiles are not relabelled as fresh complete suites for these client-fix JARs. Run either
loader's packaged task with `-Ppackaged_legendary_input=true`, using Fabric's own wrapper and
`-x runGameTest` for the focused workflow, then collect with Java25 and
`node scripts/collect-legendary-progress.mjs --all`.

The existing fourteen-phase native pact workflow also passes again on the corrected
NeoForge26.2 JAR with legendary mode disabled. The new report retains that producer, both
logs and pass data without overwriting the frozen earlier pact matrix. Reproducing this
collector also requires that `-Ppackaged_pact_input=true` regression run on NeoForge26.2.

Granted Speed, flat no-grief terrain, food/loadout and programmatic bound controls/camera aim
are explicit fixtures, not a claim that ordinary potion-free sprinting reaches this threshold
or physical OS/acoustic/pixel certification. Other legendary/Heaven branches, destructive
terrain, interruption/observer/overlap and the whole-mod goal remain open. The published beta
is unchanged; this is an additional verified core path, not full legendary certification.

### Core Pact Checkpoint

All six packaged targets now pass actual held-G full charge, native mutual gameMode
interaction, normal face-dap hit/loop/hold and the original two-second pact seal. The first
partner's click is observed separately before the second confirms entry. No charge age,
hold/seal clock, pact state, bond counter or player state is seeded after the prepared
Survival/food/terrain setup. Native loop holds continue through the seal; release follows
the original ending/recovery clocks. Both clients observe messages, PAL, first-person and
input state, then use native `/handshake` and target-record commands.

A second real charged mutual handshake confirms the existing pact. Prompt release preserves
that confirmed pact without resealing it. The host's native betrayal command removes it and
increments the saved broken counter once; a repeated declaration is rejected without another
increment. Exact deltas are two handshakes, one seal, one confirmation and one broken pact,
with kept/dissolved unchanged. The actual saved JSON matches the native counters, including
the NeoForge 26.2 run's previously saved baseline. Both players finish at 20 health with no
remaining handshake/sealing/pact ownership, empty PAL and recovered first-person/input state.

The preceding JAR seals the pact but both native SoundBufferLibrary decoders reject
`true_friendship.ogg` as corrupt. The existing local asset is MP3 with embedded cover art,
not Vorbis. Its audio stream is now encoded as Ogg Vorbis quality8, retaining 44.1kHz stereo
and the exact reported 17.554286-second duration, without trimming, gain or replacement
content. The local converter used for Mahito supplies libvorbis; the system FFmpeg lacks it.
An accidentally launched unchanged retry reproduced the same failure before conversion.
The first native failure and original asset are retained. Both clients on every corrected
target now decode the named friendship resource during sealing and confirmation.

Strict local `dist/3.1.1-port.2/pact-core-matrix.json` pins JAR/PAL/config/log/source hashes,
ordered paired observations, native input/command events, counter deltas, saved records and
the retained format conversion. Each corrected archive differs from the preceding Bros
shield checkpoint only in `assets/testcoop/sounds/true_friendship.ogg`; no active Java logic
or pact tuning changes. Prior 425-case/178-codec/disabled/eight-QTE server evidence remains
inherited, not relabelled as fresh complete server-suite runs. The shared asset also serves
huddle/rally, but their complete flows are not newly certified by this pact check.

Use `-Ppackaged_pact_input=true` with either loader's packaged task, using Fabric's own
wrapper and `-x runGameTest` for the focused client workflow, then collect with
`JAVA_HOME=<Java25> node scripts/collect-pact-progress.mjs --all`. Prepared no-grief Survival,
native interaction/command APIs and programmatic bound input are fixtures, not physical OS
dispatch or acoustic/pixel certification. The default 30-minute kept outcome, automatic
partner-kill betrayal, active-pact reload/reconnect and individual reputation attribution
remain separate checks. The whole-mod goal and published beta status remain unchanged.

### Core Bros Shield Reformation Checkpoint

The next ordinary Bros pass enters through both players' registered G/H controls with
unarmored Survival actors at 20 health. Twenty ownerless moving arrows are real world-managed
projectiles, not direct shield drains. The dome intercepts/discards all twenty and exhausts
its original 40 shield. Native shatter ends pair ownership, saves zero-strength memory and
applies the original 18-point magic penalty separately to each player, leaving both at two
health. Both clients observe their end roles, natural ten/eleven-tick retirement, supported
positions and recovered first-person/movement input. No player state is reset after setup.

The actual shatter pushes the players apart. They walk back together using bound forward
input and programmatic camera aim, then hold G/H again. Read-only observers capture the
real saved fraction/timestamp and each native remembered lookup; no memory method is invoked
by the test to seed or accelerate regeneration. The early rejoin restores approximately
2.616-2.843 shield, matching elapsed time divided by the original 45 seconds and the weaker
participant's fraction. It does not refill the shield. Native Shift exit remembers that
partial strength, and both clients recover again before the apart wait.

The server waits an actual 45050-45100ms after the real partial exit timestamp. The next
normal G/H rejoin restores 40 shield, with the expired memory removed by the game's own
lookup. Both players tap G, resume native Rush for six blocks and pay its original six
shield points, leaving 34. Final Shift exit clears pair/PAL/first-person/input ownership.
Both finish at four health: ordinary Bros healing during the two reentries raises health
from two to three to four. The test neither heals them artificially nor suppresses the
intentional shatter penalty to force a full-health endpoint.

NeoForge and Fabric 26.1.2, 26.2 and 26.3 all pass. Strict local
`dist/3.1.1-port.2/bros-shield-core-matrix.json` pins all installed JAR/PAL/config/log hashes,
the twenty distinct arrow IDs, accepted native penalty requests, actual fractions/timestamps,
all three starts and ends, real wait duration, resumed Rush and ordered paired observations.
The collector is `node scripts/collect-bros-shield-progress.mjs --all`. All six production
JARs are byte-identical to the preceding Todo checkpoint; no active gameplay changes are
needed for this path. The existing 425-case/178-codec/disabled/eight-QTE headless profiles
remain inherited, not relabelled as fresh complete server-suite runs.

An additional NeoForge 26.2 control reruns the original eleven-phase Bros workflow with the
new shield mode disabled. It again completes native movement/Rush/Pulse/recharge/Bunker/
combat/Shift recovery at 18.54 health per player. Its exact producer, installs and logs are
retained in the new report without overwriting the older frozen Bros matrix. Reproduction
of that collector control also needs `-Ppackaged_bros_input=true` on NeoForge 26.2.

Both retained official source variants use the same 18-point shatter penalty and 45-second
apart regeneration. Prepared food/flat terrain/no-grief, ownerless projectile volley and
programmatic controls/camera aim are explicit fixtures, not physical OS dispatch, combat AI
or acoustic/pixel certification. Bro-on-bro shatter, other damage/loadouts/terrain and wider
lifecycle/observer/overlap remain separate checks. Use either loader's packaged task with
`-Ppackaged_bros_shield=true`; focused Fabric runs use its own wrapper and `-x runGameTest`.
This closes the tested normal exhaustion/reformation route, not every Bros damage route or
the whole-mod goal. The published beta remains unchanged.

### Core Earned Todo Checkpoint

This pass starts with the real paired G perfect-dap entry, using the existing test-only
Black Flash chance of 1.0 while retaining the original charge/release/impact windows.
One hit earns Todo/Strength/Regeneration and eight absorption on both Survival players;
the unanswered re-dap window and original animation then retire normally. Both dap counts
increase by one. No player position, velocity, health, effect, statistic, action clock or
slide ownership is seeded after this earned handoff.

The host enters native R readiness, the guest uses the native entity-interaction API to
mount, and held right-click reaches full charge before release throws the guest. The host
aims at the actual airborne partner and presses the registered V binding after the throw
clip ends. The real server ray selects that still-thrown player, and the normal swap starts
the original six-second slide, .5 step bonus, aura/afterimages and FOV change. Both clients
observe Todo PAL and cleared grab ownership; only the host enters local first-person slide
mode. Mouse aim steers the slide without writing player motion or slide state.

A world-managed 100-health iron-helmeted zombie is placed ahead of the slide, with native
physics active and autonomous goals removed. The host waits for the actual client entity
pick within three blocks, then uses the native gameMode attack API. Exactly one kick starts
against that target with the original partner UUID, removes slide/step/aura state, and sends
the original 1750ms camera interval. Its delayed native player-damage request is 30 after at
least the original 330ms, reducing armored health to 70.96. The target's later one-point
vanilla landing damage is retained separately, not counted as a second kick. Both players
receive their second real reward, and both finish supported at 20 health/eight absorption
with empty PAL, no first-person/frozen-input/slide ownership, restored camera and working
movement input. Dap statistics remain the earned one-hit totals, matching upstream's kick path.

NeoForge and Fabric 26.1.2, 26.2 and 26.3 all pass. Strict local evidence is
`dist/3.1.1-port.2/todo-core-matrix.json`; `node scripts/collect-todo-progress.mjs --all`
checks ordered paired observations, rewards/stats, native sends/ray/pick/damage, exact installed
JAR/PAL/config hashes and retained source. Four JARs are byte-identical to the Bros checkpoint.
The other two (Fabric 26.1.2/26.3) differ only by removal of the stale, unreferenced
`ChargedDapHandler$ScheduledPerfectDapEffect.class`; every other entry matches, and retained
jdeps reports show no incoming reference. No active production logic changes in this pass.
Existing 425-case/178-codec/disabled/eight-QTE evidence is inherited, not relabelled as a fresh
complete six-target server suite. Fabric 26.2 additionally reran its 425 development-server tests.

The first Fabric 26.1.2 attempt never entered Black Flash despite both charge/release sends.
Its exact JAR/configs/logs/test source are retained in `todo-initial-entry-negative.json`;
the unchanged audit and production JAR pass on retry. The initial miss remains unattributed,
not claimed fixed or silently classified as fixture timing. Prepared food/terrain/no-grief,
rare-roll selection, goal-free NPC and programmatic bound/mouse/native-interaction inputs
are explicit fixtures, not physical OS input or acoustic/pixel certification. Actual fluid/
step traversal, fire immunity, miss/expiry variants and broader lifecycle/observer/overlap
remain separate checks. Run either loader's packaged task with `-Ppackaged_todo_input=true`;
the focused Fabric reruns use `-x runGameTest` and retain existing server evidence.
The published beta and whole-mod goal remain unchanged.

### Core Bros Checkpoint

The next base-mode pass uses real held G/H arming, releases both after pairing, and exercises
shared W/A/S/D movement, sprint and the native MouseHandler turn callback. Both clients see
base/mirrored start and idle PAL tracks and the ordinary input lock while the pair moves.
The prepared Survival scene retains the default walk/sprint/smoothing/turn values. A native
movement run travels more than ten blocks with a peak near .222 blocks/tick and approximately
30 degrees of shared turn; no pair coordinates or movement/ability clocks are seeded.

Actual G and H taps separately trigger Rush and Pulse against different world-managed,
100-health helmeted zombies. Passive damage records require accepted 18- and 10-point native
requests, retaining the actual armor-mitigated health rather than claiming raw health loss.
Shield costs are the original 6 and 8 points. An early fixture spawned the Pulse target before
Rush finished, so it was hit by Rush first and the later Pulse met vanilla hurt immunity.
That retained negative is not Pulse damage proof. The corrected fixture waits for natural
Rush completion before spawning the fresh Pulse target, without changing gameplay timing.

Both hold G to recharge the resulting 26/40 shield. All 28 native filling ticks add .5 shield
and cost .05 health per participant, ending at 40 shield and approximately 18.6 health each.
The fixture waits out the original Pulse/Bunker cooldown; ordinary Bros healing restores
both actors to 20 before Bunker. Held H then enables the real Bunker HUD/state, .06 shield
drain per tick and mob-shove condition. A triggered native four-point zombie attack consumes
3.68 shield and applies .16 health to each bro. After releasing H and waiting out vanilla
hurt immunity, the normal-mode control consumes 1.4 shield and applies 1.3 health to each.
A world-ticked incoming arrow is then intercepted/discarded for another two shield points
without health loss. Both clients observe their own native health, not only server values.

Another retained fixture negative used NoAI mobs for a positional shove assertion and waited
until Bunker drained itself. The corrected passive actors keep native movement physics but
have autonomous goals removed, so they do not introduce unrequested attacks. No mod physics
or ability values change. An initial nine-versus-ten-tick Bunker observation gate was also
corrected by waiting for the actual native state. The arrow starts at chest height; the
earlier unexecuted low trajectory was a fixture error, not a reproduced projectile bug.

The preceding Black Flash-checkpoint JAR completes the normal abilities/combat, then leaves
both clients in first-person animation mode after host Shift exits the pair and both end
clips stop. A stop-only correction still fails because this NeoForge-derived port never
started either end state's animation clock. Retained modern official Fabric already starts
both clocks; official NeoForge omits them. Both port end states now enter the existing timed
animation group, and their original ten-tick expiry stops local first-person mode before
clearing animation state. Native observers read the production clock without modifying it
and require retirement after at least ten ticks; the first corrected run observes eleven.
Both roles finish with empty PAL/logical animation state, no pair ownership, supported
positions, normal input and unchanged 18.54 health. No early visual cut or artificial healing
is used to satisfy recovery. The original failure and stop-only intermediate are retained.

The complete workflow passes on NeoForge and Fabric 26.1.2, 26.2 and 26.3. Strict local
`dist/3.1.1-port.2/bros-core-matrix.json` pins exact JAR/PAL installs, configs, ordered paired
observations, real input/ability/damage records, all 28 recharge ticks and native end clocks.
Both actors finish at 18.54 health on every target; the observed local end duration is ten
or eleven game ticks. Archive changes from the preceding Black Flash checkpoint are limited
to CoopAnimationHandler and enum debug metadata, with unchanged nested disassembly. The
425-case/178-codec/disabled/eight-QTE headless profiles remain inherited from the preceding
server-logic checkpoint, not claimed as fresh runs of these client-fix JARs.

Prepared unarmored Survival/loadout/food/terrain, no-grief configuration, goal-free combat
actors, triggered native attacks and programmatic bound-key/mouse-accumulator input are
explicit fixtures. This is not physical OS input, autonomous AI combat or acoustic/pixel
certification. Shield shatter/reformation and its 45-second memory, other terrain/steps,
bro-on-bro shatter, third observers and broader lifecycle/overlap remain separate checks.
The published beta and full-goal status are unchanged. Use either packaged loader task with
`-Ppackaged_bros_input=true`; the strict local collector is
`node scripts/collect-bros-progress.mjs --all` with Java 25.

### Core Black Flash Checkpoint

The next normal-use pass enters Black Flash through actual paired G charge/release, not a
direct execution helper, reward grant or always-on command. A test-only configuration sets
the ordinary perfect-dap roll chance to 1.0 so the rare branch is reproducible. The default
250/500/85ms dap timings, original 250ms impact, 130ms re-dap opening delay and 600/500/400ms
follow-up windows are unchanged. Three bound/raw-poll G pulses reach the real re-dap sender
and complete the four-link chain with ordered native burst kinds 0, 3, 4 and 5.

The preceding NeoForge 26.2 Mahito-checkpoint JAR completes all four links and rewards, but
both clients then time out with empty PAL tracks and no freeze while first-person mode stays
active. The retained negative pins that exact JAR, both logs, configs and test source. Black
Flash's local 34-tick animation expiry now calls the existing first-person stop helper before
clearing its animation state. Both retained upstream source variants also lack that explicit
stop, but their original runtimes/older animation-library behavior were not run; this is not
an original-1.21.x runtime bug claim. Only this local expiry branch changes gameplay code.

Both inspected official variants and this port also retain unused `testSolo`, `testPair`,
`testRoll` and `executeSolo` helpers, with no registered `/testblackflash` or active gameplay
caller. They are not an unfinished active solo mode to invent for parity. The registered
operator `/blackflashdap` always-on route remains a separate unexercised control; this fixture
specifically rejects it and requires the counted ordinary perfect-dap roll.

The completed-chain workflow observes paired Black Flash PAL, first-person mode and blocked
movement samples for every link, then natural animation/first-person/freeze/silence/window/
input recovery. An unanswered first re-dap window separately expires with one earned hit.
Prepared unarmored Survival actors begin at 12 health, food 16/zero saturation and no effects.
Real rewards heal them to 20, grant 8 absorption and stack Todo/Strength/Regeneration by the
original 1200 ticks per hit; native server stat deltas are four for the completed chain and
one for timeout. Final live UUID/name/count totals are compared exactly with the saved stats
file, including runs that load existing stats. This proves writes, not restart/reconnect
persistence or complete leaderboard UI. The keybind list corrects the follow-up cue wording:
these are timed spark windows, not a generic G/H QTE HUD.

Both native workflows pass on all six exact targets: NeoForge and Fabric 26.1.2, 26.2 and
26.3. Strict local `dist/3.1.1-port.2/black-flash-core-matrix.json` pins all twelve two-client
workflows, JAR/PAL installs, configurations, ordered burst/window/input records, per-link
reward values, exact live/saved stat totals and paired recovery observations. Production
archive differences from the Mahito checkpoint are limited to CoopAnimationHandler and its
AnimState debug metadata; the enum disassembly is unchanged. The preceding 425-case/178-codec/
disabled/eight-QTE headless profiles are inherited with unchanged server logic, not relabelled
as fresh runs of these newer client-fix JARs.

Prepared terrain/loadout/health/food, guaranteed random-roll test configuration and programmatic
bound-G/raw-poll shims are fixtures. No action clocks, rewards, stats or Todo effects are
seeded after setup. Physical keyboard, acoustic/pixel certification, earned Todo slide/kick,
operator always-on control, reward stacking cap, leaderboard reload/reconnect and lifecycle/overlap
remain separate checks. Other features' older native evidence is not relabelled as fresh.
The published beta and full-goal status are unchanged. Use either packaged loader task with
`-Ppackaged_blackflash_input=true`, adding `-Pblackflash_timeout=true` for timeout. The strict
local collector is `node scripts/collect-black-flash-progress.mjs --all` with Java 25.

### Core Mahito Checkpoint

The next normal-use pass found three concrete Mahito defects. The preceding NeoForge 26.2
candidate drinks the potion, transfers the effect with actual paired G input, starts the
curse after two seconds and reaches lethal magic damage at six seconds, then crashes:
AFTER_DEATH synchronously removes the same map entry the tick iterator is about to remove.
Retiring that entry before damage fixes the native death callback without changing damage
or timing. A separate fixture initially expected a different entity ID after respawn;
vanilla replaces the server-player instance but preserves that ID. The positive check now
requires the actual new instance, same player identity and native respawn recovery instead.

Both clients also fail to decode the original `mahito.ogg`: its bytes are MP3/ID3, identical
in both retained official JARs. Converting that existing content to genuine Ogg Vorbis fixes
the native decoder. The source remains 44.1kHz stereo and approximately 4.284 seconds; no trim,
gain, timing change, replacement sound or new music generation is involved. The original,
converted asset, encoder/hash/command and ffprobe metadata are retained. Decoder success is
not acoustic listening certification. A separate registered `true_friendship.ogg` is also
MP3-encoded and remains normal friendship-pact work, not fixed by this change.

The first basic native/audio/death/respawn pass did not prove full-duration animation.
Continuous observation on that unchanged JAR catches the old facing-dap timeline resetting
the victim's animation while they are still cursed and alive. Mahito now takes the existing
server animation ownership at curse start, cancelling the old dap owner; the custom receiver
does not replay an animation already supplied by the normal animation packet. Passive send
traces require the Mahito takeover on both clients and forbid an animation-zero packet while
the curse is mapped. Both clients continuously sample the victim PAL/curse marker through
the original kill deadline, then observe actual death and paired cleanup/recovery.

The normal workflow uses real vanilla use-item processing until potion consumption returns
a bottle and a 1200-tick effect, native carried-slot selection, actual G press/release and
effect-to-partner transfer. The milk workflow first equips the milk and waits for both
clients to observe it, then completes vanilla consumption to a bucket/no effect, daps and
remains healthy/uncursed beyond 6500ms. An earlier same-tick equip/use fixture consumed milk
correctly on the server but missed the remote use observation; that negative is retained,
not attributed to a gameplay bug. An initial invalid spawnpoint rotation argument is also
retained separately. Normal respawn is requested through LocalPlayer.respawn, not a seeded
resurrection. Both actors finish at 20 health with supported positions, no curse/PAL/first-
person residue and real input recovery. Prepared unarmored Survival actors, food 16/zero
saturation, terrain/respawnpoint, use-item API plus held-use/bound-G shims and the existing
test-only local-storage guard are fixtures. Dap configuration uses the default 250ms charge,
500ms release and 85ms perfect windows; no action clock or curse state is seeded.

A Fabric 26.1.2 milk run naturally rolled the separate 5% Black Flash branch: both clients
observed `black_flash_dap`, while the Mahito hook expected by this focused test never ran.
The potion/milk steps had completed normally. That negative is retained, not called a milk
or curse failure. Subsequent focused runs set only the test configuration's `blackFlashChance`
to zero to select the ordinary dap branch. Earlier positives used the unchanged 0.05 chance;
the collector retains each client's actual configuration and accepts only those two values.
No production chance, dap timing or action state is changed. Earning/finishing Black Flash
is still separate core work, not certified by excluding its random branch here.

Six direct server cases separately cover potion/milk, two carriers, facing animation handoff,
pre-death boundary, reentrant lethal cleanup and cancellation. Those seed server boundaries;
they are not a substitute for the native workflows. Exact XML inventory is now 425 cases,
with 178 codecs, one disabled-profile case and eight independent QTE cases. Native regression
lineage keeps the original death crash, decoder failure, premature facing reset and all
fixture corrections. Only the Mahito server/client classes and existing Mahito sound differ
from the preceding Sike checkpoint; nested-class disassembly remains equivalent. Other
features' older native evidence is not relabelled as fresh for these JARs.

Both native workflows and the installed-server profiles pass on all six exact targets:
NeoForge and Fabric 26.1.2, 26.2 and 26.3. Strict local
`dist/3.1.1-port.2/mahito-core-matrix.json` pins the JAR/PAL installs, client configurations,
ordered paired observations, native consumption/input/transfer/death/respawn records,
continuous visual samples, named decoder outcomes and exact server XML sets. The recorded
negative/control artifacts remain immutable; neither earlier checkpoint results nor the
published beta are overwritten with this newer evidence.

Physical OS/crosshair dispatch, acoustic/pixel output, every dap-tier overlap, shift crafting,
third observers and broader lifecycle stress are not certified. Official 1.21.x runtimes
were not run. The published beta remains unchanged and the full goal remains open. Run either
packaged loader task with `-Ppackaged_mahito_input=true`, adding `-Pmahito_milk=true` for the
milk control, plus installed-server profiles. The strict collector is
`node scripts/collect-mahito-progress.mjs --all` with Java 25.

### Core Sike Follow-Up Checkpoint

The next normal-use pass found two concrete Sike defects, not optional integrations or rare
overlaps. Pre-held right-click plus H sent the Sike request, then accidentally armed the
newer directional-handshake mode when the raised-hand flag became true. The preceding packaged
NeoForge 26.2 JAR never reached Sike contact. Tracking the actual use-button edge instead of
the combined hand-raised/use predicate restores the intended distinction: RMB-before-H is
Sike; H-before-a-new-RMB-press arms handshake. A native fresh-press arm/disarm control passes.

After that client-only correction, native G reaches NOYA but the original 1458ms Sike stun
retires during the longer follow-up, releasing the victim's freeze. Guarding just the false
freeze packet still fails: the old animation-zero packet also clears HighFive client freeze
state through PoseNetworking cleanup. Both old retirement packets now respect active NOYA
ownership. Normal/cancelled follow-up completion explicitly retires its victim animation.
The original damage, prompt, animation and slow-effect clocks are unchanged.

All six packaged targets pass four native two-client workflows: follow-up, unanswered timeout,
reachable mutual fake-out, and fresh-use handshake arm/disarm. Both clients repeatedly observe
the ordered phases; the follow-up checks frozen input across more than 1700ms, past the old
stun expiry, then native damage/launch and paired animation/first-person/input/health/landing
recovery. The reachable mutual branch intentionally has damage/launch without Sike animation
or freeze; this is distinct from an unused legacy mutual branch inside executeSike.
The final observations retain actual server and each client's own health; the NeoForge 26.2
follow-up ends at 20/8, while timeout/control end at 20/20 and mutual at 14/14 on every target.
Damage attempts are logged separately from health loss through vanilla hurt cooldown.

Four new direct server cases check unanswered-prompt ownership, owned stun expiration,
ordinary stun expiration and cancellation. Every exact JAR passes installed-server 419-case/
178-codec/disabled/eight-QTE profiles. Strict local `dist/3.1.1-port.2/sike-core-matrix.json`
pins all six JAR/PAL installs, ordered client observations, actual input sends, damage/health/
launch records, exact XML sets and retained negatives. Archive changes from the spear checkpoint
are confined to HighFiveClientHandler, HighFiveHandler and SikeFollowUpHandler; changed nested
classes have identical disassembly apart from debug metadata. Other features' older native
evidence is not relabelled as fresh for these JARs.
Unarmored Survival actors, food 16/zero saturation to prevent regeneration, prepared terrain/
positions and programmatic bound H/use/G input are fixtures. Early negatives used full food
and show natural regeneration; that was not an armor or gameplay-damage fix. Physical OS
input, acoustic/pixel output, every follow-up frame, lifecycle/overlap and late-prompt
boundaries remain separate. All three original negatives are retained. Full goal remains open.

Retained modern Fabric source also tracks use only in the raised-hand branch and resets the
edge otherwise; its old stun likewise sends unconditional false-freeze/animation-zero packets.
This is source comparison and local runtime proof, not an official 1.21.x runtime reproduction.
The published beta is unchanged. Run either packaged loader task with
`-Ppackaged_sike_input=true -Psike_input_mode=followup`, `timeout`, `mutual` or `handshake-control`,
plus installed-server profiles, then `node scripts/collect-sike-progress.mjs --all` with Java 25.

### Core Modern Spear Checkpoint

Both input and server eligibility now use modern Fabric's active held-spear/trident rule,
customizable comma-separated item-ID tokens and opt-in any-nonempty-item setting. New config
defaults use range10, cone55, turn.65, minimum speed1.3 and hit radius2.2; saved explicit values
remain intact. The client acknowledges steering, with original server steering as the fallback
when acknowledgements are stale. Flying-pose packets feed actor/observer render snapshots and
both version-specific renderer transforms. Two new payloads raise NeoForge protocol to 6;
clients and servers must update together. A recent-player-ride fallback was also ported, but
passive no-input ride-history retention has a source-review concern and is not certified here.

All six exact packaged targets pass two native two-client workflows: bound R readiness,
partner interaction, default full mouse-charge throw, held-trident/right-button input,
paired flying flags/render snapshots, actual client steering and server acknowledgement,
primary impact, release and supported landing/control recovery. Both clients observe each
phase for at least four matching ticks. Ordinary primary damage is checked against actual
server-measured flight speed before mitigation; missile primary damage is 60. Separate native
explosion requests are logged, not counted as primary hits or assumed to reduce health during
hurt cooldown. Actual impact state is captured before legitimate landing retirement: ordinary
chain1 versus spent missile/chain0. No action clocks, throw/spear state or post-setup actor
motion are seeded. Terrain, level launch, guided camera aim, non-flying Creative actors and a
world-managed helmeted 100-health no-AI zombie are explicit fixtures.

A real spent-missile defect was reproduced: while right-click stayed held after the primary
missile impact, the old branch fell through into an ordinary strike. The native negative
records an extra damage attempt, not a confirmed second health loss; its assertion interrupted
the production callback. A development case against the byte-identical old handler class
independently fails the spent/chain check while eleven controls pass. The corrected branch
keeps spent missiles out of ordinary strike. All six final server/native flows pass. Archive
comparison confines the guard correction to SpearStrikeHandler; changed nested classes have
identical disassembly apart from debug metadata. Broader spear changes are confined to the
documented input/config/network/render modules, with no changed assets or removed entries.

Retained fixtures distinguish other failures: lookup-only synthetic targets were absent from
native entity queries; native mobs fix those tests. Close missile aim and a target beyond a
saved six-block range were corrected without widening gameplay reach. A native target was
unloaded/reloaded as a different object with the same UUID; observing the live UUID fixes only
the audit's stale health reference. Camera aim now continues until release. An upward launch
could rise outside aim range, so final runs use pitch0. A late live-state assertion after
real impact/landing now uses passive impact snapshots and acknowledgement receipt. Earlier
unclassified trajectory/contact misses remain retained and unattributed; these fixture
corrections are not claimed to explain every preceding failure.

Every exact JAR passes 415 installed-server cases, 178 codec round trips, disabled startup and
eight independent-QTE cases. Twelve new server cases cover items/options/defaults, server
fallback/client acknowledgement, impact/release, missile spent state and direct ride/pose
helpers. The ride helper starts holding before mounting, so it is not proof of passive ride
history. Strict local `dist/3.1.1-port.2/spear-core-matrix.json` pins all six JAR/PAL installs,
ordered paired observations, damage/state traces, exact XML sets, source and negative controls.
This is not Survival balance, physical OS/vanilla use-item dispatch, every weapon, multi-hit
chains, jump-only missile entry, fire/nuke, third-observer, lifecycle or acoustic/pixel
certification. Official 1.21.x runtimes were not run. The remaining base-feature queue and
whole-mod goal remain open; the published beta is unchanged.

Run either packaged loader task with `-Ppackaged_spear_input=true` and
`-Pspear_input_label=Spear-normal`, or label `Spear-missile` plus `-Pspear_missile=true`.
Run installed-server profiles too, then `node scripts/collect-spear-progress.mjs --all`
with Java 25 in `JAVA_HOME`.

### Core Air Controls Checkpoint

All six packaged loader/version targets pass two native two-client workflows. Actual bound R,
partner interaction, default full mouse-charge release and native throw precede the airborne
checks; no action clocks, throw ownership or post-setup actor motion are seeded. Each client
observes every phase for at least four matching ticks, including readiness/carry PAL and
first-person state, airborne detach and final movement/animation recovery.

Steering cycles all four bound W/A/S/D directions. Actual C2S packets reach the server and
native GrabMechanic adds the original .025 horizontal steering acceleration in each direction.
Releasing the final key now sends one neutral packet. At least four measured zero-added-
acceleration samples occur while the real throw is still tracked and rider Y is above83;
landing cleanup cannot satisfy that oracle. This stops further steering, not existing coasting
momentum. The preceding unchanged NeoForge 26.2 JAR reproduces the fault: the rider acknowledges
A released while airborne, no neutral packet is sent, and the server keeps the old [0,1]
input and .025 impulse. The host's phase acknowledgement observes flight, not its peer's keys.
Only GrabInputHandler changes in each shipped archive; physics, payloads, assets and clocks
are unchanged.

The elytra workflow equips a real elytra and presses bound Space before vanilla input sampling.
Passive native command tracing observes vanilla glide start before the mod's original
1.5-view-vector plus .5-up impulse. Both clients observe actual gliding and a second Space
pulse; exactly one request/boost occurs and throw ownership retires. Each actor then reaches
supported ground, clears its own PAL/first-person state and regains actual movement input.
Authoritative server checks confirm both actors grounded/not-gliding and all air maps retired.
After paired flight/repeat proof, final recovery checks each actor locally, permitting a peer
to leave native tracking range only with an observed distant entity-removal callback. Return
to the starting platform is not an elytra requirement; riders can land on ordinary world terrain.

No elytra gameplay correction was made. Retained same-JAR controls distinguish audit setup
problems: END-tick Space was sampled by vanilla a tick later and its command cancelled the
earlier boost; pre-tick Space corrects that order. A four-chunk scene lost the gliding peer
through actual entity-removal packets, so the elytra fixture uses sixteen chunks. Straight
flight and an invalid paired/start-height recovery contract also failed before the final
camera-route/local-recovery fixture. These are explicit fixture changes, not boost fixes.

Fresh exact-artifact suites pass 403 server cases, 176 codec round trips, disabled startup and
eight independent-QTE cases on every target. The first Fabric 26.3 server run passed 402/403,
missing the ordinary front-slap screen-close event; the unchanged retry passed. Its first
elytra run reached full charge but never acknowledged the required airborne stage before
landing, without pressing Space; the unchanged retry completed. Both failures remain retained
and unattributed, not erased by retry success or claimed fixed by the air change.

The strict local `dist/3.1.1-port.2/air-controls-core-matrix.json` retains all six JAR/PAL
installs, both workflows, numerical motion/boost records, actual input sends, exact server XML
sets, preceding-JAR regression, fixture controls and both unresolved misses. Prepared terrain,
initial positions/equipment and camera aim, non-flying Creative actors, programmatic bound
keys/mouse poll and the existing test-only local-space guard are explicit fixtures. This is
not Survival damage/balance, physical OS input, diagonal steering, pixel/audio inspection,
third-observer or lifecycle/overlap certification. Official 1.21.x runtimes were not run.
The base-feature queue above and full goal remain open; the published beta is unchanged.

### Core Human-Shield Combat Checkpoint

All six exact sit-checkpoint JARs pass a new native two-client unarmored Survival workflow:
bound R readiness, real partner interaction, polled LMB shield entry, paired hold_shield/shield
PAL and first-person state through melee/projectile damage, LMB return and R drop. Each phase
has at least four matching client ticks. A manually-triggered native attack by a world-managed,
no-AI helmeted zombie forwards four damage to the shield, leaving carrier/shield health 20/16.
A world-ticked moving arrow then reaches the carrier's collision/damage path and forwards
four more, leaving 20/12. Passive hurtServer-head records distinguish the outer carrier and
nested shield requests; the arrow is still a world-managed projectile in both requests.
Each client's own health packet is checked, not assumed from the other player's health view.

After natural cooldowns, LMB exits shield mode and restores the native carrier mount. A second
ordinary zombie hit now damages only the carrier (16/12); protection does not persist after
exit. R drops the rider, retires grab/shield maps and stand, clears both PAL/first-person roles
and restores actual movement input. No action clocks, grab/shield states or post-setup actor
motion are seeded. Terrain, initial positions, normal difficulty, four-damage NPC attribute,
triggered native attack and directed arrow/weapon stacks are explicit fixtures. This is not
automatic combat AI, physical click/crosshair dispatch or every damage/armor combination.

The first run already passes melee redirection, then fails in test arrow construction:
vanilla rejects an empty firing-weapon stack before spawning any projectile. A normal bow
stack fixes that fixture. A later live thread dump captures vanilla world-space estimation
waiting inside macOS getfsstat. The existing opt-in test-only local-space query avoids global
mount enumeration while retaining the usable-space guard; all final runs use it. Its mixins
are excluded from release JARs, and it does not explain earlier untraced startup stalls.
The 26.3 fixture uses the existing version-aware invulnerability setter for initial setup;
older-target runs used the equivalent direct setter. No gameplay or health oracle changes.

No production change was needed. Both retained official handlers have the same unconditional
living-shield forwarding contract; official 1.21.x runtimes were not executed. Strict local
`dist/3.1.1-port.2/shield-combat-core-matrix.json` pins identical preceding JAR/PAL installs,
paired logs, five ordered native damage requests, fixture/storage negatives and sources.
The identical-artifact 403-case/176-codec/disabled/independent-QTE server checkpoint is inherited,
not rerun or described as new server tests. Shield death/chains, other damage types/directions,
loadouts, lifecycle, physical input and acoustic/pixel checks remain open; so does the full goal.

Run either packaged loader task with `-Ppackaged_shield_input=true`,
`-Pshield_input_label=Shield-combat` and `-Pshield_local_storage=true`, then
`node scripts/collect-shield-progress.mjs --all` after all six native runs.

### Core Sit-Assist Checkpoint

All six local builds pass two native two-client workflows with unarmored Survival actors:
`/sit`, registered raw-F hold/release, paired SITTING/REACH_DOWN and STAND_UP/REACH_PICKUP
PAL playback, role-specific first-person/movement freezes, the unchanged lift/reset clocks,
and original-height/full-health recovery. Both clients observe at least four matching ticks
per phase. The normal workflow also repeats `/sit` and toggles standing again. In the range
control, F release outside the original 1.5-block assist distance clears the helper's reach,
does not start pickup, and preserves sitting until `/sit` exits. No action clocks, sitting or
pickup states, or post-setup motion are seeded. Prepared terrain/positions and a raw-key shim
are fixtures, not physical F dispatch or the vanilla offhand-swap interaction.

The preceding unchanged Fabric 26.2 JAR completes the normal animation but loses sitter
health: the first trace ends at 13/20. A separate passive damage trace records a real FALL
request for five damage at Y81, with fall distance over eight, just after the final scripted
lift. Those are separate runs, not the same damage amount. The correction resets fall
distance only at sitting entry/maintenance, each owned lift teleport and command stand-up.
It adds no damage cancellation, invulnerability, gravity change or health restoration.
Every final normal/range run ends at 20/20 health without damage requests. Both retained
official handlers use the same offset/lift pattern without an explicit fall-distance reset;
this is not an official 1.21.x runtime reproduction.

Four new server cases seed fall debt at native entry/maintenance/toggle boundaries and check
ordinary standing debt/damage as a control. The latter initially lacked vanilla's client-load
acknowledgement on its synthetic connection; adding that acknowledgement makes the native
damage check meaningful. The timed lift itself is covered by the socket workflows, not by
these four immediate server fixtures. Every exact candidate passes 403 installed-server
cases, 176 codec round trips, disabled startup and eight independent-QTE cases.

A native 26.1.2 range attempt rejected instantaneous height before F entry. Its test observer
was registered during mod construction, with no guaranteed maintenance order. The observer
now registers after server startup and logs actual maintenance-before-audit indices; the
original numeric height assertion remains unchanged. All twelve final workflows use that
ordered observer. A separate NeoForge 26.2 attempt stalls before origins/world/audit startup;
the host deadline terminates it. No live thread dump proves its cause. The unchanged JAR
passes on retry; that does not retroactively explain the startup timeout.

Strict local `dist/3.1.1-port.2/sit-core-matrix.json` retains all six JAR/PAL installs, paired
logs, exact server XML sets, source and negative/control evidence. Archive changes from the
Heaven checkpoint are confined to SitHandler; nested-class disassemblies are unchanged apart
from debug metadata. Other abilities' older runtime evidence is not relabelled as current.
Pickup interruption/lifecycle, detached cue ownership, acoustic/pixel output, physical input
and broader parity remain open. This is not final publication or full-goal completion.

Run the normal packaged loader task with `-Ppackaged_sit_input=true` and
`-Psit_input_label=Sit-normal`, or label `Sit-range` plus `-Psit_out_of_range=true`.
Also run installed-server profiles, then `node scripts/collect-sit-progress.mjs --all`
with Java 25 in `JAVA_HOME`.

### Core Heaven-Dap Checkpoint

All six local builds pass actual held-G/W moving charge, the unchanged five-second max-fire
readiness and speed gates, natural Heaven entry, paired Y500 PAL/first-person/temporary flight,
the original 11.5-second return and the full white-overlay phase sequence. Each target runs
twice, starting master volume at 0.375 or zero, with music 0.25. Both original settings are
restored, including remaining muted, and the overlay becomes inactive. Both unarmored Survival
actors remain at 20 health with flight/session/PAL/first-person/input recovery at the final
twenty-second check. No action/readiness/cutscene/overlay clocks, motion, flight or Heaven
session states are seeded. Granted vanilla Speed-8, its removal at distance ten, prepared
runway and no-grief mode are explicit fixtures, not earned-speed or destructive-terrain proof.

The unchanged preceding JAR already enters Heaven naturally and plays the real cutscene.
Its normal tier-5 impact midpoint is feet height plus 0.5, but HeavenCrater assumes a hand
point 1.4 blocks above the feet. Both actors return inside the intact grass floor at Y80,
then fall to the native lower ground and die. The command's plus-1.4 anchor would hide this
natural-path defect. Four direct helper cases isolate it: ordinary-impact and carved-floor
height calculations fail on the old JAR; command-hand and airborne-surface controls pass.
The correction derives the feet height from actual participants, retaining the existing
surface clamp and crater-depth calculation. Native final returns are supported air at Y81,
not a new immunity, health restore or terrain mutation.

Two other native negatives are independent of that return-height defect: the zero-opacity
DONE overlay stays active, and the delayed restore packet forces the master setting to one.
DONE now retires and restores its owned sound snapshot; the existing restore packet invokes
the same idempotent restore instead of setting 100 percent volume. The original phase timings,
packet formats, animation assets and server cutscene scheduling remain unchanged. Both retained
official overlays have the unfinished DONE pattern; retained NeoForge has the force-one
receiver. Modern official Fabric does not register that receiver, although its server still
sends the restore packet. These are retained-source comparisons, not official-runtime tests.

The first test's high-speed stop overshoots the partner before paired release. A later
Fabric trace has a valid first release at feet distance 0.70465, then coasts to 0.64028 by the
second, outside the unchanged facing-hand overlap band. Those are retained fixture controls,
not reasons to widen reach or matching windows. The final fixture stops at distance 2.7 and
waits for measured native walking inertia below 0.03 before release. Separately, the new
observer was initially registered as a common mixin and linked its client audit class on a
Fabric dedicated server, producing 27 charge-release failures. Moving that test-only observer
to the client list restores the same unchanged production JAR's complete dedicated suite.
The retained log/XML/source distinguish this harness error from a shipped client dependency.

Every exact candidate passes 399 installed-server cases, 176 codec round trips, disabled
startup and eight independent-QTE cases. Strict local `dist/3.1.1-port.2/heaven-core-matrix.json`
retains all six artifact/PAL installs, paired normal/muted logs, exact XML sets, source,
native/helper negatives and fixture controls. Production archive changes from the preceding
combo checkpoint are confined to HeavenCrater and the two Heaven client classes; nested-class
disassemblies differ only in debug metadata. No other feature's older runtime checkpoint is
relabelled as current. Default destructive terrain, other loadouts, repeat/lifecycle/overlap,
natural enableHeavenDap gating, cancellation and physical/acoustic/pixel checks remain open.
Source inspection currently finds enableHeavenDap guarding command registration, not the
natural charged-dap branches; that standard configuration path needs a separate check.

Run the normal packaged loader task with `-Ppackaged_heaven_input=true` and
`-Pheaven_input_label=Heaven-normal`, or label `Heaven-muted` plus `-Pheaven_muted=true`.
Also run installed-server profiles, then `node scripts/collect-heaven-progress.mjs --all`
with Java 25 in `JAVA_HOME`. This is a scoped local checkpoint, not final publication.

### Core Dap-Combo Chain Checkpoint

All six local builds pass stationary actual bound-G charge and naturally staggered release,
outside the 200ms clean window but inside the original 500ms partner window. The native
ordinary tier-3 callback starts the chain; no action/session/animation clocks or states are
seeded. Two button-RNG fixtures select G first or H first, covering both rapid-button variants.
Both clients send the real G/H edges, observe extend roles, shared rapid animation and at
least four finale ticks, then clear QTE, freeze, PAL and first-person state and recover native
movement input. A separate no-input control reaches the normal stage-0 timeout and recovers.
Actors are Creative with prepared terrain; no-grief mode is selected, not Survival balance.

A native G-first negative proves the initial bound press sends `FlairPressPayload`, not
`QTEButtonPressPayload`, while the first combo prompt overlaps the post-dap flair window.
The intermediate client-only correction sends QTE correctly but still times out: the server
router consumes G as flair first. The final correction gives active QTE input client priority,
suppresses the duplicate raw-input flair send and routes active DapComboChain input ahead of
flair on the server. Two registered-router fixtures fail against the retained preceding JAR;
first-H, ordinary flair and disabled-combo controls pass. Rapid counts and stage timings do
not change. The original default differed: retained NeoForge disables chains, modern Fabric
enables them. At the user's request, new configs now default true; explicit existing false
is not migrated or overwritten. A constructor/Gson regression verifies both choices, and
native launch configs select only no-grief mode, relying on the real new combo default.

An initial fixed Fabric H-first attempt misses entry without release tracing and remains
unclassified. A separate traced attempt samples its simulated guest key release 877ms after
the deadline and reaches the server 1186ms after the first release, correctly outside the
unchanged 500ms matching window. Input-activity notifications alone do not prevent that late
sample. The audit now waits for 20 consecutive normally spaced charged ticks before the
timed sequence; it still requires actual default-window success and does not shift action
clocks. This is fixture readiness, not a gameplay timing fix or attribution of the first
untraced miss. One NeoForge host also stalls at early loader/datafixer bootstrap before mod
origin checks or audit startup; the runner terminates it and an unchanged retry passes.
Its startup log is retained without a thread-dump/cause claim.

Each exact artifact passes 395 installed-server cases, 176 codec round trips, disabled startup
and eight independent-QTE cases. `dist/3.1.1-port.2/dap-combo-core-matrix.json` strictly retains
all six JAR/PAL installs, paired G/H/timeout logs, exact XML sets, source, native/router
negatives and the separate timing/startup diagnostics. Production changes from the fall-dap
checkpoint are confined to the config default and three client/server routing classes;
nested-class disassemblies are unchanged apart from debug metadata. No assets, packet formats,
damage balance, rapid counts or animation/QTE timing change. Survival balance, wrong/one-sided
input, repeated/lifecycle/overlap and physical/acoustic/pixel checks remain separate. The
otherwise uncalled PerfectDapComboHandler entry is not certified by this reachable chain.

Use the normal packaged loader init script with `-Ppackaged_dapcombo_input=true`,
`-Pdapcombo_input_label=DapCombo-g -Pdapcombo_seed=4096` for G first, label `DapCombo-h` and
seed `0` for H first, or label `DapCombo-timeout`, seed `4096` and `-Pdapcombo_timeout=true`.
Run installed-server profiles too, then `node scripts/collect-dap-combo-progress.mjs --all`
with Java 25 in `JAVA_HOME`. This is another scoped local checkpoint, not final publication.

### Core Fall-Dap And Squash Checkpoint

All six local builds pass native held-G charge and W walk-off, natural falling/20-block and
750ms readiness, both-client fall-start/falling/squash PAL, real Survival victim damage,
main/offhand/helmet drops and the original Slowness/Jump Boost/Nausea amplifiers. Each hit run
waits the full 25-second wall-clock squash expiry and checks raw server-state removal,
client animation/first-person retirement and recovered input. Separate out-of-range controls
land without a hit, restore ordinary charge and then recover on release. No action clocks,
falling motion or squash state are seeded. The attacker is non-flying Creative, victim food
is six to prevent natural healing, and terrain/starting inventory are prepared. Survival
attacker fall damage and broader balance/lifecycle paths remain unverified.

The initial audits incorrectly required ten remaining health despite the helmet's same-tick
armor mitigation and required the remote attacker's client to have owner-only victim effect
packets. Passive damage-request observation plus native `CombatRules` correctly predicts
10.16 health from the original ten base damage. Effect assertions remain on the victim's
client/server; both clients still verify squash PAL/health. Complete hit/expiry and miss
controls pass on the unchanged preceding NeoForge 26.2 JAR. No movement-getter, charge cleanup,
damage, animation asset, payload or expiry-timing rewrite was needed for those passing paths.

Both retained official FallDapHandler variants query only the current feet-height band.
Eight new two-tick server fixtures reproduce two missed contacts: vertical and diagonal
descending segments cross the original circular target band between samples. The old JAR
fails those two only; endpoint, circular range, rising and landing/cleanup history controls
pass. The local correction clips the descent segment to the unchanged 0.5-to-3-block band
and checks closest horizontal approach within the original radius three. History retires on
landing, cleanup or squash. An earlier sparse native miss is retained without direct
attribution to its exact skipped tick. The final natural positive runs hit within the old
endpoint band; the seeded two-tick regressions separately establish the added sweep behavior.

Each exact artifact passes 389 installed-server cases, 176 codec round trips, disabled startup
and eight independent-QTE cases. The strict local `dist/3.1.1-port.2/fall-dap-core-matrix.json`
retains all six artifacts/PAL installs, XML case sets, paired logs, unchanged controls,
negative crossing cases and source. Production archive changes are confined to FallDapHandler;
nested payload/state disassemblies are unchanged apart from debug metadata. Programmatic binds
are not physical-key or acoustic/pixel certification. Other abilities' older checkpoints retain
their original scope; the published beta and overall completion status are unchanged.

Reproduce with `verifyPackaged -I scripts/verify-packaged.gradle` on NeoForge, or
`verifyPackaged -x runGameTest -I ../scripts/verify-fabric-packaged.gradle` from `fabric/`.
Add `-Ptarget_minecraft=<version> -Ppackaged_falldap_input=true` and label
`-Pfalldap_input_label=FallDap-hit`; the separate control uses
`-Pfalldap_input_label=FallDap-miss -Pfalldap_miss=true`. Run installed-server profiles too,
then `node scripts/collect-fall-dap-progress.mjs --all` with Java 25 in `JAVA_HOME`.

The local development version is now `3.1.1-port.2`. It includes the modern huddle yaw packet
and NeoForge protocol version 5. Both 26.2 loaders pass a three-client actual-entry/join,
accepted-break/reward and settled-recovery control with correctly aligned cameras. Active
nonfinite and post-end stale yaw packets are rejected. Exact producers, installations,
captures and runner results are frozen locally in `dist/3.1.1-port.2/huddle-yaw-progress.json`.
That checkpoint predates the membership and fire-input changes below and is not a six-target
or full-runtime result.

Thirteen new seeded server membership cases reproduced nine huddle defects: intragroup damage,
founder death/offline/cleanup, offline joiners and retained departing-member input/glide state.
Modern membership pruning and friendly-fire protection are now ported while retaining explicit
server arguments instead of upstream's global server reference. Both founder ordinals retain
two survivors; dropping below two retires the session. NeoForge 26.2 passes all thirteen new
cases within 341 installed-server tests, 176 codec round trips and both startup profiles.
The exact huddle-only checkpoint is `dist/3.1.1-port.2/huddle-membership-neoforge262.json`.
These are seeded membership fixtures, not native death/disconnect playthroughs or new balance
certification. Huddle reward scaling remains unchanged pending the separate balance choice.

The keybind audit exposed a core fire-combo input gap: unlike modern official Fabric's client
initializer, this port did not call `FireComboClientHandler.register()`. A two-native-client
negative enters the real fire-dap API, receives both normal follow-up windows and pulses the
bound input, but never transitions into the combo. No follow-up clocks are seeded; raw key
polls use a test-only shim, not physical keyboard events. The exact producer/logs are retained
in `dist/3.1.1-port.2/fire-input-red.json`. The missing registration is now restored locally.

Passive, bounded observations then reproduced accepted C2S input followed by missing remote
PAL playback when native player tracking was lost. A further fixture control observed an actor
falling on the client before the teleported arena terrain loaded. The probe now waits for actual
terrain, final landing and ten consecutive grounded ticks on both clients before entry. Both
26.2 loaders pass quiet rebound-K controls, both PAL role tracks and movement recovery with no
actor tracking losses on unchanged pre-motion binaries. The frozen checkpoint is
`dist/3.1.1-port.2/fire-input-grounded-progress.json`. This explains the instrumented fixture
failure; it does not prove the cause of earlier uninstrumented failures or implement generic
mid-animation tracking replay. No gameplay window or animation assertion was weakened.

A separate natural walking/held-G negative exposed a production 26.x movement bug: after
4492ms and over nineteen blocks of actual movement per actor, fire charge remained zero for
both. Server impulse velocity had zero horizontal components despite accepted player movement.
`ChargedDapHandler` now uses vanilla `ServerPlayer.getKnownMovement()` instead of impulse
`getDeltaMovement()`. Four independent direct cases (walking, stationary, accepted movement
over impulse, mounted delegation) fail on the former installable JAR and pass on the candidate.
This is a local 26.x API adaptation, not proof that official 1.21.x walking is broken.

Both 26.2 loaders now pass actual vanilla walking and bound-G charging, natural tier-5 release
at contact, timed G follow-up, both actual PAL role tracks, first-person/movement recovery and
zero actor tracking losses. No charge/fire/QTE/animation clocks or velocities are seeded.
Both exact producers also pass 345 installed-server cases, 176 codec round trips, disabled
startup and eight independent-QTE cases. The strict frozen checkpoint is
`dist/3.1.1-port.2/fire-moving-progress.json`, retaining negative evidence, exact installations
and changed-class scope. Programmatic binds/raw-poll shims are not physical keyboard tests.
All six moving-fire candidates pass release compilation/packaging and shared test compilation.
The 26.3 test-only key type and removed-entity getter adaptations use the existing input adapter
and a test-only field accessor. These hooks are excluded from the release JARs. Fresh natural
workflows on the other four profiles, cancellation/timeout/overlap, acoustic output and full
mounted fire/Heaven remain open.

### Fire And Hug Cross-Version Follow-Up

All six completed Survival-checkpoint artifacts now pass natural moving-fire and sustained-hug
flows. No production code is changed for this follow-up. The earlier 26.2 fire/hug reports keep
their original scope and artifacts; these fresh runs close the four missing live profiles.

A first NeoForge 26.1.2 hug attempt times out before entry, with both clients/server still
ready. Its logs do not capture input edges, so that original miss is not causally attributed.
An unchanged-binary passive trace control completes the full hug and shows a narrow boundary
between the audit's scheduled R release and its next Shift hold. A separate 240ms actual-R
pulse reproduces the audit defect: phase 2 begins before R is released, then that scheduled
release clears Shift after only 100-148ms instead of the required one second. This is an
independent key-driver reproduction, not proof of the first untraced miss's cause.

The audit now waits for actual R release before advancing to Shift. The same 240ms R-hold
control completes native entry, the sustained 6500ms paired hug/regeneration and Shift/R exit
with both-client PAL, first-person and movement recovery. No gameplay clocks, sessions,
watchdog, animations or timing assertions are changed. A separate first long-R diagnostic
fails during terrain preflight before any key input; it is retained without attribution and
is not the timing reproduction. The raw local negatives are `core-hug-entry-negative.json`
and `core-hug-timing-negative.json` under `dist/3.1.1-port.2/`.

A later detailed hug preflight negative records native input still blocked while the client
is not grounded, before any R input. The fire driver has the same early movement assertion.
Terrain-only phase -4 now checks arrival, not gameplay input; movement validation remains
mandatory at the existing ten-grounded-tick preflight and every interaction phase. Fire's
terrain-only response explicitly reports movementChecked=false. No movement lock is cleared
or bypassed, no positioning/gameplay clocks change, and the exact native cause of the transient
startup input block is not attributed. Both negatives are retained separately as
`core-hug-preflight-negative.json` and `core-fire-preflight-negative.json`.

The final strict report is `dist/3.1.1-port.2/core-fire-hug-matrix.json`: six actual walking/G
charge, natural tier-5 release and timed follow-up workflows; six default-120ms-R/Shift hug
entry, 6500ms sustained regeneration-effect loop and Shift/R exit workflows; and the corrected
240ms-R control on NeoForge 26.1.2. Both clients verify actual PAL roles, first-person state,
movement locks/recovery and zero tracking losses. Every hug's phase-2 input starts after actual
R release. The collector validates exact installable JAR/PAL hashes and rejects any production
archive change from the six-target Survival/381-case/176-codec checkpoint.

This closes the missing four live fire/hug target runs without changing gameplay to fit the
audit. Prepared creative terrain/actors, programmatic binds and raw-input shims are fixtures;
Survival healing/damage, mounted fire/Heaven, timeouts/overlaps, broader lifecycle/observer,
physical key and acoustic/pixel validation remain separate. The published beta is unchanged
and the overall goal remains open.

### Core High-Five Checkpoint

Both 26.2 loaders pass ordinary paired high-five contact through the actual bound-H handler,
natural recovery without taking the follow-up, repeat entry without resetting cooldowns, and
the real timed two-player H combo. Both native clients observe both PAL clips, first-person
state, ordinary unlocked movement, combo-locked movement and full recovery with no actor
tracking losses. No contact/combo/session/animation clocks are seeded. No production high-five
code changed for this checkpoint. Exact producers and logs are frozen locally in
`dist/3.1.1-port.2/highfive-input-progress.json`; they precede the hug refresh below.
Physical keys, fast/mixed/explosive and passing variants, ready-five, fake-outs, one-sided/missed
combos and interruptions are not certified by this ordinary/combo workflow.

### Moving High-Five Follow-Up

A native moving explosive-tier negative records over 15.7 blocks/second of accepted movement,
but zero in high-five speed history and tier 2 instead of tier 3. High-five speed recording now
uses `ServerPlayer.getKnownMovement()`, matching the earlier fire-charge adaptation. Three
independent native-tick fixtures (walking, stationary impulse, mounted delegation) fail against
the former installable Fabric JAR and pass on the corrected candidates. These direct fixtures
seed movement fields independently; the actual contact workflows do not seed launch motion.

A separate bounded passive sprint trace observes a dedicated server hit callback sending
ordinary animation ordinal 20 back to the server. After authoritative fast ordinal 112 arrives,
the echoed ordinal 20 replaces the partner's fast PAL clip with the ordinary clip. The four
dedicated high-five playback helpers now update local animation state without sending it back.
Existing animation locks, first-person playback and animation ordinals remain unchanged. A
test-only callback guard fails on any animation echo during native playback.

All six loader/version profiles now pass ordinary tier 0, moving/stationary tier 1, paired
sprint tier 2 and explosive tier 3 contacts. Ordinary workflows also cover repeat H entry and
the real two-player timed H combo. Both clients verify their local state, both actual PAL
clips, first-person state, movement locks and full recovery with zero actor tracking losses.
The explosive threshold fixture uses a vanilla Speed effect with amplifier 8. Actors are
creative, with prepared terrain and initial positions; bound H and vanilla movement/sprint
are programmatic, not physical keyboard events. Contact/combo/animation clocks are not seeded.
Each exact candidate passes 351 installed-server cases, 176 codec round trips, disabled startup
and eight independent-QTE cases. The strict frozen matrix is
`dist/3.1.1-port.2/highfive-motion-matrix.json`; raw evidence remains local and unpublished.

Earlier uninstrumented sprint and timed-combo misses remain unclassified. The later passive
trace independently demonstrates the animation echo, not the cause of every prior miss. An
unchanged short-pulse combo control passes with input tracing. The final fixture waits for
native sampled press/release edges without extending gameplay windows. A terrain-only
preflight assertion was also separated from the existing ten-grounded-tick input-readiness
gate; active/recovered movement assertions remain unchanged. Passing, ready-five, fake-outs,
one-sided/missed combos, lifecycle overlaps and acoustic output remain separate work. This is
a focused six-target high-five checkpoint, not new certification of every other ability.

### Core Ready-Five Completion

Ready-five is the short R-ready/H interaction, including its airborne branch. Actual bound R/H
and vanilla jump input now pass grounded contact, airborne contact, impact delivery, repeat
entry after the natural cooldown, return to readiness and final R exit on all six targets.
Both clients verify both PAL clips, first-person state, ordinary movement and full input-state
recovery. No action/session/animation clocks or jump velocities are seeded.

The former binary completes a normal round, but an actual early R cancellation still receives
the old impact and repositioning. Twelve isolated direct pairing cases produce eleven failures
on that binary, with completion passing: cleanup, pose changes, stale readiness, replacement
visuals/actors, absent/dead/spectator actors, mounts and re-entry leave delayed work alive.
The local fix replaces detached ready-five threads with a pair-owned server-tick sequence.
It checks current player/world/pose/animation ownership and retires both roles together.
The original 170/420/500/667ms cues, motion constants and 300ms cooldown are retained.

A stronger native check also exposes ordinary raised-hand prediction surviving the ready-five
handoff. Consumed ready-five H now calls the existing ordinary-hand cleanup/acknowledgement.
The suite adds runtime-disable and ordinary-to-ready handoff checks, giving fourteen new cases
within 365 installed-server tests per target. All six also pass 176 codec round trips, disabled
startup and eight independent-QTE cases. The strict collector checks exact JAR/PAL installs,
XML case sets and narrow changed-class scope. Packet codecs and animation ordinals are stable;
the shared animation-state accessor only gains public visibility.

All six native R-cancel controls end readiness before the 420ms impact, at 100-199ms, then
remain fully recovered beyond the former cue deadlines with zero server/client impacts and
no delayed horizontal movement. The frozen local matrix is
`dist/3.1.1-port.2/readyfive-matrix.json`. These changes are not in the published beta.

Fixture findings remain separate: nearby impact broadcasts required serialized direct cases;
an observer initially loaded a client class on a dedicated server and is now client-process-only.
Passive traces also measure native H dispatch gaps exceeding the unchanged 400ms pairing rule.
Final injected keys notify vanilla input activity; repeat entry waits for real server cooldown
retirement. The concurrent windows use 60 FPS with VSync off. One NeoForge 26.2 airborne
attempt correctly expires outside the pairing window and retries through genuine H input,
without cleanup, repositioning or clock resets; the other seventeen workflows need no retry.
An earlier uninstrumented repeat miss remains unclassified, and AFK is not established as the
cause of the measured stalls. Physical keyboard dispatch, acoustic/pixel-level effects and
broader lifecycle/overlap playthroughs remain separate checks. The next priority is the remaining
base controls and interactions, not additional rare ready-five cases.

### Core Spin And Ground-Pound Checkpoint

All six loader/version candidates now pass three separate eight-phase two-native-client
workflows: ordinary glide/release/landing, normal ground pound, and helicopter pickup/launch
followed by the shared mega dive. Actual bound R, native partner interaction, the default
mouse-charge duration and bound Shift drive the actions. No launch motion, mounts or action
clocks are seeded. The arena, initial positions/aim, creative players and a nearby ordinary
impact animal are fixtures; no-grief mode is explicitly enabled for the floor check.

The unchanged preceding JAR already caps actual descending movement during ordinary spin.
Its natural glide control passes; SpinHandler and its physics are deliberately unchanged.
Normal pound performs damage, but both clients miss landing playback. A passive trace records
landing animation 66 followed by GrabMechanic pose/animation NONE in the same server tick.
The helicopter control naturally picks up and launches both players above Y=100, but release
sends stop-spin first, detaching the rider before the dive. Its trace also records the old
throw timeout clearing the active dive after the longer helicopter flight.

Helicopter release now sends the dive request without the preceding stop request, allowing
the existing server stopSpinKeepRider path to own the handoff. Ground-pound impact retires the
thrown pose before broadcasting landing playback. GrabMechanic respects active dive and the
existing 500ms landing interval, while retaining ordinary throw landing effects and cleanup.
On all six exact candidates, both clients see dive/landing PAL, at least four landing ticks,
the actual final grounded positions, no passenger/pose/first-person leftovers and restored
native input. The helicopter passenger link is checked throughout the server dive and on
both clients, then detached at impact. Nearby-animal damage/impulse and the no-grief floor
check pass in both normal and mega branches. Impact strength and animation assets are unchanged.

Four direct server fixtures add collision/height/timeout controls around actual queued throw
tracking. The initial fixture waited only four ticks, before the existing ten-flight-tick
landing gate, invalidating its ordinary/expired controls. It now waits fourteen ticks; no
gameplay threshold changes. On the preceding packaged JAR, landing and dive-timeout cases fail
while ordinary and expired controls pass (369 passes/two failures among 371). The candidate
passes these cases. These seeded collision/height/timeout fixtures are not native playthroughs.

Cross-version validation then exposed a mounted/ready-animation mismatch on Fabric 26.1.2:
the real mount/poses are correct, but the passenger client keeps the carrier's ready-idle PAL.
Two unchanged-binary diagnostic controls pass, including a four-tick delayed natural acceptance.
A separate controlled probe holds an actually emitted ready-idle client message until after
the native mount, then forwards it unchanged. The server relays it despite GRAB_HOLDING and
the real remote animation is overwritten. Only message delivery is delayed; no action or
gameplay clock is fabricated. This independently proves a failure mechanism, not the cause
of every earlier untraced miss. The first mismatch remains unclassified.

PoseNetworking now rejects these two ready-animation frames when the pose is no longer
GRAB_READY, outside the pre-existing huddle correction branch. Two mounted/dropped receiver
cases fail on the pre-guard candidate; valid-ready and unrelated-animation controls pass.
The guarded candidate passes the same delayed real-message probe and complete native flow.
All six final artifacts pass 374 installed-server cases, 176 codec round trips, disabled
startup and eight independent-QTE cases. Each also passes all three native workflows.

The strict local report is `dist/3.1.1-port.2/spin-pound-core-matrix.json`, retaining negatives,
controls, exact installed archives, XML and logs. Compared with the clap checkpoint, only
GrabInputHandler, GrabMechanic, GroundPoundHandler and PoseNetworking change behavior; changed
nested-class entries have identical javap instructions/signatures and differ only in debug
metadata. Assets, packet layouts and animation ordinals stay unchanged. Test hooks are not
packaged into release JARs. Programmatic binds and a raw-mouse-poll shim are not physical OS
input. Survival participant outcomes/damage balance, terrain-destructive settings, water,
fire/elytra combinations, repeated entry, rider escape, other lifecycle/ability overlaps,
additional observers and acoustic/pixel output remain separate checks. Raw evidence remains
local and the published port.1 beta is unchanged. The full port goal remains open.

### Survival Spin And Rider Protection

The unchanged creative-checkpoint NeoForge 26.2 JAR passes natural Survival glide and normal
pound controls, but the actual helicopter rider dies at the shared mega impact. Passive damage
observations record both the direct player hit and player explosion; the spinner remains at
20 health. These amounts are damage requests before mitigation, not a sum of applied damage.
Both retained official GroundPoundHandler sources also include the rider in their impact;
the official runtimes were not executed for this comparison. The user explicitly chose to
protect the helicopter rider, so this is an approved local behavior change, not an upstream fix.

Impact now carries the existing pending-rider UUID through detachment, excludes that UUID from
the direct area hit, and supplies an entity-based explosion calculator that excludes only that
rider from damage and knockback. Everyone else delegates to vanilla behavior. Ordinary impacts
retain the default calculator; damage coefficients, radius, terrain setting, spin physics,
packet layouts and animation ordinals remain unchanged. There is no immunity flag, potion,
health restoration or protection timer in production code.

Four new world-managed damage-target fixtures cover rider safety, ordinary nearby damage,
unrelated later damage and a later impact without the rider marker. Three fail on the old JAR,
while the ordinary control and preceding 374 cases pass. Both initial impact-only 26.2 builds pass the corrected
378-case installed-server suite, 176 codecs, disabled startup and independent-QTE profile.
The initial corrected NeoForge 26.2 native Survival workflows pass all three modes: normal
and mega finish at 20/20; ordinary glide retains measured vanilla fall damage. This is not
general fall-damage immunity. Those candidates precede the active-dive guard below.

The initial corrected Fabric 26.2 mega workflow also retains 20/20 immediately after impact,
but its rider detaches at Y=85.67 and later takes one point of native fall damage on the Y=81
floor. A first collector expectation that both must still have 20 at final landing was too
broad for the approved impact-only protection. The collector still requires immediate 20/20
and rejects every impact damage request; only a separately logged native rider fall after
that observation may reduce final health. Both participants must remain alive and recover.
No post-detachment fall-damage rule or fixture outcome is changed for this collector correction.

Cross-version validation then finds a different case on NeoForge 26.1.2: vanilla fall damage
hits both still-participating players before executeImpact, leaving them at 19/19 despite the
handler's per-tick fallDistance reset. The native negative is retained in
`spin-survival-active-fall-native-negative.json`. An unchanged-binary run with passive damage
stack observations passes, so native reproduction is timing-dependent. Three direct registered
allow-damage fixtures isolate active diver, actual mounted pending rider and ordinary fall.
The first two fail before the correction; the ordinary control and existing 378 cases pass.

The current GroundPoundHandler now rejects only FALL damage while the player is in its diving
set, or is actually mounted on that diver with the matching pending shared-rider UUID. It
does not suppress other damage, nor fall damage after detachment or dive completion. The
regression cases retain those positive controls. All six final loader/version artifacts now
pass 381 installed-server cases, 176 codec round trips, disabled startup and eight independent
QTE cases. Each passes three eight-phase two-native-client Survival workflows. Normal and mega
pounds finish at 20/20 in these final runs; ordinary glide finishes at 20/10 with a real native
fall-damage request. Both-client dive/landing PAL, mounted shared dive, nearby-animal damage/
impulse, no-grief floor and final passenger/pose/first-person/control recovery are checked.

The strict local report is `dist/3.1.1-port.2/spin-survival-core-matrix.json`. It retains all six
exact JAR/PAL installs, health observations, native logs, exact XML sets and the separate old
negatives/unchanged trace control. Only GroundPoundHandler and its new rider-safe calculator
change production behavior relative to the preceding creative spin/pound checkpoint. Existing
nested payloads have unchanged javap instructions/signatures; all other archive entries,
including SpinHandler, assets and animation ordinals, are unchanged. Test hooks are not
packaged into release JARs. The earlier partial results remain historical, not substituted
for this fresh six-target evidence.

The first Fabric Survival attempt instead stops during setup, before any interaction. Its
copied visual-test save has Entity Invulnerable=true, set by ClientVerification; changing game
mode does not clear this separate flag. The Survival fixture now explicitly disables that
flag at initial setup and retains its no-invulnerability assertion. No production code changes
for this diagnostic. Native NBT inspection and the failed logs are retained locally in
`dist/3.1.1-port.2/spin-survival-fixture-negative.json`; the actual rider-death and three-case
server negatives are in `spin-survival-baseline.json` and `spin-survival-server-negative.json`.

All Survival actors start unarmored at 20 health with no effects or absorption, full food, and
no general/ability invulnerability. Health is observed, not forced, after setup. The same real
R/native-interaction/default mouse-charge/Shift flows and no-grief arena from the creative
checkpoint are used. Native action clocks, launch motion and mounts are not seeded. Broader
terrain-destructive, water/fire/elytra, lifecycle and other-ability checks remain separate;
this fix does not certify every gameplay feature or change the published port.1 beta.

### Core Clap And Todo Checkpoint

The retained modern official Fabric source rejects busy clap requests through KickHandler;
the older official NeoForge variant and this port only excluded carrying and hand spin. On
the preceding installable NeoForge 26.2 JAR, the registered-receiver idle control passes but
clap incorrectly overwrites GRAB_READY. That negative has 366 passes and one failure. The
local server now adds the modern busy guard while retaining the existing hand-spin exclusion.

All six loader/version candidates pass a two-native-client, seventeen-phase workflow using
the actual bound V handler. Natural gaps select all three tiers, both clients observe the
PAL clips, and passive observations verify the original five/three/two-tick delayed effects.
Nearby simultaneous V inputs select synchronized effects. A live, ordinarily ticking cow
receives the strong clap's outward/upward impulse and actually moves away. Gameplay tier
thresholds, sync range/window, animal behavior, sounds and animation resources are unchanged.

The same clients receive a granted Todo effect as a prerequisite, then use the native eye ray
and actual V request to exchange grounded player positions. Holding right-click through the
original client polling path stores a first player target; a second aimed V swaps that player
and a native armor stand, leaving the caster in place. Both clients observe the exchanged
positions, PAL and first-person recovery. The original server selection is consumed and
right-click state is released. No action clocks, target map entries or swap results are seeded.
This is not proof of earning Todo or executing its airborne slide/kick/reward loop.

Fixture diagnostics remain separate from gameplay fixes. A passive removal trace reproduces
an early cow unloading to chunk before the arena settles. Moving creation after terrain and
grounded readiness fixes that setup. A NoAI control receives the correct impulse but does
not demonstrate displacement; the final fixture uses an ordinary live cow. A Fabric 26.3
run completes claps but reaches Todo with yaw -24.345455 instead of the intended -90 and its
native ray misses. The final fixture explicitly maintains local aim and waits before swapping;
the source of the earlier yaw drift is not independently attributed. No ray or swap assertion
is relaxed, and none of these fixture changes modifies production animal/targeting behavior.

The strict local matrix is `dist/3.1.1-port.2/clap-core-matrix.json`. It retains the busy-guard
negative, fixture diagnostics, exact installed archives and native/server logs. Each exact
candidate passes 367 installed-server cases, 176 codec round trips, disabled startup and eight
independent-QTE cases. Only ClapHandler changes against the Mario checkpoint's release JARs;
both clap payloads and animation ordinals remain unchanged. Test hooks are excluded from
release archives. Prepared arena/entities/effect/aim, programmatic key mappings and a raw-RMB
poll shim are used, not physical OS input. Target misses/obstacles, earned Todo/airborne attacks,
other ability/lifecycle combinations and acoustic/pixel output remain separate checks. Raw
evidence stays local; the published port.1 beta is unchanged and the overall goal remains open.

### Core Mario-Jump Checkpoint

All six targets now pass two natural W/Space head bounces, the jumper's jumpmario and partner's
pop PAL tracks observed by both clients, actual rise above the starting ledge, landing and
normal state recovery. Repeat entry retains the real cooldown record: the fixture repositions
the actors between attempts but does not clean action state or reset the cooldown. A separate
two-attempt out-of-range control sends no Mario requests and launches neither player. The
fixture uses a prepared ledge, creative partner and unarmored survival jumper; bounce motion
and action/animation clocks are not seeded. Input uses vanilla key mappings, not physical OS events.

The preceding binary already completes both bounces and animation roles, but native observers
measure accepted horizontal movement of approximately 0.14868 blocks/tick being replaced by
zero at each launch. The old server impulse field has zero horizontal motion during ordinary
client-driven walking. MarioJumpHandler now preserves getKnownMovement() horizontal components
while retaining the original 0.68 vertical launch, 500ms cooldown and 500/417ms role durations.
Retained official sources use the old getter; this is a reproduced local 26.x adaptation,
not a claim that official 1.21.x runtimes were tested.

The frozen local `dist/3.1.1-port.2/mario-core-matrix.json` checks twelve paired workflows,
exact installed JAR/PAL hashes, the two real accepted/applied motion samples per bounce run,
both clients' complete ordered phases, 365 installed-server cases and 176 codec round trips
per target, disabled startup and eight independent-QTE cases. Only MarioJumpHandler executable
code changes; its nested request's debug metadata can also move. Javap verifies the same request
codec and animation ordinals, and all other packaged classes/assets are unchanged from the
fall-catch checkpoint. These changes remain outside the published beta.

A separate instrumented test control proves END-tick injected Space is consumed before the
player enters the head window: its native check runs at Y83.53584 while the partner's head is
Y82.77. START-tick input allows ordinary player movement first and the actual check succeeds at
Y83.23152. Neither production geometry nor timing limits were widened. The earlier untraced
timeout remains separately retained rather than independently attributed to that control.
Both windows use the existing 60-FPS/VSync-off fixture settings; phase messages mark vanilla
input activity to avoid throttling the passive observer. This is not a gameplay/performance fix.
Other directions, sprint/throw/mount overlaps, exact fall-damage balance, lifecycle and
acoustic/pixel-level output remain broader checks. Remaining base co-op interactions stay first.

### Core Fall-Catch Checkpoint

All six targets now pass actual R readiness, vanilla-forward movement off a prepared ledge,
native falling contact, fall-damage prevention, catch PAL observed on both clients and normal
first-person/state recovery. Each has an unready control using the same ledge: minimum health
falls from 20 to 11 without readiness, but remains 20 when caught. The server observes over ten
blocks of accumulated falling before contact; neither fall motion nor damage is injected.
The fixture starts a creative catcher and an unarmored survival falling player in a prepared
arena. R/W are programmatic bound-key/vanilla-key mapping input, not physical OS events.

The preceding binary already prevents damage, but a passive native trace shows catch playback
immediately followed by the readiness-reset pose clearing it. Sending pose NONE before the
catch payload restores the animation on both clients. That order-only control then exposes
the second defect: CATCHING and local first-person mode never retire after the PAL clip ends.
Catch now starts the existing animation clock and completes at 28 ticks, the first whole tick
after the unchanged catch.json clip's 1.375 seconds. Range, ready/cooldown rules, fall-damage
prevention, packet formats and animation ordinals are unchanged. Both preceding failures and
the passing unready baseline are retained locally.

The frozen local `dist/3.1.1-port.2/fallcatch-core-matrix.json` checks twelve successful paired
native workflows, exact JAR/PAL installs, 365 installed-server cases and 176 codec round trips
per target, disabled startup and eight independent-QTE cases. Both clients observe at least four
catch-playback ticks and later return to NONE with no first-person mode. Successful catches
retire readiness without a miss cooldown. Only FallCatchHandler and CoopAnimationHandler source
changes; its generated switch table and enum debug metadata also change, while javap confirms
stable external payloads/ordinals. These changes remain outside the published beta.

Retained official sources have the same packet order and missing catch completion pattern;
this is not an official-runtime or new live-catalog check. Separately, the control inventory
confirms legacy DapHoldHandler entry/hold input is dormant in both inspected official builds
and here. The active face-to-face G hold loop is a different interaction. No new legacy entry
mode was invented as part of this catch fix. Other fall heights, range misses, interruptions,
real lifecycle/ability overlaps and acoustic/pixel-level output remain broader checks. The next
priority stays the remaining base co-op interactions.

### Official Catalog Refresh

The December 11 live Modrinth API refresh still contains twenty version IDs and no new release
or changed file identities/hashes, loader/Minecraft tags, release types or publication dates
against the retained December 4 catalog. JSON object-key ordering alone is not a metadata change;
the recheck script now optionally compares a prior raw catalog with structural object equality.
The local raw/comparison files are `.audit-cache/upstream/modrinth-20261211*.json`. No binaries
were redownloaded. The browser-visible CurseForge index shows the known November releases,
but its crawler copy is older and a direct fetch returns 403; full independent fresh CurseForge
catalog verification is not claimed. Exact sources and limitations are in UPSTREAM_COMPARISON.md.
There is no newly discovered release to displace the remaining core-interaction work.

### Core Kick And Dropkick Checkpoint

All six targets now pass paired native-client normal kicks, short sprint-charge releases and
full dropkicks through vanilla `KeyboardHandler.keyPress`. The test explicitly rebinds the mod
action to K; W and Control produce real sprint movement before charge/release. Charge clocks,
attack sessions and attack motion are not seeded. The prepared runway uses a creative attacker
and an unarmored survival player as the target. Native server assertions check the original
2/10 damage, forward knockback and slowdown retirement; both clients check the actor's PAL
clip and recovery, with local first-person state and the original two-second cooldown.

The preceding NeoForge 26.2 binary passes the initial normal/drop hit animation but remains in
first-person interaction mode after the PAL clip ends. A full dropkick against exactly one
player also sends `hit=false`, despite dealing damage and launching that player. The correction
stops local first-person mode at each kick animation's normal expiry and separates the special
single-player explosion branch from the result's hit flag. Damage, reach, charge duration,
knockback, animation durations and packet formats are unchanged. Retained official source has
the same missing first-person reset and false-hit patterns; official runtimes were not tested.

The frozen local `dist/3.1.1-port.2/kick-core-matrix.json` checks eighteen successful native
workflows, exact JAR/PAL installs, 365 installed-server cases and 176 codec round trips per
target, disabled startup and eight independent-QTE cases. Only KickHandler and
CoopAnimationHandler executable code changes; enum debug metadata also moves, while javap
confirms stable animation ordinals and kick payloads. These fixes are not in the published beta.

Two test findings are retained separately, not attributed to production: Fabric rejects
re-registering an existing receiver, so the passive result observer now wraps initial
registration; SDL-based 26.3 needs native key constants/keycodes instead of GLFW numeric input.
The existing keyboard-type adapter is reused. Earlier 26.1.2/26.2 numeric codes had the same
GLFW values; NeoForge 26.2 and both 26.3 workflows pass the final input adapter.

Default T also opens Minecraft chat, confirmed through a separate full-dispatch native probe.
It can kick while opening chat. The production default remains unchanged pending the requested
key preference; rebind the mod's T action to K to avoid that overlap. These checks do not certify
physical OS input, acoustic/pixel-level feedback, misses, obstacles, armor or all interruptions.
The broader goal remains open; remaining base interactions take priority over extra kick cases.

### Sustained Hug Follow-Up

Actual R readiness and bound-Shift polling enter a normal paired hug on the moving-fire
candidate. Around five seconds after entry, both native clients' watchdog clears local hug
ownership and movement blocking while the server still reports an active hug and PAL continues
the paired looping clips. The exact negative is `dist/3.1.1-port.2/readyhug-watchdog-red.json`.
The retained inspected modern official source has the same watchdog/no-refresh pattern;
the native runtime negative was reproduced only on this port, not official 1.21.x binaries.

The server now refreshes both participants' existing partner-specific HugSessionPayload once
per ordinary healing pulse. The client watchdog and existing effect timing remain unchanged.
Both 26.2 loaders pass a sustained 6500ms native loop, actual regeneration, Shift cancellation
back to both grab-ready idle clips, final bound-R cancellation to NONE, and full first-person/
movement recovery. An intermediate probe wrongly expected cancellation to return straight to
NONE; `readyhug-return-fixture-red.json` retains that test-only expectation failure, not a
second gameplay defect. Both exact producers pass 346 installed-server cases, 176 codecs,
disabled startup and eight independent-QTE cases. The strict frozen checkpoint is
`dist/3.1.1-port.2/readyhug-input-progress.json`, including the retained negatives, native
installations/XML and narrow ReadyHugHandler-only production change since the high-five
checkpoint. Hug packet/nested-class javap semantics are unchanged. These latest JARs do not
inherit a full runtime certification from the earlier fire/high-five producers. The other
versions' native hug workflows and interruption/lifecycle variants remain open.

All six latest hug-refresh artifacts also pass release compilation/packaging and shared
core-test compilation. Exact current JARs and package reports are retained locally in
`dist/3.1.1-port.2/core-build-progress.json`. NeoForge class outputs are shared between sequential
targets, so this does not retain independent per-target test bytecode. This is a build checkpoint,
not native workflow or server-suite execution on the other four targets.

### Grab, Throw And Push Core Checkpoint

Natural R readiness and the partner's native right-click interaction, bound-Shift escape and
bound-R drop now pass in both clients. R alone does not pick up a nearby player; KEYBINDS.md
now states the required partner interaction. The same probe exposed stale shield playback:
after a left-click shield round trip, the passenger retains the `shield` PAL clip and first-person
state despite being remounted. The exact NeoForge 26.2 negative is retained locally in
`dist/3.1.1-port.2/shield-return-visual-red.json`. Shield exit now explicitly resets the
passenger's animation, retaining the native remount and carry maps.

A following natural throw reaches actual guest flight, but the former server acknowledgement
clears the thrower's predicted animation. The accepted throw now acknowledges GRAB_THROWING,
network playback initializes its existing six-tick timer, and retirement clears both PAL's
retained trigger and local first-person mode. `grab-throw-observation-red.json` retains the
earlier missing-host-clip outcome and its exact producer. That uninstrumented negative alone
does not establish precise frame timing. Its thin grass floor also permits destructive
fall-through; the final arena has bedrock underneath rather than disabling terrain behavior.
An initial new server packet check used players outside the native broadcast list; it now uses
the established TestPlayers fixture. That false capture failure is not a second gameplay bug.

All six current candidates pass the same twenty-phase two-client workflow: R/vanilla pickup,
Shift escape, R drop, left-click shield and return, fully charged actual mouse-poll throw,
native flight/landing, PAL and first-person recovery, then default 1500ms ready-push arming,
native medium launch/landing, Shift disarm and final R recovery. No action clocks, mounts or
launch velocities are seeded. The native game-mode interaction API targets the known partner;
this is not physical mouse input or crosshair-acquisition testing. The creative actors and
between-workflow arena repair/repositioning are explicit fixture setup.

Each exact artifact also passes 348 installed-server cases, 176 codecs, disabled startup and
eight independent-QTE cases. Two new regressions check the actual shield-reset and accepted-throw
animation payloads. The strict frozen checkpoint is
`dist/3.1.1-port.2/grab-push-input-matrix.json`, retaining all six native installations/XML,
ordered acknowledgements, old negatives and production change scope. Only GrabMechanic and
CoopAnimationHandler class families change since the pre-grab checkpoint; animation ordinals
and grab nested protocol/state javap semantics remain unchanged. The earlier 26.2-only
`grab-input-progress.json` and `grab-push-input-progress.json` retain their original scope.

Push low/high/carried/ceiling variants, survival hunger/damage, shield damage redirection,
alternate throw powers and interruption/lifecycle combinations remain open. The old push handler
without R readiness is not initialized in either inspected official variant or this port;
the active route is R followed by Shift/right-click. Remaining dap/high-five variants are next
core priorities. Optional huddle reward balancing remains deferred. Legacy J/L handlers are not
activated just because their classes exist. KEYBINDS.md separates active and dormant controls.

New reports/logs remain local and are not approved for publication. No new six-target full
132-phase/lifecycle matrix or full gameplay parity is claimed for these changing binaries.

## Delivery Handoff

The requested 26.x handoff is documented in `RELEASE_NOTES_26X.md` and `CURSEFORGE_UPLOAD.md`.
The immutable six-target 321-test/132-phase checkpoint is `audit/slap-input-current-matrix.json`.
It precedes the final item-boundary correction and must not be regenerated against the expanded
328-case tree. New legacy/candidate installable comparisons in `audit/dap-item-baselines.json`
prove four over-broad-guard regressions while retaining the two active-fish exclusions.
The narrowed guard restores those legacy paths without changing client packets or animations.
Final artifacts and their exact test scope are recorded separately in `release-manifest.json`
and `audit/dap-item-handoff.json`; they do not claim a new six-target full reconnect/playthrough audit.
Historical details below retain the counts and limits from their original checkpoint.

## Post-Publication Lifecycle Follow-Up

The six beta JARs and version-specific source branches are published under
`26x-3.1.1-port.1-beta`; historical `main` is unchanged. Fresh complete rendered-client and
ordered 132-phase multiplayer reruns now pass on all six exact published artifacts. This
extends, rather than rewrites, the publication-time manifest. Detailed additional reports
remain local pending permission to publish them.

A separate native two-world probe then reproduced a real strong-slap lifecycle bug on both
published 26.2 loaders. It earns the three-minute status through the actual six-stage workflow,
stops the host's integrated server, opens a different save directory in that same JVM, and
reconnects the guest using native ConnectScreen. The guest's menu state/audio first recover,
then the new server re-sends the old unexpired neck/deafness status. No status clocks are seeded.
The second save is copied from the isolated fixture; this is a different server/storage path,
not a claim about unrelated seeds or arbitrary user saves.

The local candidate associates neck status with its owning MinecraftServer and clears only
that server's sessions/status/cooldowns on SERVER_STOPPING. JOIN, tick, resistance and item
cure respect ownership. Same-server reconnect must keep the original deadline; disconnect
alone must not cure the effect. All six candidates pass 328 required installed-server tests,
175 codec round trips, the disabled-feature profile and the eight-case independent-QTE profile.
All six also pass the real different-world probe, including removal of server-owned status
and cooldown entries. All six separately pass actual same-server guest reconnect, the unchanged
complete 180000ms expiry, stale-disconnect protection and native enchanted-apple cure of a
separately seeded second status. A fresh six-target rendered-client/132-phase candidate matrix
also passes. The complete strong-only checkpoint is retained locally as
`dist/3.1.1-port.1/world-switch-complete-matrix.json`; it predates the huddle changes below.

`scripts/collect-world-switch-progress.mjs` checks exact XML sets, artifact/PAL installation
hashes, ordered focused acknowledgements, retained negative evidence and production change
scope. It expects this workspace's retained audit cache. Its additional report stays local
under `dist/3.1.1-port.1/`, pending publication permission. Collection now reads immutable JAR
snapshots; an earlier read raced a packaging write and was rerun after both builds finished.
The frozen collector's `--require-complete` gate succeeded on all six profiles before the
huddle edit. At that checkpoint only the StrongSlapHandler class family changes; seven nested
classes per profile retain identical javap instructions/signatures/constants. That collector
intentionally rejects the later huddle production scope; do not regenerate its frozen matrix.
These changes are not in the published beta; its release notes contain a warning. This frozen
matrix certifies its recorded strong-only binaries, not later huddle candidates or full parity.

### Hand-Spin Diagnostic Follow-Up

The first strong-only NeoForge 26.1.2 full run failed before strong slap, at hand-spin phase 11.
Its original logs, crashes, exact producer and observed test sources are retained in local
`world-switch-handspin-red.json`. The failure lacked sufficient gate/input observations to
establish a cause. An opt-in passive receiver/state trace and an unchanged-binary focused
control then passed; a quiet complete 132-phase rerun also passed. Neither pass proves a
gameplay fix. The initial focused control also exited before confirming server pair retirement;
the runner now waits for the existing phase-12 cleanup condition before exiting. This remains
an unclassified intermittent failure, not a resolved hand-spin defect.

### Huddle Cancellation Follow-Up

A new real two-client probe enters huddle through bound-G charge callbacks and registered
Shift input, fills the actual bar without seeding clocks, and checks native HUD/camera/freeze
recovery. Shift, taps and break are domain packets, not physical keyboard events. A positive
Fabric 26.3 control completes the break and gives both players two XP levels. On the identical
strong-only artifact, participant cancellation leaves one member filling the bar and crashes
the integrated server in `successHuddle` with `Index 1 out of bounds for length 1`.
Both outcomes and exact producer are retained locally in `huddle-completion-control.json`
and `huddle-cancellation-baseline.json` under the delivery directory. Huddle bytecode was
unchanged from the published beta, but this particular negative ran on the strong-only candidate.

Comparison found a missed upstream correction: official modern Fabric 1.21.11 uses
`s.players.size() < 2` after cancellation; the older native NeoForge 1.21.1 uses `isEmpty()`.
The local source now ports the modern guard exactly. This does not change three-plus-player
founder semantics, which need separate validation.

The initial guard-only Fabric candidate passed cancellation/completion gameplay assertions
but failed native shutdown with non-daemon `Timer` threads and the client shutdown watchdog.
`huddle-timer-shutdown-red.json` retains both failures. Eight huddle effect scheduling sites
now use a one-shot daemon timer that cancels itself after dispatch, retaining their existing
delays and server-thread callbacks. The probe waits three real seconds for delayed effects,
requires zero surviving named huddle timer threads, and still requires clean native process
exits. All six targets now pass cancellation and normal fill/break/two-level-reward controls
on the same exact JAR per profile. All six also pass fresh 328-test installed-server suites,
175 codec round trips, disabled startup and eight-case independent-QTE profiles. The strict
collector passes both `--require-complete` and `--require-servers`; its local frozen checkpoint
is `dist/3.1.1-port.1/huddle-two-player-matrix.json`. Only the HuddleHandler class family changes
relative to the frozen strong-only candidate; twelve packet/stage classes per target retain
identical javap instructions/signatures/constants. No full 132-phase/runtime/lifecycle rerun
for these changed huddle binaries is yet claimed. The public beta notes now warn about both
the singleton crash and observed Fabric shutdown issue. None of these fixes replaces downloads.

**Modern-variant addendum:** the official Fabric **1.21.11 3.1.0** archive was checksum-verified,
remapped and decompiled. Its directional handshake and slap-bury systems are now integrated.
The earlier 58-test/175-codec suite, clothing fixes, official recordings and cooperative input
locks passed a packaged matrix run. That server-suite addendum is recorded in
`audit/server-suite-verification.json`, alongside the earlier full client checkpoint in
`audit/modern-variant-verification.json`. The test-only refactor left all six production JARs
byte-identical. Earlier reports, including the handshake-only and
42-test checkpoints, are historical snapshots; later runs replace logs under `build/`.
Full feature certification remains open.

**Earlier charged-dap addendum:** 20 additional shared cases exercise the registered server input
path, watched outbound result packets, tier 0-3 session entry, triple entry and pending-pair
interruption. Twelve cases reproduced failures before the fixes. Released charge/fire now stay
fixed at release; repeat packets cannot reset the gesture or extend its window; expired releases
cannot match before maintenance; partner cleanup clears inverse waiters; pending pairs cannot
be stolen; spectator/mounted/claimed handshake players are excluded; null cancellation is safe.
That 78-test/175-codec checkpoint is `audit/charged-dap-verification.json`. Production JARs
changed for this work, so all six packaged server/client/network profiles were rerun rather than
reusing the older client evidence. Complete delayed animations/effects and live charged-dap
client-input/cancellation paths are not certified by these server cases.

**Live-charge addendum:** `audit/live-charge-verification.json` records 80 server tests
(79 mod cases, including 22 charged-dap cases, plus one built-in case), 175 codecs and the
expanded 32-phase two-client scenario across all six fresh packaged profiles. Actual bound-key
charging and PAL charge/hit playback now lead through pending-partner cancellation while G
remains held, server-only rejection, unrelated-result isolation, tier-1 result and native
first-person/movement recovery. Only charge clocks are seeded; it is not a default-window or
physical-keyboard timing test. Five successive live failure checkpoints led to scoped result
cleanup, complete charge cancellation, explicit rejection acknowledgement, stale visual-packet
blocking, and clearing PAL's retained trigger. Network NONE also releases first-person mode.
The two charge receivers remain registered when daps are disabled, solely to reject safely;
gameplay setup/maintenance is still gated. Disabled-startup and runtime-disable tests cover this.

**Generic pose-packet hardening:** eleven additional server cases cover the four generic
pose/progress/throw/animation C2S payloads. Requests now require the sender's UUID and current
player instance; pose/animation ordinals are bounded before indexing or relay; progress must
be the `-1` cancellation sentinel or a finite value in `[0,1]`. Disabled grab/push readiness is
rejected while existing occupied-hand/blocking gates remain intact. Client callbacks validate
the same domains and dispatch mutations through the client executor. Animation helpers only
send C2S updates for the local player, not on behalf of remote players.
Nine server cases failed before these fixes, and the rendered client reproduced an invalid
pose-ordinal crash. A fenced native-transport probe now checks client rejection; the two-client
scenario adds invalid-request isolation followed by valid visual relay and cancellation.
`audit/pose-packet-verification.json` records the earlier six-profile packaged rerun: 91 required
server tests (90 mod cases plus one built-in), 175 codecs and 36 two-client phases per profile.
The earlier live-charge report remains a historical 80-test/32-phase checkpoint.
The passing stale-sender fixture replaces the lookup entry with a new same-UUID player; this
does not simulate a full reconnect/respawn or prove every integrated-server concurrency case.

**Shared QTE routing:** registration and generic QTE maintenance are no longer owned by
the dap enable switch. The three shared payload types and their receiver live in `QTEManager`;
the dispatcher preserves the original priority, honors the relevant dap/slap/high-five gates,
accepts only `G`, `H` and `FAIL`, and checks the current player instance before dispatch.
Six runtime regression cases and the missing receiver in both disabled/independent startup
profiles reproduced before the fix. Eight new cases exercise paired three-stage completion,
solo completion, timeout, strong-slap/huddle routes, disabled routes, malformed input and a
superseded sender. Strong slap uses its actual back-facing start with seeded QTE windows;
huddle uses an existing-session fixture, not a full entry sequence.
Two socket clients additionally drive the real bound G/H handlers inside their displayed
windows, using default QTE delay/window clocks, then observe native clear packets after success
and timeout with daps disabled at runtime. Expected buttons are seeded for deterministic binding
coverage; these are programmatic key pulses, not physical key events or full ability sequences.
`audit/qte-routing-verification.json` records the earlier six-profile checkpoint: 99 required
server tests (98 mod cases plus one built-in), 175 codecs and 43 two-client phases. Eight QTE
cases also pass in separate startup profiles with daps disabled and slap/high-five enabled.
Those profiles use installable mod/PAL jars on Fabric and development classes on NeoForge.

**Ordinary dap timelines and positioning:** tiers 0-2 now share a pair-owned, server-thread cue
queue rather than six detached timers. The original 710ms impact and 1667ms reset delays use
monotonic real time, not a fixed tick conversion. Cleanup, a new accepted charge/session,
invalid participants or a replacement server animation invalidate old cues. Ordinary result
particles join that queue when a valid ordinary sequence owns the pair.
Shared positioning now rejects invalid pairs/distances, cancels missing/dead/spectator/
cross-world participants, binds internal callers' actual player instances before the first tick,
and retains a replacement session created inside an old completion callback. The 100-tick
fallback reaches completion instead of discarding its callback one tick too soon.
Nineteen server cases exercise these paths, including partner/charge handoffs that clear the
abandoned partner without resetting participants who started a new action. Against the
checksum-pinned previous packaged NeoForge 26.2 JAR, sixteen fail and three normal tier-completion
controls pass. Current fixtures
wait actual wall time and capture vanilla impact-sound plus custom animation-reset packets.
The headless runner is intentionally unthrottled by vanilla, so only the test mod adds a 1ms
tick gate during these checks; it never alters production or integrated-client tick behavior.
A two-client interruption scenario also exposed server-pose application echoing C2S animation
updates. Network-applied poses now update local visuals without that echo and clear PAL's
retained trigger on NONE. The passing loopback scenario seeds ordinary tier-1 entry, cleans
one participant, retains a replacement SHIELD visual beyond the old timer, then recovers both
clients' PAL/first-person state. This is not an actual shield-mechanic activation.
`audit/ordinary-dap-timeline-verification.json` records the earlier six-profile checkpoint:
118 required server tests (117 mod cases plus one built-in), 175 codecs and 47 two-client phases.
Both startup configuration profiles were rerun too. The earlier 116-case packaged run preceded
the handoff refinement; that report requires all nineteen timeline cases and final hashes.

The modern active chrome/grade shaders and parameter values match our migrated resources after
namespace/uniform-block renaming (`audit/modern-blackflash-comparison.json`). Extra staged and
duotone files are not referenced by the inspected active Java and are not advertised as new
working effects. The native 26.x PIP capture pipeline still needs broader visual coverage.

The active source contains the official NeoForge 3.1.1 migration, not selected backports.
Both NeoForge and Fabric are now targets for 26.1.2, 26.2 and 26.3. Shared gameplay/assets
are compiled with native loader adapters; Fabric code is kept out of the NeoForge build.
The previous source/build is preserved under `build/pre-upstream-311/`; `.upstream-port/`
is historical staging, not the current source of truth. The 1.21.1 branch was left untouched.

## Last Completed Packaged Matrix

### NeoForge

| Minecraft | NeoForge | PAL | Verified Runtime |
| --- | --- | --- | --- |
| 26.2 | 26.2.0.93 | 1.2.8+mc.26.2 | 300 packaged server tests; disabled/independent-QTE profiles; 132-phase two-client flow; creative inventory, GPU/clothing/control scene; packaging/protocol checks |
| 26.1.2 | 26.1.2.130 | 1.2.8+mc.26.1 | 300 packaged server tests; disabled/independent-QTE profiles; 132-phase two-client flow; creative inventory, GPU/clothing/control scene; packaging/protocol checks |
| 26.3 | 26.3.0.118 | 1.2.8+mc.26.3 | 300 packaged server tests; disabled/independent-QTE profiles; 132-phase two-client flow; creative inventory, GPU/clothing/control scene; packaging/protocol checks |

The shared two-client fixture passes on all six profiles, including directional handshake,
aerial slap burial, bound jump escape, creative mining rescue, and Bros/hand-spin/handshake
movement-lock recovery on both independent clients.
Every build uses Java 25 and exact Minecraft/PAL dependency metadata. Newer NeoForge is
bounded to the matching Minecraft release series, not an unrestricted future-version promise.
The preceding complete retained checkpoint is `audit/ordinary-slap-current-matrix.json`. Every target
also passes a separate 15-phase actual reconnect/full-expiry probe; this is not one combined
147-phase playthrough. The later held-fish changes below have focused verification, not a
fresh full packaged matrix. Full gameplay parity remains explicitly uncertified.

### Fabric

| Minecraft | Loader | Fabric API | Runtime Evidence |
| --- | --- | --- | --- |
| 26.1.2 | 0.20.1 | 0.155.2+26.1.2 | 300 packaged server tests; disabled/independent-QTE profiles; native commands, GPU scene and 132-phase two-client flow passed |
| 26.2 | 0.20.1 | 0.161.0+26.2 | 300 packaged server tests; disabled/independent-QTE profiles; native commands, GPU scene and 132-phase two-client flow passed |
| 26.3 | 0.20.1 | 0.167.0+26.3 | 300 packaged server tests; disabled/independent-QTE profiles; native commands, GPU scene and 132-phase two-client flow passed |

Fabric uses the same exact PAL release per Minecraft version as NeoForge. All three Fabric
release JARs pass metadata/mixin/resource inspection and contain no NeoForge binary references
or test classes. The 26.1.2 extraction/PIP factories and 26.3 camera descriptor/RenderPearl
access rules have native adapters. Screenshot capture is after rendering, not before the frame.
An intermediate Fabric test-runner shutdown deadlock was diagnosed and terminated; subsequent
runs with the revised render hook exited normally. This was not counted as a passing run.

The same test bodies now run on Fabric's native headless GameTestServer. Test-only adapters
exercise native lifecycle/creative-tab events and the registered receiver tables on each loader.
Packaged Fabric server runs strip loose main/PAL components, verify code origins, and parse
the native XML report to require the exact enabled and disabled case sets with no failures/skips.
The NeoForge bootstrap refactor passed fresh server regressions on all three versions; both
loaders' 26.2 packaged client/network harnesses were also rerun at that checkpoint. No production
code changed during that earlier test-only refactor; the charged-dap addendum is a later change.

## Flair Window Ownership

The official NeoForge 3.1.1 and modern Fabric 3.1.0 flair implementations use a detached
timeout that resolves whichever window is currently stored under the original UUIDs. A
checksum-pinned copy of the preceding port reproduces nine failures: replacement consumption,
partner handoff, missing prompt cleanup, stale sender/actor instances, and invalid participants
(missing, dead, spectator or another dimension). Fourteen controls pass against that same JAR.
`scripts/verify-flair-baseline.gradle` runs the 23 flair cases against that saved archive,
with loose main/PAL classes excluded. Its expected Minecraft exit is nine failures.

Flair expiry now runs on the server thread and owns its original pair, player instances,
world and position. Replacement and cleanup remove only that window and explicitly clear
abandoned prompts. Maintenance/receiver registration is independent of dap startup, but input
and entry still honor the dap switch. Fabric's strict payload registration caught an ordering
mistake in the initial implementation; registration now follows the payload declarations.

The 23 new cases cover tier 1-5 success/shake values, clean/perfect/run effect amplifiers and
durations, absent/one-sided/duplicate/early/wrong input, replacement, partner handoff and
participant invalidation. Run rewards preserve the official short Speed V burst, rather than
mistaking the earlier base speed effect for the final effect. Real wall-clock deadlines are
used, with the same headless-only clock gate as the ordinary-dap tests.

The two-client extension observes native flair armed/prompt clock state, cancellation on both
clients, replacement retention past the original deadline, and actual perfect-flair buff
delivery. Its entry/impact delay is seeded and input uses the real C2S flair payload, not raw
GLFW keyboard events. This is not full dap-run entry, pixel-level HUD/shake inspection, blast
damage/knockback validation, or ownership coverage for the unchanged post-success shockwave
particle thread. `audit/flair-window-verification.json` records all six fresh packaged
server/client/network results: 141 required tests (140 mod plus one built-in), 175 codecs and
53 socket phases. Both startup profiles also pass on every target. Fabric's existing packaged
server results remain valid across the final test-only client-fence change because its release
JAR hashes and server cases are unchanged; client/network checks were rerun.

The packaged NeoForge 26.1.2 scene also failed its pre-existing burial-state check, which
assumed ten client ticks were enough for a queued server send. That failure log is retained.
Both burial transitions now append an ordered native packet fence; the test waits at most
ten wall-clock seconds for delivery before making the original state, movement and native
push-out assertions. This is a test-only synchronization change, not a burial gameplay fix.
Final client evidence includes both delivery-fence markers on every target.

## Clean Mid-Tier Ownership

Both inspected official variants retain detached 210ms clean-tier impact and 880ms unfreeze
threads. A checksum-pinned copy of the preceding port reproduces twelve failures across
cleanup, reentry, partner/ordinary handoff, invalid participants, replacement animation,
a newer extender freeze and a newer flair window. Five controls pass against that same JAR:
normal completion, no-session fallback, positioning cancellation/completion and normal extender
completion. `scripts/verify-clean-baseline.gradle` selects those seventeen cases and verifies
the old mod/PAL JAR origins; native XML records the exact twelve failures/five controls.

The existing ordinary-dap timeline now also owns clean-tier cues. It captures the actual
pair/world, validates positioning and current players, and drains real-time deadlines on the
server thread. Clean freeze entries carry their sequence owner, so releasing an old sequence
cannot remove a newer freeze. Blocking release is similarly scoped to the recorded deadline.
Cancellation clears both owned freezes and only the flair window opened by that sequence;
it preserves a newer window and replacement visuals. The generic delayed result particles
also join the clean sequence when one exists. Legacy perfect/extended entries retain their
prior behavior with no clean owner; their own deferred callbacks still need ownership work.

The original sound/particle/blast calls, 210ms impact, shake amount 1.05 for 490ms, 880ms freeze,
flair timing and 33-tick animation duration remain intact. Server fixtures wait real wall time
for cues and capture native sound/freeze/shake packets. Positioning's pre-completion probe
ticks its own session synchronously, avoiding the unthrottled runner's clock and other fixtures'
global manager ticks. Sound checks use the original impact position and native quantization.

A separate two-client probe reproduced a natural-end first-person bug after movement and PAL
playback had already stopped: both clients reported `fp=true` with no active animation, charge
or key. Both official variants omit first-person shutdown in the same MID_DAP_HIT end branch.
That branch now clears PAL's retained trigger and releases local first-person mode. The focused
two-client rerun passes normal completion and paired interruption/replacement recovery.

Socket entry uses actual bound-G handlers and packets, but charge/release clocks are controlled
and the perfect window is set to zero to select the non-perfect clean branch. Impact/freeze
durations are not altered. Its cancellation entry is seeded through the tier method and uses
a SHIELD visual, not a real shield ability. Replacement retention waits 1200 wall-clock ms,
beyond the retired 880ms deadline. Full damage/audio/particles, default release timing, real
reconnect/respawn/dimension travel, extender QTE entry and later tiers remain unverified.
`audit/clean-dap-verification.json` records the completed six-profile packaged rerun: 158
required tests (157 mod plus one built-in), 175 codecs and 62 socket phases per target. Both
startup configurations were rerun on every target. The report checks exact baseline XML,
current installed mod/PAL hashes, all clean markers and acknowledgements from both clients.
The older flair report remains a historical 141-test/53-phase checkpoint.

## Facing Perfect-Dap Ownership

The inspected official NeoForge 3.1.1 and modern Fabric 3.1.0 variants store facing sessions
by UUID, send freezes outside the server freeze map, and do not retire this handler from
central player cleanup. Their approach also skips its final target when a tick crosses 420ms;
coincident actors normalize a zero direction. The preceding checksum-pinned port reproduces
seventeen failures with four controls passing. `scripts/verify-facing-baseline.gradle` runs
only those twenty-one cases against the old installable mod and pinned PAL, without loose
main/PAL classes; exact native XML records the failures and controls.

Facing lifetime now joins the existing pair-owned timeline, captures the original player
instances/world, and leases both freezes to that generation. Cleanup, missing/replaced/dead/
spectating actors, world mismatch, mounting, replacement animations and runtime disable retire
both roles without touching a newer freeze or interaction. Timeline retirement conditionally
removes only its own facing session. Charge start is rejected while a facing pair is active.
The approach clamps once to 1.3 blocks, including a fallback direction for coincident actors.
The original 2.5-block entry, 420ms approach, 670ms particle impact, 750ms impact payload/sound,
3500ms aura end and 4083ms completion remain unchanged.

The focused development checks pass 179 server tests and socket phases 63-72. Two clients
enter through programmatic bound G, observe both PAL roles and the actual impact timestamp,
reject native charge-reentry packets and recover movement/PAL/first-person state. A second
entry is seeded through public `start`, cancelled through partner cleanup, and replaced with
SHIELD visuals retained for 4300 wall-clock ms beyond the retired 4083ms completion. Charge/
release clocks and Black Flash chances are controlled; animation/effect clocks are unchanged.
Role checks follow the actual releaser-assigned roles rather than assuming host equals role 1.
The headless runtime-disable test ticks only its own session while the global flag is changed,
so concurrent completion controls are not cancelled by the fixture itself.

`audit/facing-dap-verification.json` records the completed six-profile packaged rerun: 179
required tests (178 mod plus one built-in), 175 codecs and 72 socket phases per target. Both
startup profiles were rerun on every version. The collector checks exact enabled XML case
sets on both loaders, exact baseline failures/controls, installed mod/PAL hashes, both clients'
acknowledgements and movement probes, official archive/source hashes and fresh release metadata.
The clean checkpoint remains historical at 158 tests/62 phases. The normal-facing loop/confirm system,
legacy non-facing perfect/extender timers, actual reconnect/travel, every particle/frame,
default charge timing and optional add-ons remain outside this milestone's certification.

## Ready Pose And Charge Boundaries

The upstream charge-start handler intentionally rejects grab-ready because `FallCatchHandler`
uses that same pose as catch-ready. That exclusion is preserved. An early test draft wrongly
expected grab-ready to hand off; only the finalized thirteen-case baseline supports the claims
below. Push-ready, unlike grab/catch-ready, can enter charge in the original handler. This port
must retire that readiness before its owned dap timeline will accept the later sequence.

The preceding checksum-pinned facing checkpoint reproduces nine failures with four controls:
normal completion, grab/catch-ready rejection, item rejection and cooldown rejection. The latter
two retain an armed push-ready stance. `scripts/verify-ready-charge-baseline.gradle` runs the
thirteen cases against the old installable mod and pinned PAL, with no loose main/PAL classes;
native XML records the exact failures and passing controls.

Accepted push-ready entry now clears only its own arming/ready maps and pose/animation before
acknowledging charge. Unrelated push immunity, jump history and cooldowns survive. Active push
actions cannot enter charge. Both charge receivers reject superseded player instances, and
late grab/push-ready pose packets are corrected only to their sender while charging or waiting
for a partner. Grab/catch-ready continues to reject G and preserve its current readiness.

The server handoff exposed a local playback gap in two real clients: the initiating client
remained charging with no active PAL animation or first-person playback after the old pose was
cleared. The initial zero-charge/zero-fire acknowledgement now restores playback only when the local optimistic charge
is still active, its current animation is NONE and its pose is NONE. It does not turn a cancelled
or rejected charge back on. The focused flow then passes actual PAL charge/hit playback, tier-1
completion. Restricting recovery to the initial acknowledgement exposed a second issue in
packaged NeoForge/Fabric 26.2: duplicate NONE ready-pose corrections stopped an already accepted
charge after that acknowledgement. The client now treats duplicate NONE corrections as
idempotent only for tracked charge animations. Real cancellation still clears charge tracking
and the animation. The separate packaged failure log and checksum-pinned intermediate JAR are
retained as evidence, distinct from the preceding release's server baseline. The flow checks
completion, late-pose rejection and movement/first-person recovery. Programmatic bound R/G also
exercise grab-ready rejection and its existing visual recovery; no additional rejection-path
rewrite was needed. Push arming and charge clocks are seeded; the 710ms impact/1667ms reset stay
unchanged. Completion fixtures count only this pair's quantized native impact sound and its
post-entry reset, not another nearby fixture's sound or the entry handoff's earlier reset.
Native control probes verify movement is not stranded by either transition.

The packaged Fabric 26.2 server run also exposed a test-harness timing race: a wall-clock
expiry assertion could run after the last maintenance callback of a long tick, before the
next callback had a chance to expire the flair. An opt-in test-only 900ms post-maintenance
stall reproduces the failure. Only the three post-expiry assertion helpers now wait one
additional tick; pre-expiry input windows and the gameplay implementation are unchanged.
The forced-stall regression passes and the stall is off in all normal packaged profiles.

An earlier packaged Fabric 26.1.2 socket run timed out its H-key QTE after succeeding at G.
Test-only diagnostics were added without changing gameplay or test clocks/key-pulse behavior;
the rerun completed G/H with both participants pressed near the start of their default windows.
The earlier logs are retained. Their cause remains unconfirmed and is not claimed fixed.

`audit/ready-charge-verification.json` records the completed six-profile packaged checkpoint:
192 required server tests (191 mod plus one built-in), 175 codecs and 82 socket phases per
target. Both disabled-feature and independent-QTE startup configurations now use installable
mod/PAL JARs on both loaders, with exact XML/configuration checks. The collector checks both
clients' readiness acknowledgements and inactive PAL playback after recovery, plus the old
baseline, separate client failures and test-harness refinement evidence. Full push-launch physics, the default push-arm input/hold,
actual catch execution, high-five readiness overlaps, real reconnect/travel and physical input
remain separate work, not implied by this readiness/charge boundary coverage.

## Non-Facing Perfect Dap Follow-Up

The separate non-facing perfect branch is reachable with overlapping hand reach points outside
the stricter facing-perfect angle. In both decompiled official variants it stores UUID-only
per-player clocks, queues an uncancelled impact and optional sparks, and turns players from
background threads. The old extender starter has no direct production calls in either inspected
source inventory; this follow-up does not invent an entry point for that dormant private method.

Fourteen finalized native server cases against the preceding installable ready-charge JAR
reproduce eleven failures with three controls: normal completion, charge rejection during the
existing block, and selection of the facing branch. They cover cleanup, cancelled positioning,
reentry, invalid/replaced players, mounts and preservation of newer animations/freezes. Optional
spark chance is forced to one. An initial draft wrongly expected charge handoff during the block;
that assumption was corrected before the packaged baseline and is not counted as a defect.

The reachable branch now uses pair-owned, server-tick cues and original player/world instances.
Its 150ms effect, 260ms optional sparks and second 290ms impact remain separate; the second
impact no longer depends on hitting a 20ms polling slot. Movement still releases at 812ms,
while the distinct blocking lease and end-release window wait until 1210ms. The animation resets
at 1625ms and the release window ends at 2410ms. These clocks now begin after positioning.
Perfect-owned turning/slides/windows retire with the pair; newer release windows and freezes
are not removed by an old owner. Other unowned positioning callers remain separate work.

Five additional boundary cases check those distinct clocks, early/valid/stale release input,
cancelled turning and a newer release-window handoff. The 211-test development server suite
passes. Focused socket phases 83-92 pass bound-G selection, both PAL/first-person tracks,
native impact delivery, movement recovery and seeded interruption retaining actual shield
playback past 2600ms. Charge/release clocks and Black Flash replacement chances are controlled;
the first socket draft's parallel, non-overlapping hands were corrected without changing reach
rules. The later `audit/perfect-dap-current-matrix.json` strictly rechecks all six packaged
211-test suites, disabled/independent-QTE startups, visual scenes and full 92-phase socket flows.
Every phase has exactly one acknowledgement from each client. The preceding
`audit/perfect-dap-progress.json` remains an unchanged historical partial snapshot.

That flair fixture waited 55 client ticks while its prompt expired on a real clock. An opt-in
80ms-per-client-tick probe reproduces the retained/prompt failure. Retention now measures 2800ms
on the same kind of clock instead, without changing gameplay delays or dropping assertions.
The identical slow-client probe passes retention, prompt/reward and phases 48-92 after the fix;
both clients report at least 2800ms retention. The full packaged NeoForge network rerun and
all other targets subsequently passed without the opt-in slow tick. The stall exists only
in the excluded test mod. This refinement did not change the gameplay JAR.

An earlier untraced Fabric 26.2 run observed one re-entry impact instead of two. A later traced
zero-impact reproduction showed configuration-mutating QTE fixtures ticking unrelated perfect
fixtures with `enableDap=false`. The gameplay cancellation was correct. The eight QTE fixtures
now run in a separate empty native test environment, which provides sequential batch isolation;
their actual registered callbacks and all gameplay clocks remain unchanged. All six server logs
confirm that environment ran and reject disabled-Dap retirement traces. A rotated Minecraft log
retains the traced reproduction; the first untraced one-impact failure is consistent with, but
not directly proven to share, that cause.

One NeoForge 26.1.2 packaged host also failed before listening with a Netty resolver class-loading
error. Its rotated Minecraft log was recovered. The later launch-classpath snapshot contains the
expected resolver class/checksum and the complete rerun passed, without dependency changes.
That earlier class-loading cause is unknown, not claimed fixed. The prior intermittent Fabric
H-key QTE observation also remains open.

Temporary files disappeared during an interruption. The current collector rechecks surviving
authoritative results, exact XML, installed JARs, all socket acknowledgements and the perfect
baseline, then retains content-addressed evidence in `.audit-cache/`, outside Gradle cleanup.
It records missing historical temporary diagnostics explicitly and does not claim a full
historical collector replay. Official binaries were downloaded again, SHA-512 checked, remapped
where needed and decompiled anew; `audit/upstream-perfect-source-recheck.json` records that
separate provenance. Fresh Modrinth metadata and the CurseForge main/recent-file page still
show the pinned releases; the latter is not a full catalog API check.

Full airborne/underwater/shockwave physics, delayed positioning, physical input, optional add-ons
and complete normal-facing/extender/legendary/fire/Heaven flows remain uncertified.

## Normal-Facing Hold And Cleanup

The distinct normal-facing confirmation/hold handler is now under runtime verification, not
just source inventory. Its public UUID cleanup in both inspected official releases removes
the pair maps without sending the surviving client its session/freeze release. Ten finalized
regressions fail against the retained preceding perfect checkpoint, with four passing controls.
They cover direct/lifecycle cleanup, invalid/replaced players/worlds, replacement animation,
new mounts, runtime disable, self-pairing and stale hold senders.

Normal sessions now retain the original player instances and use the existing pair-owned
timeline/lease mechanism. The hold owner remains active without a pending finite cue; cleanup
releases only its own freeze, clears both client session flags once and preserves newer
animations/freezes/mounts. Charge reentry is rejected. The 420ms impact, 2130ms hold transition,
300ms input grace, 850ms ending and 1.3-block spacing remain unchanged. Coincident players now
get a stable horizontal direction; the separate pre-fix 234-case run had exactly that one
failure, retained in `audit/normal-facing-colocated-baseline.json`.

All six installable server suites pass 234 tests, disabled startup and independent-QTE startup.
Nine additional boundary cases check impact-once, unheld cancellation, continued looping,
release/end completion, charge exclusion, preservation of a newer freeze, reentry, coincident
alignment and repeated cleanup. These seed stage clocks; they are not physical input timing tests.

The focused NeoForge development socket probe passes phases 93-103: bound G charges, both
clients send actual vanilla interaction packets to confirm, the original hold/release clocks
produce actual PAL/first-person tracks and movement/session recovery, and interrupted partner
cleanup preserves replacement playback past 3300ms. Charge age and the second public start
are seeded; first entry uses real mutual confirmation. The test-only native interaction call
handles the three- versus four-argument Minecraft API difference reflectively.
`audit/normal-facing-current-matrix.json` records all six complete packaged server/client/103-phase
runs. Every socket phase has exactly one acknowledgement per client, the installed mod/PAL
hashes match the recorded results, enabled/disabled/independent-QTE XML case sets are exact,
and recovered historical diagnostics are reread from checksum-verified retained copies when
their original rotated logs have been removed. The normal fourteen-case baseline, separate
coincident-player failure and both inspected official timing sources are checked again.
`audit/normal-facing-progress.json` and the preceding 211/92 matrix remain historical.

## Strong-Slap Ownership And Input

The next follow-up reproduces twelve strong-slap failures against the retained preceding
normal-facing JAR, with four controls. Actual back-facing entry and native departure callbacks
cover attacker/victim cleanup, missing/dead/spectating/replaced players, dimension and mounting
interruption. The old leave handler removed both maps without releasing surviving controls;
its tick also discarded absent-player sessions without cancelling deferred work.

Strong cues now drain on the server tick, owned by the original player/world instances and
current pair reservation. The original 958ms start, 250ms QTE gaps, 5708ms cycle, 2667ms fire,
4083ms explosion, 4200ms status and 800ms recovery delays are retained. Pending starts, swings,
fire bursts, effects and resets retire with their pair. Both roles are reserved, active strong
participants reject dap charging, and stale resistance senders are ignored. The victim's old
pitch lock releases before the separate neck status takes over, avoiding automatic resistance
caused by the old pitch lock restoring a different angle every tick.

Seventeen further boundaries exercise real delayed start, completion and interrupted fire/hit,
late reset/reentry, null/stale input, role conflicts, two simultaneous timeouts, disable gates,
replacement animation, neck cure/expiry/resistance and non-smooth entry. Completion seeds QTE
windows/cycle age but waits for actual effect/recovery cues. The resistance fixture explicitly
acknowledges client loading; vanilla otherwise makes these non-socket players invulnerable.
The draft unloaded-connection failure was a fixture assumption, not a gameplay defect.

The new timed group initially omitted the existing GameTest real-time pacing gate. When it ran
before dap fixtures, the unpaced test server exhausted 20000 ticks before wall-clock cues.
Both failures are retained in `audit/strong-slap-clock-red.json`. The group now explicitly
enables the same test-only pacing used by all existing real-time suites; gameplay clocks and
test assertions were not shortened. Both 26.2 packaged servers subsequently pass 267 tests.

Inspection of the modern official Fabric client's charge handler found an actual missing
port: G dispatch to fusion QTE/G windows, including the frozen-player allowance. A real two-client
probe pulsed G inside the original type-1 green window but observed no success/stage advance.
After porting that upstream routing, the unchanged probe advances the real stage and clears both
clients' QTE/look/movement/PAL/first-person state. `audit/strong-slap-input-red.json` retains
the failure and original source references. That initial socket entry calls the public
back-facing selector with a seeded charge and completes one green input before cancellation;
it is not the complete /slap arming/six-stage/neck-status client playthrough.

`audit/strong-slap-current-matrix.json` records the preceding six complete 267-test/107-phase packaged
runs. It rechecks installed artifact/PAL hashes, exact enabled/disabled/independent-QTE XML,
every client's phase acknowledgement, strong control/QTE/PAL/first-person recovery, the
sixteen-case packaged negative baseline and cached input/clock diagnostics. Both complete
official decompiled source inventories are rehashed against their recorded tree hashes;
modern Fabric G-routing and both variants' strong-slap delays are checked separately.
The partial strong reports and preceding 234/103 report remain historical. The natural six-stage
workflow below extends this checkpoint; broader lifecycle/compatibility playthroughs and other
unverified feature paths remain open.

## Natural Strong-Slap Client Workflow

The follow-up adds phases 108-120: an actual client `/slap` command and bound G hold/release,
six separate green-window inputs, native PAL charge/hit playback, role-specific movement locks,
first-person recovery, the victim's neck/pitch/muted categories, real pitch resistance and
native golden-apple use restoring sound settings and look control. No charge age, QTE window,
charge-loop boundary, hit/effect or recovery clock is seeded in this new workflow. Key pulses
are still programmatic. The existing interrupted one-stage probe remains separate.

All six packaged loader/version profiles pass all 120 phases, the 267-test enabled server
suite, disabled/independent-QTE startup and the existing rendered client scene.
`audit/strong-workflow-current-matrix.json` strictly rechecks the installed mod/PAL hashes,
exact XML cases, one acknowledgement per role/phase, both clients' local movement logs, six
green-window successes, native charge/hit playback and status/cure recovery. Every production
JAR remains byte-identical to the preceding strong-slap checkpoint. The earlier 107-phase
report is preserved; full gameplay parity is still explicitly false.

The first full 26.2 runs on both loaders reached all six G successes, but a new health-only
resistance assertion failed. Saved native player NBT shows 20 normal health and 15 absorption:
earlier daps had granted absorption hearts. The fixture now measures normal health plus
absorption before/after resistance, preserving existing rewards, and controls food/saturation
against rapid regeneration. Current server/client checks observe exactly one damage. The old
logs, saved player data, faulty assertion and native NBT reader are retained in
`audit/strong-workflow-resistance-red.json`. This was a fixture assumption, not a production
damage fix. The current collector reparses the saved native data rather than trusting its
previous text summary. No production source or installable JAR changed for this follow-up.

Golden-apple cure is checked through native item use, matching the original callback's cure
at use start; finishing food consumption is not asserted. Per-category option restoration is
checked, not acoustic output. Full three-minute expiry/rejoin, enchanted apples, physical input,
additional observers, packet-loss/flooding, cross-loader sessions and other abilities remain
outside this workflow's certification.

## Strong-Slap Disconnect Recovery

A real integrated-world disconnect exposed another inherited client bug: after the world was
gone, neck/movement/look flags and ten muted sound categories survived. Both inspected official
client variants lack a disconnect reset. The retained preceding installable NeoForge 26.2 JAR
reproduces the same assertion with current fixtures and no loose main/Maven PAL content;
`audit/strong-disconnect-red.json` retains that baseline and the earlier development crash.

The shared client now restores saved category volumes and clears only its local neck, movement,
look, timer and flash state during native disconnect. It does not cure the server's neck status.
The initial cleanup revision passed the full NeoForge 26.2 267-test/120-phase packaged run, actual menu recovery, and a separate
15-phase packaged probe that earns a status through all six G windows, really disconnects and
reconnects the guest, preserves the server deadline, waits the full three-minute expiry, and
uses an enchanted golden apple to cure a separately seeded second status. Its JAR entry comparison
shows only `StrongSlapClientHandler.class` changed. That revision also passed both scenarios on
NeoForge 26.1.2 and Fabric 26.2. These interim artifacts/results are retained in
`audit/strong-disconnect-initial-cleanup-progress.json`, not counted as certification of later code.
The final revision marshals reset onto the Minecraft thread, ignores an old connection's queued
reset after a new connection becomes active, and clears local effects during an empty-world tick
if teardown discarded a queued task. All six final packaged builds now pass the 267-test suite,
disabled/independent-QTE startup, rendered client scene, normal 120-phase socket flow, and
separate 15-phase long probe. A synthetic stale old-connection callback is checked after a real
reconnect without clearing the legitimate status. The strict report is
`audit/strong-disconnect-current-matrix.json`. Uncompressed entry hashes confirm that only
`StrongSlapClientHandler.class` changed in every production JAR since the preceding workflow
checkpoint. The guest retains 177453-177724ms at reconnect and reaches the original 180000ms
deadline without reseeding either earned expiry clock.

The first Fabric visual fixture called world shutdown from a tick while the GameTest scheduler
held its server phase. A thread dump observed the render thread in `IntegratedServer.halt` and
the test/server threads at scheduler phase barriers. Actual teardown now runs through the
GameTest world's own `close()`, followed by the same post-disconnect assertions. This changes
the test driver, not production disconnect behavior. The failing log, old fixtures and primary
API disassembly are retained in `audit/strong-disconnect-fabric-harness-red.json`; the raw thread
dump was not retained before timeout killed the process, so only explicitly labeled observed
excerpts survive. The corrected Fabric scene passes.

The first TCP quit draft also used a lower-level teardown and asserted cleanup immediately.
The pause-menu `disconnectFromWorld` path passed on the interim Fabric build. Native networking
API bytecode shows disconnect dispatch can originate at channel inactivity; the final probe
checks the menu after queued cleanup can run and before starting the next connection. This
draft and its retest are retained in `audit/strong-rejoin-fabric-quit-draft-red.json`, not reported
as a second demonstrated gameplay defect.

The two socket scenarios are separate, not one 135-phase playthrough. The first long-probe
status is earned and its expiry is never shortened; the second enchanted-cure status is seeded.
Production Prism installation, acoustic output, physical input, additional observers, packet
loss, cross-loader connections, other lifecycle paths and unrelated abilities remain open.
The earlier 120-phase six-target report remains a historical checkpoint. The current report
retains the final installed mod/PAL archives, native XML, main client/network logs and separate
long-probe logs outside Gradle cleanup. Full gameplay parity remains explicitly false.

The negative baseline uses `-I scripts/verify-strong-disconnect-baseline.gradle
verifyStrongDisconnectBaseline`. After a full packaged run for the same loader/target,
`-Ppackaged_rejoin_only=true -I scripts/verify-packaged.gradle verifyPackaged` runs the separate
NeoForge long probe. From `fabric/`, use `sh ./gradlew -Ppackaged_rejoin_only=true
-I ../scripts/verify-fabric-packaged.gradle verifyPackaged`. Its independent result and logs do
not overwrite the full 120-phase evidence. The strict collector is
`node scripts/collect-charged-dap-verification.mjs --strong-disconnect-current`.

## Ordinary Slap Ownership (In Progress)

The inspected official ordinary-slap variants still use detached 130ms weak/fish impacts,
250ms front impacts and a 3000ms aerial look release. Their target scan has no living/current/
spectator guard. The retained preceding installable NeoForge 26.2 port reproduces twenty-one
core failures and six landed-look/handoff failures; six controls pass across those two groups.
`audit/ordinary-slap-baseline.json` and `audit/ordinary-slap-boundary-baseline.json` retain the
exact native XML, logs, installable mod archive, original source and current fixtures. These
are 27 failing regression cases, not 27 independently classified gameplay bugs.

Pending impacts now run on the server thread and capture the original native players/world.
Cleanup, logout, invalid or superseded participants, disabling slaps, replacement animation,
new accepted charge or replacement slap retire the old work. Invalid/dead/spectator targets
are excluded at entry. The original damage, particles, sounds and delays are preserved.
Landed aerial look effects have a separate victim-owned release; cleanup/death releases it,
and a new look-lock command retires the old release without unlocking the replacement.
Maintenance and server-stop cleanup are independent of slap startup configuration.

The expanded 300-test development suite (299 mod plus one built-in, 175 codecs) passes on
all six loader/version profiles. Twenty-six core cases include weak/front/fish/aerial completion,
invalid entry, original-instance/world ownership, cancellation and configuration behavior.
Seven boundary cases cover landed look replacement/cleanup/death/stale player, new charge,
pair replacement and the existing mounted-victim detach branch. These use the public release
helper and native registered event/receiver boundaries, not a full socket G-input playthrough.
Native XML and complete test stdout are retained separately from the preceding packaged matrix.
`audit/ordinary-slap-progress.json` reparses every target's exact XML and all 33 new completion
markers, rechecks the two negative baselines and retains their source/diagnostic evidence.
Earlier target compiled-output directories were no longer present at collection; available
last-target bytecode is retained, never substituted for missing targets. All six XML/stdout
results are retained. This is development-server evidence, not installable-JAR client evidence.

The first aerial damage control retained 20 health because its stub connection had not
acknowledged client loading. Actual native acknowledgement changes `hasClientLoaded` from
false to true, preserves native PVP checks and makes the original ten damage pass against the
old JAR. This is a fixture correction, not a damage fix. A second mounted control initially
aimed from below the rider after native mounting raised the target by 1.2 blocks. Matching the
attacker's eye height makes that unchanged old-JAR detach control pass. The raw diagnostics
are `audit/ordinary-slap-initial-fixture-red.json` and `audit/ordinary-slap-mounted-fixture-red.json`.

`scripts/verify-ordinary-slap-baseline.gradle` runs the core negative baseline; add
`-Pslap_boundary_baseline=true` for the independent boundary baseline. For NeoForge development
server runs use `-I scripts/verify-ordinary-slap-server.gradle runGameTestServer` to retain
complete stdout and native XML. Fabric's `runGameTest` already retains both. The progress
collector is `node scripts/collect-ordinary-slap-progress.mjs`.

The native two-client follow-up reproduced another defect: front PAL playback ended while
the source retained first-person mode and both clients retained SLAP_FRONT. The red logs,
original client bytecode/source and original 0.875-second asset are retained in
`audit/ordinary-slap-front-recovery-red.json`. Front completion now clears the PAL trigger,
animation state and local first-person track after 18 ticks; weak slap keeps its 19 ticks.
Animation protocol ordinals and asset timing are unchanged. The focused development checks
pass on both 26.2 loaders (`audit/ordinary-slap-client-progress.json`).

All six installable profiles now pass all 300 packaged server tests and the expanded
132-phase socket scenario, including actual bound-G weak/front/fish charge/release, native
inventory closure/camera, fish hotbar switch/entity/flash and PAL/first-person recovery.
The first full runs exposed a fixture hole left by the earlier mining rescue. Restoring the
fixture ground and requiring equal Y=81 footing passes with byte-identical production JARs;
the original logs and both installed copies remain in `audit/ordinary-slap-floor-fixture-red.json`.
Fish starts empty-handed and selects prepared cod while holding G, not with fish already held.

All six targets also repeat actual reconnect and full natural expiry. The first Fabric 26.2
reconnect attempt failed at a natural QTE input before disconnect; its logs/JAR/fixture are
retained in `audit/ordinary-slap-rejoin-qte-red.json`. The diagnostic rerun accepted all six
windows, with gameplay and timing unchanged; the original cause is not established or fixed.
The collector is `node scripts/collect-charged-dap-verification.mjs --ordinary-slap-current`;
it passes and writes `audit/ordinary-slap-current-matrix.json`, retaining current installable
archives, exact XML, complete logs, negative evidence and official-source provenance.
Each artifact changes only the six intended slap-related source families relative to the
preceding disconnect checkpoint. Nested-class debug line changes are included, not counted
as independent semantic changes. The previous disconnect client bytecode is unchanged.

The first NeoForge 26.1.2 rendered scene failed a fixed-tick Spin Yeet/fusion assertion.
Its unfenced log cannot establish actual delivery at assertion time. The original JAR/log/
fixture are retained in `audit/ordinary-slap-spin-delivery-red.json`; an ordered native fence
now precedes the unchanged state/cancellation assertions on 26.1.2/26.3, and those pass with
unchanged production JARs. Earlier passing 26.2 scenes used fixed ticks. Three manually
inspected inventory/handshake images are retained in `audit/ordinary-slap-visual-spot-check.json`;
this is a limited spot-check, not pixel-level certification across all targets/effects.
Held-fish-at-start and independent configuration entry, real observers, actual airborne/
travel/respawn scenarios, lag and full effects/audio remain open.
Do not regenerate earlier 267-test current-matrix reports against this expanded source tree.

## Strong QTE Audit Acknowledgement

A subsequent test-only follow-up proves a false-rejection path in the native workflow audit.
It used to sample `pressedThisWindow` on the following tick, although the next QTE window
resets that flag. With the audit listener before the native input listener, a 350ms stall
after an accepted stage-2 key lets the server advance/open stage 3 before that sample.
The original audit then throws even though the captured native callback accepted G inside
the original green zone. `audit/strong-qte-ack-baseline.json` retains the unchanged installable
NeoForge 26.2 archive, both clients' logs, crash, original fixture and observing callback source.

The audit now records the actual callback's acceptance together with its stage/green-start
identity, before another window can reset the flag. The production callbacks run once in
their original order. All six unchanged installable mods pass the separate 13-phase natural
strong workflow with the same post-acceptance stall. Both before-input and after-input audit
orders occur naturally and are checked separately. Both 26.2 loaders also pass with tracing
and deliberate delays disabled. A 500ms delay before native input produces an actual missed
green zone, and the corrected audit still rejects it (`audit/strong-qte-miss-control.json`).

`audit/strong-qte-ack-verification.json` checks exact phases, both clients' states, all six native
presses/green clocks, installed mod/PAL hashes, both callback orders, and all three fresh Fabric
development-server XML suites (300 cases each). The earlier full packaged 132-phase/reconnect
checkpoint remains unchanged. No new full matrix, gameplay fix or modified QTE window is claimed.
The earlier uninstrumented Fabric failure is consistent with this reproduced false rejection,
not directly proven to have the same cause. Broader feature certification remains open.

The investigation also caught host OS `getfsstat` waits during vanilla storage diagnostics
and autosave free-space checks. The complete first NeoForge dump was not retained; the later
Fabric autosave dump is retained, not substituted for it. An opt-in test-only storage mixin
skips global diagnostic enumeration and queries real usable bytes on the world directory,
preserving the original low-space check. It neither modifies mounts nor ships in release JARs.
These probes used that opt-in; normal Prism startup is not certified by them. The prolonged
storage-stalled Fabric development suite had one `perfect_dap_newer_freeze` assertion failure;
the original log/XML/fixture and blocked stack are retained. Subsequent unchanged fixtures pass,
but no PerfectDap gameplay fix or direct attribution of that assertion is claimed. See
`audit/strong-qte-startup-wait.json` and `audit/strong-qte-storage-suite-red.json`.

Reproduce the scoped probe with Java 25 and the completed packaged fixture world available:

```sh
./gradlew -Ptarget_minecraft=26.2 -Ppackaged_workflow_only=true -Pqte_trace=true -Pqte_accept_stall_ms=350 -Pqte_local_storage=true -Pqte_probe_label=StrongTimingStallFixed -I scripts/verify-packaged.gradle verifyPackaged
node scripts/collect-strong-qte-ack-verification.mjs
```

For Fabric, run from its project with `-I ../scripts/verify-fabric-packaged.gradle`. The collector
requires all six completed focused runs plus the two `StrongTimingQuiet` controls. Use
`-Pqte_before_stall_ms=500` instead of the accepted stall for the expected-failure control;
it must not be counted as a passing workflow. All optional diagnostic flags default off.

## Held-Fish And Independent Slap Input

The retained official NeoForge 1.21.1 and modern Fabric 1.21.11 sources both reject nonempty
main hands at client/server charge start, gate the shared receivers only on `enableDap`, yet
support COD/SALMON/PUFFERFISH/TROPICAL_FISH at slap release. This follow-up fixes that local
input/configuration mismatch; it does not claim a newer upstream publication.

`audit/slap-input-baseline.json` retains 21 registered-server-receiver cases against the
preceding installable NeoForge 26.2 JAR: fifteen regression failures and six controls. The
server cases seed charge age and use the original real-time impact. Their configuration
changes run in 21 distinct native test environments. The first draft accidentally started
the `swap_empty` case empty; its original 14-failure result and corrected fixture are kept
separately, not counted as a second gameplay bug. A separate actual two-client old-JAR run
passes idle, then rejects bound G while holding COD; `audit/slap-input-native-baseline.json`
retains its installed mod/PAL, logs, crash, launch classpaths and fixture without clock seeding.

The shared input now permits only empty hands or the four raw fish. Server configuration
authorizes slap independently of dap. Accepted fish/slap-only charges retain player/world
identity, synchronize normal charge progress with fire zero, clear Heaven readiness, and
cannot match a dap partner or use the normal-facing confirmation path. Invalid-item swaps,
cleanup, logout and disabled slaps cancel; short/missed releases retain the existing whiff
behavior without becoming a dap. A fish-to-empty swap retains slap intent. Existing empty-
handed dap charge, effect durations, strong-slap priority, payloads and protocol ordinals remain.
Only `ChargedDapHandler`, `SlapHandler`, and `client/ChargedDapClientHandler` change production
class families relative to the preceding complete packaged checkpoint.

All six targets pass 321 development-server tests: 320 mod cases plus one built-in case,
including all 21 new input cases and 175 codec round trips. All six changed installable mods
also pass the separate four-phase native COD input probe with daps disabled before startup:
actual G charge/release, both clients' PAL state, victim inventory closure/camera/flash/entity,
and complete charge/first-person/animation recovery. No charge/result clock is seeded there.
The socket host/guest load the actual mod and merged PAL archives, without loose main classes
or Maven PAL dependencies. The optional test-only storage query is recorded per probe and
does not ship in any installable mod.
Both 26.2 loaders additionally pass all four raw fish through native held-G input with daps
enabled: eight probes beyond the six dap-disabled COD checks, fourteen focused runs total.
The strict report is `audit/slap-input-progress.json`. It checks exact native XML/phases,
both clients' recovery, actual installed mod/PAL hashes and startup configuration, all six
JAR entry inventories, the recorded official-source mismatch and retained old-JAR failures.
Thirty-one changed class entries stay within the three intended source families (including
nested debug-line changes); the sole added entry is `ChargedDapHandler$SlapCharge`.
Fabric's launchers filter development main/PAL components and their native audits reject
such classpath entries and verify actual code origins; these runs did not emit Fabric
classpath JSONs. NeoForge classpath JSONs are retained. Missing Fabric snapshots are not
reconstructed or substituted with NeoForge snapshots.

With each target's earlier packaged fixture world available, reproduce a focused run with:

```sh
./gradlew -Ptarget_minecraft=26.2 -Ppackaged_slap_input_only=true -Pslap_input_dap=false -Pslap_input_label=SlapHeldCodDapOff -Pslap_input_local_storage=true -I scripts/verify-packaged.gradle verifyPackaged
node scripts/collect-slap-input-verification.mjs
node scripts/collect-slap-input-verification.mjs --recheck
```

Use the Fabric init script from its project for that loader. Other fish use
`-Pslap_input_fish=salmon`, `pufferfish`, or `tropical_fish`; daps
default on, and labels `SlapHeldCodDapOn`, `SlapHeldSalmonDapOn`, `SlapHeldPufferfishDapOn`,
`SlapHeldTropicalFishDapOn`. The collector requires all six native COD/dap-off runs, the eight
26.2 dap-on runs and six completed development server suites. `--recheck` only rehashes
retained evidence recursively and checks the source fingerprint; it does not rerun Minecraft.

This is not a fresh six-target full 132-phase/15-phase reconnect checkpoint. Those older full-matrix
artifacts remain historical after the production input change. Full feature parity, actual
Prism use, physical keyboard input, acoustic output, third observers and broader lifecycle/
overlap/optional-addon behavior remain open.

### Current 26.2 Packaged Refresh

Both changed installable 26.2 mods pass the full 132-phase socket scenario and rendered client
checks, including creative inventory, model transforms, native packet fences, PAL, camera and
actual menu-disconnect recovery. Both also pass 321 enabled server cases, the one-case disabled
profile with 15 gates off, and eight independent-QTE cases. Native mod/PAL origins and installed
hashes are checked in every profile. These are separate component runs on unchanged production
JARs, not one continuous scenario. `audit/slap-input-packaged-progress.json` records only these
two targets; the other four full packaged profiles and separate reconnect probes still need
a current rerun.

The first Fabric dedicated-server launch timed out before gameplay in vanilla storage
enumeration. Its complete main-thread dump shows `BsdNativeDispatcher.getfsstat` under
`SystemReport.putStorage` / `CrashReport.preload`. Raw logs, installed artifact and driver are
retained in `audit/slap-input-fabric-startup-wait.json`. The retry uses the existing opt-in
test-only storage workaround; no production code or system mount changes were made.

### Aerial Slap Completion Epoch

A later dedicated-server run failed only the aerial-completion assertion. The original test
waited 3400ms from attack entry, but the original three-second look release starts at impact.
A controlled callback stall on the same installable Fabric mod proves an early assertion with
261ms still left on the valid release deadline (`audit/aerial-slap-epoch-baseline.json`). The
earlier uninstrumented failure is consistent with, not directly traced to, this path.

The test now observes the actual native look-lock/release packets, requires one of each and
at least a three-second native hold, and bounds missing completion at six seconds. This does
not extend a gameplay window or change a release timer. An installable NeoForge run measures
a complete 500ms callback stall and observes the expected roughly 3.5-second hold; Fabric's
quiet installable enabled/disabled/independent-QTE profiles pass without the stall. Quiet
development suites are refreshed across all six targets. An intentional early post-impact
cleanup produces a roughly 2ms hold and is correctly rejected by the stronger assertion.

That early-cleanup development run also failed `flair_window_partner_handoff`. Its logs/XML
are retained in `audit/aerial-slap-early-release-control.json`; no cause or gameplay fix is
claimed for that separate failure. The first fixed Fabric probe requested 500ms but did not
measure its actual stall; the subsequent NeoForge probe explicitly measures it. The strict
follow-up is `audit/aerial-slap-epoch-verification.json`. Full feature parity remains open.

After the relevant runs, collect/recheck the current scoped evidence with:

```sh
node scripts/collect-slap-input-verification.mjs
node scripts/collect-aerial-slap-epoch-verification.mjs
node scripts/collect-slap-input-packaged-progress.mjs --targets=26.2
node scripts/collect-slap-input-packaged-progress.mjs --recheck
```

The packaged collector defaults to all six targets; explicit selection is recorded, never
silently inferred from available passing logs. Do not use it to claim unexecuted profiles.
The measured aerial server probe uses `-Paerial_lock_stall_ms=500 -I scripts/verify-aerial-slap-timing.gradle`;
`-Paerial_early_cleanup=true` is an expected-failure development control, not a passing suite.

## What The Preceding Packaged Checkpoint Establishes

- 300 GameTests on both loaders/all three versions: 299 mod tests and one built-in test.
  All 175 declared gameplay codecs round-trip.
- Thirty-three ordinary-slap server cases and socket phases 121-132 cover the scoped ownership
  fixes and natural weak/front/fish input/recovery described above. Separate 15-phase reconnect
  probes preserve the original earned strong-slap expiry and exercise a seeded second cure.
- Separate disabled-feature profiles on all six targets verify those 175 codecs with 15
  registration gates off. `/sit`'s receiver, native command toggle and maintenance work with
  daps disabled. Both loaders use installable mod/PAL jars for enabled, disabled and independent-
  QTE startup profiles. Charge start/release rejection receivers are also
  checked with daps disabled at startup; they acknowledge without starting gameplay.
- Native server checks include grab/shield/throw/lifecycle regressions, interrupted groups,
  ready interactions, Black Flash probability/zone, Todo step-height/fluid walking/cleanup,
  barriers, hype caps, pact counting/duration and actual crafting-menu ingredient consumption.
- Real loopback host and guest verify mount, vanilla shift dismount, shield entry/return,
  drop, escape, Spin Yeet roles/roll/release, Bros pairing/end and hand-spin orbit/release.
  The sustained-spin addendum keeps the pair past the client's watchdog timeout.
- The expanded network flow drives bound G state, preserves an ongoing charge through an
  unrelated pair's synthetic result broadcast, cancels pending partners while G stays held,
  rejects a server-only cooldown, and completes tier-1 PAL charge/hit and first-person/movement
  recovery on both clients. Server charge clocks are controlled; exact impact audio/damage,
  every tier, physical key events and interrupted delayed effects remain unverified.
- Eight handshake server cases cover arming/expiry, four directional combinations, input
  guards, clashes, watchdog, lifecycle cleanup, stale-work reentry and invalid ordinals.
  The two-client flow drives bound movement-key mappings and verifies streak/cancellation.
- Eight slap-bury cases cover solid support, drift/suffocation callbacks, jump timing, mining
  cancellation/creative rescue, timeout, cleanup, invalid targets and disable. Real clients
  exercise the aerial-slap entry, bound jump handler and a native creative mining packet.
- Eleven generic-pose server cases check all four C2S actor identities, current-session lookup,
  pose/animation bounds, finite progress/sentinel values, feature gates and legitimate relay.
  The GPU client invokes registered callbacks and sends semantic-invalid native packets followed
  by a valid ordered delivery marker. Network phases 33-36 check isolation, relay and cancellation
  on both socket clients. No arbitrary byte-stream, flooding or full reconnect test is implied.
- Eight QTE cases check registered input/tick dispatch with daps disabled. Separate cold-start
  profiles keep slap/high-five enabled, and fully-disabled profiles require the shared receiver.
  Socket phases 37-43 use actual server ticks and bound G/H inside the displayed windows,
  verify two successful callbacks and one timeout, and require both clients to clear the HUD.
- Nineteen ordinary-timeline/positioning cases wait real time for tier 0-2 impact-sound/reset
  completion and cancellation, preserve new interactions during re-entry/handoffs, and exercise
  invalid participants, creation/tick-time identity, callback re-entry and the 100-tick fallback.
  Socket phases 44-47 retain a replacement visual for 45 client ticks past interruption, then
  verify PAL and first-person recovery. Exact damage, knockback and every audiovisual branch
  are not established by the native sound/custom packet counts.
- Client scene checks all 116 declared receivers, actual PAL `shake_up_down` playback, handshake
  HUD/control packets, buried movement freeze, native push-out suppression/recovery, and
  inherited clothing transforms on wide/slim models for grabbed/thrown/raised-hand poses.
- Integrated GPU fixtures open and render the creative inventory; retain native pose snapshots;
  resolve Black Flash in PAL's runtime registry; receive actual effect/control packets; render
  silhouettes, chrome/grade/chroma/radial effects, lightning and Todo aura/afterimages;
  verify cancellation and concurrent hand-spin observer-track retention/expiry; exit normally.
- PAL parses 153 files / 155 named animations, resolving 116 animation constants checked.
  Static inventory finds 137 direct references and no missing animation/sound/subtitle entries.
- Four post-effect definitions pass Minecraft's actual codec. Configured mixin member audit
  checks 25 available targets; the optional MCA target is absent.
- Geometry harness checks immutable capture/submission, attributes and transforms. The 26.3
  adapter additionally retains the new UV3 attribute.
- Release audit checks exact dependency metadata, selected entity/input/shader adapters,
  packaged feature classes/effects/item model, SHA-512, and absence of Fabric adapters/test content.

Most server fixtures discard outbound packets; charged-dap/generic-pose/shared-QTE/ordinary-timeline
cases capture watched custom packets, and ordinary-timeline cases also capture vanilla sound packets.
These fixtures preserve native teleport operations rather
than inheriting FakePlayer's no-op teleports. The two-client tests independently check transport.
Neither method is a complete physical-input/third-observer/audio playthrough.

## Local Fixes And Version Adapters

- Preserved grab-dismount synchronization, forced player mounting, server-aware pending-throw/
  group cleanup, holder pose on shield return, normalized throw input and enable switches.
- Fixed missing high-five/dap and Spin Yeet client registrations, fusion control reception,
  unrelated-pair Spin Yeet cancellation, rebound Spin Yeet input and launched-state cleanup.
- Hand-spin observer state is per pair; ordinary observer updates refresh the participant
  watchdog. One nearby pair can no longer overwrite another's rendering track.
- Handshake delayed work is server-tick-owned and pair-token-scoped; cancellation and reentry
  cannot leave old teleports/effects acting on a replacement session. Invalid ordinals are ignored.
- Fabric camera extraction preserves native viewing direction; the previous yaw/pitch conversion
  reversed the scene. All six client scenes check the native/extracted direction invariant.
- Modern clothing inherits parent transforms; obsolete pose copies no longer apply them twice.
  Bros and hand-spin movement locks use actual client session state without suppressing the
  movement-key mappings consumed by their own handlers.
- Ready Hug/huddle/high-five-pass interruption releases partner state; pass cancellation
  removes scheduled teleports/effects and both players' slow modifiers. Its enable switch
  and pact hold duration are now honored. Sit initialization is independent of dap enablement.
- No-grief terrain checks cover ground pound, meteor, thrown fire/wall/trail, Bros rush and
  Spin Yeet. Additional explosion/fire guards cover legendary dap, fusion and spear impact.
- 26.1.2 has native entity/client access, knockback, item-submission, blending and PIP adapters.
- 26.3 has RenderPearl types/pipelines, SDL input, entity/swing/noise adapters, new GameRenderer
  update/extract/render hooks, explicit shader locations and color-attachment declarations.
- Fixed malformed Mahito PNG encoding, modern hood model, Todo HUD sprite alias, subtitles,
  hug/duplicate animation names and absent ground-pound animations. The official modern clean-dap
  and follow recordings replace two aliases, with subtitles restored. Only `dap.hit` still uses
  a shipped alias; the unused uppercase MP3 is excluded from the JAR.
- The NeoForge builds require no Fabric API, Forgified Fabric API, Connector or `net.fabricmc` adapter classes.
  NeoForge itself can use a Fabric-hosted Sponge Mixin artifact; PAL's merged release supports
  both loaders without requiring Fabric API on NeoForge. Use the official merged PAL download.
- NeoForge's network protocol is version 4. Use matching loader/version builds throughout a
  session; cross-loader multiplayer compatibility has not been certified.

## Remaining Work

[FEATURE_VERIFICATION.md](FEATURE_VERIFICATION.md) lists every feature group's exercised
paths and remaining branches. Complete charged/Heaven/fire/redap/group sequences, Bros shield shatter/reformation,
hand-spin strength/monke branches, hood/cuff workflows, full lifecycle travel/respawn/reconnect,
physical keybindings, third observers, sound and optional Punchy/MCA/EMF/shaderpacks still need
broader playthroughs. The dormant upstream `enableDapFusion` setting is not advertised as a
working new entry point. No complete feature-parity or add-on compatibility certification is made.

Source-review follow-ups remain open as well: full per-ability authorization of valid
self-reported poses/animations, other payload validation, flooding and integrated-server
concurrency stress; pair-owned cancellation of remaining legendary/fire/Heaven delayed effects
and queued positioning slides/yaw; and complete QTE-consuming ability sequences/overlap beyond
the shared routing fixtures. Ordinary tier 0-2 cue ownership does not establish those paths.
An uninterrupted completed tier-1 sequence does not establish those behaviors.

The published held-fish/input builds now have a full six-target packaged client/network matrix.
The subsequent strong-only candidate also has complete six-target runtime, world-switch and
full-duration same-server controls. A fresh full runtime/lifecycle matrix for the newer huddle
candidate, three-to-ten-player huddles, broader input/configuration overlaps and other world
state ownership remain open. These checkpoints do not resolve the unclassified hand-spin failure.

The PAL distribution archive/checksum audit is in `audit/pal-distributions.json`. Packaged
audits passed on all six profiles after the modern-variant additions, with the actual mod/PAL
merged JARs and without loose main classes or Maven PAL/Mocha/service components. NeoForge
checks enabled/disabled/independent-QTE servers, GPU and two packaged clients; Fabric checks the same server configurations,
packaged client, native commands, integrated GPU scene and two packaged network clients. These use development loader launchers,
not a Prism production installer, and are not full feature certification.

## Reproduction

The preceding full packaged checkpoint is retained in `audit/ordinary-slap-current-matrix.json`.
Its collector expects the historical 300-case source/artifacts, not the later 321/328-case
input fixes. Do not regenerate it using changed JARs. Cache the pinned animation library with:

```sh
node scripts/cache-audit-pal.mjs
```

The new focused huddle probe uses `-Ppackaged_huddle_probe=true` and
`-Phuddle_probe_cancel=true` for cancellation or `false` for normal fill/break/reward. Give
the runs separate `-Phuddle_label=HuddleCancellationTimersFixed` and
`-Phuddle_label=HuddleCompletionTimersFixed` labels. Use the normal packaged loader init script
and target property described below; Fabric also needs `-x runGameTest`. The strict local
collector is `node scripts/collect-huddle-progress.mjs 26.1.2 26.2 26.3 --require-complete
--require-servers`. It requires the retained local negatives/strong-only checkpoint, installed
mod/PAL hashes, exact ordered acknowledgements, unchanged protocol instructions, exact server
XML sets and zero surviving effect-timer markers. It does not run tests or certify full parity.

The six current packaged Gradle launchers require 132 normal socket phases plus actual menu
disconnect recovery. Run the separate `-Ppackaged_rejoin_only=true` probe afterward for the
same loader/target; it preserves the normal logs and records its own 15 phases. Use the target's
`verify-packaged.gradle` (NeoForge), or both `verify-fabric-server.gradle` and
`verify-fabric-packaged.gradle` init scripts (Fabric), with `-Ptarget_minecraft=<version>`.
`-Pnormal_only=true -I scripts/verify-network.gradle verifyNetwork` is the focused NeoForge
development probe, now continuing through the strong-input and natural workflow phases too. The fourteen-case packaged negative baseline uses
`-I scripts/verify-normal-facing-baseline.gradle verifyNormalFacingBaseline` and the retained
preceding perfect JAR, without swapping production sources. Do not regenerate the old partial
reports after advancing beyond their recorded scope.

The focused strong-input probe is `-Pstrong_input_only=true -I scripts/verify-network.gradle
verifyNetwork` (phases 104-107). Its sixteen-case packaged negative baseline uses
`-I scripts/verify-strong-slap-baseline.gradle verifyStrongSlapBaseline` and the retained
preceding normal-facing JAR. The natural arming/six-stage/status workflow is the separate
`-Pstrong_workflow_only=true -I scripts/verify-network.gradle verifyNetwork` probe (108-120).
It is also included in every full packaged run. Do not regenerate earlier current-matrix
reports using the new 132-phase output; their original counts and evidence remain historical.

```sh
./gradlew -I scripts/verify-network.gradle build runGameTestServer verifyNetwork runClientVerification verifyGeometry verifyMixinTargets verifyPostEffects verifyAnimations verifyRelease
./gradlew -I scripts/verify-disabled-features.gradle runGameTestServer
./gradlew -I scripts/verify-qte-configuration.gradle runGameTestServer
```

Add `-Ptarget_minecraft=26.1.2` or `-Ptarget_minecraft=26.3` for the other targets. Output is
isolated under `build/versions/` for non-default targets. **Run one target audit at a time:**
Gradle task history may remove previous profile class outputs, and network fixtures share a
loopback port. Do not switch profiles while a development client is still using those classes.

Generated release reports live under each target's `build/.../reports/release-audit.json`.
`scripts/collect-verification.mjs` checks the saved validation log markers and artifact hashes
before producing `audit/full-port-verification.json`; it is not a substitute for executing tests.
That report and `audit/loader-port-verification.json` are earlier milestones. The
`scripts/collect-modern-variant-verification.mjs` requires passing packaged logs, matching
mod/PAL/audio hashes and current movement-lock bytecode on all six profiles before producing
`audit/modern-variant-verification.json`. It does not run the tests for you.

The historical `scripts/collect-server-suite-verification.mjs` checks exact Fabric XML test sets,
all six disabled-protocol results, fresh native-bootstrap regressions and artifact-matched
client/network evidence before writing `audit/server-suite-verification.json`. It requires
Node.js, `unzip` and `xmllint`. The earlier client checkpoint is retained as provenance.
The earlier `scripts/collect-charged-dap-verification.mjs` checkpoint requires fresh packaged server/client/
network results for all six changed artifacts, all 20 charged-dap markers, exact Fabric XML
cases, all disabled profiles and matching installed mod/PAL hashes before writing
`audit/charged-dap-verification.json`. Its pre-fix reproduction log is a development run;
passing packaged results do not turn the server fixtures into live charged-dap playthroughs.
With `--live`, that collector instead writes `audit/live-charge-verification.json`, retains the
earlier charged-dap checkpoint as provenance, and requires all 22 server cases, both clients'
acknowledgements for phases 21-32, native movement recovery and disabled charge rejection.
With `--pose`, it instead writes `audit/pose-packet-verification.json`, retains the live-charge
checkpoint, and requires all 91 tests, 11 generic-pose markers, fenced client rejection and
both clients' phase 33-36 acknowledgements. Installed mod/PAL hashes must match every profile.
Collectors validate saved evidence; they do not execute the Gradle suites.
With `--qte`, the collector writes `audit/qte-routing-verification.json`, retaining the pose
checkpoint. It additionally requires all eight QTE routing cases, exact independent-startup
XML case sets/configuration, native fully-disabled receiver checks, and both clients' phase
37-43 acknowledgements. Fabric's packaged-server task now checks three isolated configurations:
enabled, 15 gates disabled, and daps disabled with slap/high-five enabled. The equivalent two
At that historical checkpoint NeoForge configuration profiles used development classes, not
packaged-only classpaths; the ready-charge checkpoint upgrades both to installable JARs.
With `--timeline`, it instead writes `audit/ordinary-dap-timeline-verification.json`, retaining
the QTE checkpoint. It requires all nineteen timeline/positioning markers, current packaged
server/client/network results, phases 44-47 on both clients, and the checksum-pinned previous
JAR's sixteen failing cases plus three passing completion controls. The separate development
pose-echo failure log remains identified as such, not substituted for a packaged baseline.
With `--flair`, it instead writes `audit/flair-window-verification.json`, retaining the ordinary
checkpoint. It requires all 23 flair markers, phases 48-53 on both clients, both burial delivery
fences in every rendered client, exact baseline XML with nine failures/fourteen controls,
current installed mod/PAL hashes, startup configuration checks and the fresh upstream recheck.

```sh
./gradlew -Ptarget_minecraft=26.2 -I scripts/verify-flair-baseline.gradle verifyFlairBaseline
node scripts/collect-charged-dap-verification.mjs --flair
```

The baseline task uses `/private/tmp/dap-before-flair-windows.jar` and checks it against the
ordinary-timeline checkpoint. The collector validates saved evidence; it does not run the suites.

With `--clean`, it writes `audit/clean-dap-verification.json`, retaining the flair checkpoint.
It requires all seventeen clean-tier markers, 62 network phases with both clients' phase 54-62
acknowledgements and movement checks, the twelve-failure/five-control baseline XML, current
installed JAR hashes, startup profiles and the fresh upstream metadata recheck. The separate
development-client first-person failure is identified separately from the packaged server baseline.

```sh
./gradlew -Ptarget_minecraft=26.2 -I scripts/verify-clean-baseline.gradle verifyCleanBaseline
node scripts/collect-charged-dap-verification.mjs --clean
```

This baseline task uses `/private/tmp/dap-before-clean-dap.jar`, checks it against the flair
checkpoint's SHA-512, and runs only the seventeen clean cases against the old mod and pinned PAL.
`-Pclean_only=true -I scripts/verify-network.gradle verifyNetwork` runs the focused development
two-client phase 54-62 sequence; it is not a substitute for the full packaged 1-62 matrix.

With `--facing`, the collector writes `audit/facing-dap-verification.json`, preserving the clean
checkpoint. It requires all twenty-one facing markers, 72 phases and both clients' phase 63-72
acknowledgements, movement checks and impact delivery, the seventeen-failure/four-control
baseline XML, exact enabled XML case sets on both loaders, current installed mod/PAL hashes,
startup configuration profiles and the fresh upstream metadata recheck.

```sh
./gradlew -Ptarget_minecraft=26.2 -I scripts/verify-facing-baseline.gradle verifyFacingBaseline
node scripts/collect-charged-dap-verification.mjs --facing
```

This baseline uses `/private/tmp/dap-before-facing-dap.jar`, checked against the clean
checkpoint SHA-512. `-Pfacing_only=true -I scripts/verify-network.gradle verifyNetwork` runs
the focused development phase 63-72 sequence, not the full packaged 1-72 matrix. The focused
clean-only command now continues into this facing sequence after its original phases.

With `--ready-charge`, the collector writes `audit/ready-charge-verification.json`, preserving
the facing checkpoint. It requires all thirteen readiness markers, 82 phases with both clients'
phase 73-82 acknowledgements and movement checks, the exact nine-failure/four-control baseline
XML, current installed JAR hashes, startup profiles and the fresh upstream metadata recheck.
The local initiating-client PAL/first-person failure is a separate development run after server
fixes, not the packaged baseline. The grab/catch-ready control preserves upstream intent.
This mode also requires NeoForge's `ProtocolDisabled` and `QteIndependent` installable-JAR
profiles, their exact XML case sets/configurations and matching installed hashes. Earlier
NeoForge checkpoints used separate development configuration profiles.
`-Ppackaged_server_only=true -I scripts/verify-packaged.gradle verifyPackaged` refreshes only
the three NeoForge headless profiles and writes `server-result.json`. It does not rerun or
replace client/network evidence; the collector requires their retained result and installed
mod/PAL hashes to match the same artifact. The forced flair tick-boundary probe is separate:
`-I scripts/verify-flair-tick-boundary.gradle runGameTestServer` selects one test and enables
the test-only stall, never a release configuration.

```sh
./gradlew -Ptarget_minecraft=26.2 -I scripts/verify-ready-charge-baseline.gradle verifyReadyChargeBaseline
node scripts/collect-charged-dap-verification.mjs --ready-charge
```

The baseline uses `/private/tmp/dap-before-ready-charge.jar`, checked against the facing
checkpoint SHA-512. `-Pready_only=true -I scripts/verify-network.gradle verifyNetwork` runs
only development phases 73-82. The earlier focused commands now continue into this sequence.

The non-facing perfect follow-up preserves that historical report. The current-runtime collector
checks exact enabled/disabled/independent-QTE XML, installed mod/PAL hashes, the fourteen-case
eleven-failure/three-control baseline and all six full 92-phase socket flows:

```sh
./gradlew -I scripts/verify-perfect-dap-baseline.gradle verifyPerfectDapBaseline
./gradlew -Pperfect_only=true -I scripts/verify-network.gradle verifyNetwork
./gradlew -Pflair_only=true -Pflair_slow_ticks=true -I scripts/verify-network.gradle verifyNetwork
node scripts/collect-perfect-dap-progress.mjs
node scripts/collect-charged-dap-verification.mjs --perfect
node scripts/collect-charged-dap-verification.mjs --perfect-current
```

`--perfect-current` writes `audit/perfect-dap-current-matrix.json` after strict current checks,
including recreated official-source checks and retained evidence. `--perfect` additionally
requires historical raw diagnostics; it cannot complete after the temporary cache loss, and
`audit/perfect-dap-verification.json` has not been generated. Do not regenerate the old partial
progress report, whose scope predates the six-target completion. `node scripts/cache-audit-pal.mjs`
restores checksum-pinned merged PAL distributions from retained evidence (or their published
download URLs). The three current packaged launchers use `.audit-cache/dependencies/`, with
`-Ppal_distribution=/absolute/path.jar` available as an override. Historical baseline launchers
still name `/private/tmp/` inputs and need explicit restoration before reuse. The slow-client flag is an opt-in fixture probe, not
a release or normal packaged configuration. `-Pperfect_only=true` runs phases 83-92, and the
earlier focused modes now continue through them too. That checkpoint used 92 phases; current
packaged harnesses require 132. The preceding disconnect checkpoint used 120 phases.

The saved NeoForge 26.2 pre-fix archive can be rechecked without swapping source files:

```sh
./gradlew -Pbaseline_artifact=/private/tmp/dap-before-ordinary-timeline.jar -I scripts/verify-timeline-baseline.gradle verifyTimelineBaseline
```

This task selects the nineteen timeline cases, checks the archive against the QTE checkpoint's SHA-512, strips loose main/PAL
classpath content, installs the old mod and pinned PAL jars, and runs the current test mod.
Its expected Minecraft exit is sixteen required failures; the Gradle task succeeds only when
those exact regressions and all three positive controls appear.
It also records the five saved live failure checkpoints. It does not execute tests for you.

From the repository root, NeoForge packaged audits use
`./gradlew -I scripts/verify-packaged.gradle verifyPackaged`. From the `fabric/` directory,
use `sh ./gradlew -I ../scripts/verify-fabric-packaged.gradle verifyPackaged` for Fabric.
The latter checks client startup, native commands, the integrated visual scene and two packaged
network clients, but not a dedicated server. Both strip PAL's Maven core and
Mochafloats/service libraries and verify actual mod/core/controller code origins in the installable JARs.

Run the packaged Fabric enabled/disabled server suite with
`sh ./gradlew -I ../scripts/verify-fabric-server.gradle verifyPackagedServer` from `fabric/`, adding the
target property for the other versions. `sh ./gradlew runGameTest` from that directory runs the shared suite
with development output; Fabric `build` also includes this test through the standard API setup.
