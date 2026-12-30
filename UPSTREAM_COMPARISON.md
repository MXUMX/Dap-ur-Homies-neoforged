# Upstream Release Comparison

Final delivery notes are in `RELEASE_NOTES_26X.md`. The held-item boundary comparison additionally
checks the retained legacy and candidate installable JARs: the candidate over-restricted four
legacy preconfirmation/release cases. The final guard restores them while keeping active raw-fish
charges out of dap matching (`audit/dap-item-baselines.json`). This is a local correction, not a
new upstream publication. Historical checkpoint counts below are unchanged.

Latest recheck: 2026-12-30 UTC. A fresh live [Modrinth API response](https://api.modrinth.com/v2/project/dap-ur-homies/version)
has the same 20 version IDs, file identities/hashes, loader/Minecraft tags, release types and
publication dates as the retained December 29 catalog. The structured comparison reports zero
added, changed or removed records in those fields, and zero releases newer than the pins.
The raw response/comparison are retained locally as `.audit-cache/upstream/modrinth-20261230.json`
and `modrinth-20261230-comparison.json`. Hash-object key ordering is compared structurally, not
as serialized JSON text. Binaries were not downloaded again for this metadata-only refresh.
The browser-visible [CurseForge files index](https://www.curseforge.com/minecraft/mc-mods/dap-ur-homies/files/all)
shows 13 results with the known November 6 releases, but its current crawler copy is six days
old. The December 11 direct fetch returned HTTP 403; no new direct fetch was made in this
refresh. This is not an independent fresh full CurseForge catalog check.
The inspected official StrongSlapHandler variants also use UUID-global neck status and JOIN
resends. The actual different-world leak was reproduced against our published 26.2 binaries,
not by running the official 1.21.x binaries. The local ownership correction is tracked separately.

## Air-Control Follow-Up

Both retained official GrabInputHandler variants send only nonzero airborne movement input;
their GrabMechanic retains that last input and applies .025 steering acceleration each tick.
A native preceding-port NeoForge 26.2 workflow reproduces continued acceleration after A is
released, before throw cleanup. The local client now sends one final neutral packet and
resets its sending flag; only GrabInputHandler changes in the shipped JARs. All six targets
pass four-direction native steering/release and a separate unchanged elytra/Space workflow,
including one native boost, paired glide and supported landing/control recovery. Fresh 403
server cases pass per target. Creative and input/range/camera/recovery fixtures, same-JAR
controls and two unresolved Fabric 26.3 first-run misses with passing unchanged retries are
recorded in FULL_PORT_PROGRESS.md. This is not an original-1.21.x runtime or full balance claim.

## Modern Spear Follow-Up

Modern Fabric's active held-spear/trident gate, configurable item-ID tokens and `spearAnyItem`
are now in both port input and server eligibility. New-install aim/turn/speed/hit-radius
defaults match that source; saved explicit tuning is preserved. The active client now sends
steering acknowledgements, and the server falls back to its existing steering when no recent
acknowledgement is available. Networked flying flags feed player-render snapshots, including
the version-specific 26.3 renderer. Two new payloads raise the NeoForge protocol to 6.
All six targets pass native ordinary/missile grab/throw/steer/impact/recovery and 415 installed-
server cases/178 codecs. The local spent-missile guard prevents the legacy branch from falling
through into an ordinary strike after impact. Retained native extra-attempt and byte-identical
development negatives distinguish that fix from audit-only target-identity/aim/launch/late-state
corrections. Creative/input/NPC fixtures, unattributed misses and uncertified modes, including
passive no-input ride history, are explicit in the
[spear checkpoint](FULL_PORT_PROGRESS.md#core-modern-spear-checkpoint). This is retained-source
comparison and local runtime proof, not an official 1.21.x runtime or full-feature claim.

## Sike Follow-Up

Retained modern Fabric HighFiveClientHandler tracks the right-click edge only while the
hand is already raised and resets it otherwise. Its Sike stun also retires with unconditional
false-freeze and animation-zero packets. Native preceding-port negatives reproduce accidental
handshake arming from pre-held use, then a victim thaw during the longer G/NOYA follow-up.
A false-freeze-only guard is insufficient because the animation-zero receiver also clears
HighFive client freeze state. The local correction tracks the actual use edge and guards
both old retirement packets by active follow-up ownership; completion/cancellation explicitly
retires the victim animation. No original prompt/damage/animation/slow clocks or assets change.

All six targets pass normal follow-up, unanswered timeout, active mutual fake-out and a
fresh-use handshake arm/disarm control, with 419 installed-server cases/178 codecs per target.
Both-client snapshots, actual input sends, sustained input freeze, damage/launch and recovery
are retained with exact JAR/PAL installs and the three negatives. Only the three documented
high-five/Sike modules change; nested-class disassembly remains equivalent. Survival/food/
terrain/input fixtures and remaining scope are in the
[Sike checkpoint](FULL_PORT_PROGRESS.md#core-sike-follow-up-checkpoint). These are retained-
source comparisons and local runtime checks, not official 1.21.x runtime reproductions.

## Bros Follow-Up

Modern retained official Fabric initializes animation clocks for Bros end ordinals 131/134;
the official NeoForge-derived port lacked both entries. The preceding port completes native
G/H arming, shared movement and four normal abilities, but host Shift exit leaves both clients'
first-person mode active after their end clips stop. Adding only the missing first-person
stop call is insufficient because the existing ten-tick expiry never starts. Both states
now enter the ordinary timed-animation group, matching modern Fabric's clock initialization,
and their original expiry explicitly stops local first-person mode. Both inspected upstream
variants lack that explicit stop; original 1.21.x runtimes/older library behavior were not run.

The native test preserves original movement, ability costs, health sharing and cooldowns.
Its phase-gate/Pulse-overlap and stationary NoAI actor negatives are explicit fixture
corrections, not gameplay fixes. Keybind wording also corrects an earlier unsupported promise:
both inspected Bros handlers use shared W/A/S/D/sprint/mouse input and automatic stepping,
not a dedicated jump control. Normal gameplay evidence and remaining shatter/reform scope are
in the [Bros checkpoint](FULL_PORT_PROGRESS.md#core-bros-checkpoint).

All six packaged targets pass the full normal workflow, with both actors finishing at
18.54 health and both end roles retiring after ten or eleven observed game ticks. Archive
differences are limited to CoopAnimationHandler and enum debug metadata, with unchanged
nested disassembly. Older headless results remain inherited, not claimed as fresh.

## Black Flash Follow-Up

Both retained official CoopAnimationHandler variants stop the 34-tick Black Flash clip and
clear its animation state without explicitly stopping their first-person mode. A native
preceding-port NeoForge 26.2 run completes the earned perfect-dap entry and all four re-dap
links, grants the expected rewards, then leaves both clients' first-person mode active after
their PAL tracks and freeze have ended. This is a local runtime reproduction; original
official 1.21.x runtimes and their older animation-library behavior were not run.

The local correction adds the existing FirstPersonAnimationTest.stop call only to the local
player's normal Black Flash expiry branch. No animation length, freeze, charge, re-dap window,
probability, reward or stats behavior changes. The paired test selects the rare roll with
test-only `blackFlashChance: 1.0`, not always-on/debug execution or granted Todo/rewards.
Both retained modern BlackFlashClient source and this port use timed re-dap windows with
spark cues, not a separate generic G/H QTE HUD. The keybind list now makes that distinction.
Exact-JAR controls, paired progression/recovery and remaining scope are tracked in the
[Black Flash checkpoint](FULL_PORT_PROGRESS.md#core-black-flash-checkpoint).

Source-wide searches in both retained official variants and this port find no active caller
for the leftover solo test helpers and no registered `/testblackflash`. They are not a
separate active solo mode promised by this port. The registered operator `/blackflashdap`
always-on control exists, but the earned-chain fixture explicitly does not use it.

All six targets pass native earned four-link chains and unanswered-window expiry, actual
reward/stat-file writes and paired recovery. The source correction is limited to the local
Black Flash expiry branch; changed enum debug metadata has identical disassembly. Preceding
headless evidence is retained as inherited, not substituted with a claim of fresh server runs.

## Mahito Follow-Up

Both retained official JARs contain the exact same `mahito.ogg` bytes as the preceding port:
an MP3/ID3 stream despite its Ogg extension. Both native clients fail its Vorbis decode.
The local correction converts that existing asset to actual Ogg Vorbis, retaining its content,
44.1kHz stereo layout and approximately 4.284-second duration; no replacement music is fetched
or generated. A separate `true_friendship.ogg` asset still has MP3 encoding and remains core
friendship-pact work, not a sound already certified by this correction.

Native preceding-port Mahito also reproduces synchronous death cleanup removing the curse
entry before the tick iterator removes it, crashing with ConcurrentModificationException.
Removing the entry before lethal damage fixes the ordinary death callback. The old facing-dap
reset additionally clears the still-active curse animation before death. Giving Mahito the
existing server animation ownership cancels the old dap timeline; its custom receiver avoids
restarting an animation already supplied by the normal animation packet. Original two/six-
second clocks and damage are unchanged. Retained failure/control lineage and the normal/milk
workflows are detailed in the [Mahito checkpoint](FULL_PORT_PROGRESS.md#core-mahito-checkpoint).
This compares retained official assets/source with local runtime evidence; original official
1.21.x runtimes were not run.

## Human-Shield Combat Follow-Up

Both retained official GrabMechanic handlers forward a shield-mode carrier's incoming damage
to its living shield player and cancel the carrier hit. Modern Fabric calls hurtServer
directly; the NeoForge-derived port uses the native hurt wrapper. Actual native server requests
and health changes now verify that forwarding for a triggered zombie attack and world-ticked
arrow on all six unchanged local candidates. Paired shield PAL/first-person state, natural
LMB exit, ordinary carrier damage after exit and R-drop/control recovery pass too. No new
gameplay correction or catalog refresh is implied. Prepared Survival/NPC/projectile and
test-only OS-storage fixtures, source-adapter detail and inherited 403-case server evidence
are documented in FULL_PORT_PROGRESS.md. Official 1.21.x runtimes, shield chains/death,
other loadouts and broader lifecycle/input certification remain unverified.

## Sit-Assist Follow-Up

Both retained official SitHandler variants use the original half-block offset, F hold/release
assist and 3880-5170ms lift without an explicit fall-distance reset. The preceding Fabric
26.2 port JAR reproduces real accumulated FALL damage after the final lift. Local sitting
entry/maintenance, owned lift teleports and command stand-up now clear that scripted fall
debt, without immunity, health restores or changed clocks/reach/assets. All six candidates
pass native Survival normal/range assist, paired PAL/first-person/input recovery and command
re-entry/toggle, plus 403 installed-server cases. The four added server cases cover seeded
debt boundaries and ordinary standing damage; timed lift completion is socket-client evidence.
Test observer ordering and a separate pre-audit loader timeout are documented in
FULL_PORT_PROGRESS.md. Official 1.21.x runtimes were not run, no new catalog fetch is implied,
and pickup lifecycle/cue ownership and broader parity remain separate checks.

## Heaven Follow-Up

Retained official NeoForge HeavenCrater infers feet from impact Y minus 1.4, while the natural
charged-dap call uses feet plus 0.5. The debug command uses plus 1.4. The preceding port JAR's
natural input reproduces return inside an intact no-grief floor and both players' later fall
deaths; two direct helper regressions isolate the mismatched anchor and retain command/airborne
controls. The local helper now uses actual participant feet with the existing surface/depth
rules. Both retained official overlays leave DONE active. NeoForge additionally restores master
volume to one; modern Fabric lacks that receiver despite its server sending the packet. The
port now retires DONE and restores its owned original sound settings, including zero, through
the normal completion and existing restore callback. No phase timings/assets/packet formats
change. All six candidates pass natural charge/readiness/Heaven flight/return, full overlay and
volume/control recovery in unarmored Survival, with normal/muted settings and no-grief terrain,
plus 399 installed-server cases. Granted Speed and fixture approach/observer corrections are
documented separately in FULL_PORT_PROGRESS.md. Destructive crater, natural disable gating,
cancellation and broader parity remain unverified. Official 1.21.x runtimes were not run; this
does not change the last live catalog-recheck date above.

## Huddle Follow-Up

The reachable ordinary tier-3 DapComboChain now also passes complete G-first/H-first rapid
chains and unanswered timeout on all six local targets. Both retained official client sources
give armed flair priority over shared QTE, and both original charged-dap receivers route flair
before the chain. Native preceding-port and client-only-correction negatives independently
demonstrate both input losses. The local correction gives the active prompt client/server
priority and suppresses duplicate flair input. Stage/rapid counts, damage, clocks and assets
stay unchanged. Six direct server cases cover routing and configuration within 395 installed
cases per target. At the user's request, new configs now enable the chain like modern official
Fabric; explicit existing false values remain intact. The old official NeoForge default is
false. This is retained-source comparison and local runtime proof, not a new catalog fetch
or official 1.21.x runtime test; exact fixture scope and separate late-input/startup diagnostics
are in FULL_PORT_PROGRESS.md. Other combo/Heaven/legendary paths remain separate.

Additional retained modern Fabric source differences are now being reconciled locally:
`HuddleYawPayload`, member-to-member damage protection, live-member pruning and continuation
after a founder leaves. The 26.2 camera checkpoint and thirteen seeded membership cases are
documented in `FULL_PORT_PROGRESS.md`; they do not certify every target or real disconnect
playthroughs. Modern group-scaled huddle rewards have not yet replaced the older fixed rewards.

The same initializer comparison finds `FireComboClientHandler.register()` in official modern
Fabric but missing from the former port. A two-client negative confirms the absent follow-up
input; the call is now restored locally. This is distinct from the dormant legacy `J` Divine
Flame handler and unbound dap-hold loop. Core gameplay validation now takes priority over
expanding optional-mode certification.

The subsequent natural fire-charge probe found a separate 26.x adaptation gap: accepted walking
does not appear in server impulse velocity. The local charge/tier helper now uses vanilla
`ServerPlayer.getKnownMovement()`, including its passenger delegation. Four old-JAR negatives
and both 26.2 loaders' natural walking/tier-5/G-follow-up workflows are retained locally in
`dist/3.1.1-port.2/fire-moving-progress.json`. This does not claim a new upstream release or a
runtime defect in official 1.21.x; only this port's former installed binary was reproduced.

Core ordinary high-five/repeat/timed-combo input now passes on both 26.2 loaders without
changing production high-five code. A separate sustained-hug probe reproduces local watchdog
release after roughly five seconds while the actual server session and PAL loop remain active.
The retained modern official source also has the watchdog with no periodic session refresh;
only our installable 26.x runtime was reproduced. The local fix refreshes both existing
partner-specific session packets during normal healing pulses, preserving the watchdog,
regeneration and effect cadence. Exact scope and negative evidence are in FULL_PORT_PROGRESS.md.

The core grab follow-up found two further local visual corrections: shield return now resets
the passenger's former shield animation, and accepted throws acknowledge GRAB_THROWING rather
than immediately clearing the thrower's predicted playback. Network throw playback now starts
the existing six-tick timer and retirement clears retained PAL/first-person state. The retained
official GrabMechanic has the same missing shield reset and immediate throw-NONE patterns;
native failures were reproduced on this port only, not official 1.21.x runtimes. All six current
profiles pass the natural twenty-phase grab/throw/medium-push workflow and 348 installed server
tests. Exact evidence and limits are in FULL_PORT_PROGRESS.md. This is not full feature parity.

Control inventory also confirms that both inspected official initializers register ReadyPushHandler,
not the older PushInteractionHandler gameplay listener. The active push route requires R readiness
then Shift/right-click. The old no-R route is not a missing newly enabled mode in this port.

High-five follow-up finds the same 26.x accepted-movement adaptation needed by fire charge:
the former port records zero speed during actual fast walking. Local speed history now uses
`getKnownMovement()`; three old-JAR regressions and native explosive-tier contact reproduce the
difference. This does not claim a runtime defect in official 1.21.x. Retained official Fabric
and NeoForge source also routes dedicated high-five playback through the sending animation
helper. A local passive native trace independently demonstrates an ordinary-animation echo
overwriting the authoritative fast clip. Dedicated playback is now receive-only. All six
current candidates pass native ordinary/mixed/sprint/explosive contacts, repeat/timed combo,
both PAL tracks and control recovery, plus 351 installed-server cases. Earlier uninstrumented
misses remain unclassified. Exact scope, fixture adjustments and local evidence are documented
in FULL_PORT_PROGRESS.md; official 1.21.x runtimes and full feature parity are not certified.

Ready-five comparison retains the same detached-thread cues and early handled-H return in
both inspected official variants. A local native R-cancel probe receives delayed impact/motion
after both clients exit; twelve isolated direct cases yield eleven old-JAR failures and a
passing normal completion control. The local correction owns the cues by their current pair
and retires both participants on cancellation while retaining the normal timings. A separate
native probe exposes the unacknowledged ordinary raised-hand prediction; handled ready-five H
now uses the existing ordinary-hand cleanup/acknowledgement. All six candidates pass grounded,
airborne, repeat and early-cancellation controls plus 365 installed-server cases. Retained
sources support the inherited patterns, not a claim that official 1.21.x runtimes were tested.
This follow-up does not constitute a new live upstream catalog check; exact scope and fixture
limitations are recorded in FULL_PORT_PROGRESS.md.

Fall-dap comparison finds the same endpoint-only radius-three/0.5-to-3-block contact band in
both retained official variants. Two seeded two-tick regressions reproduce vertical/diagonal
crossing misses on the preceding 26.2 port JAR; six endpoint/range/ascent/history controls pass.
The local fix sweeps descent through that unchanged band. No charge/damage/effect/expiry timings,
movement getter, packets or assets change. All six candidates pass native G/walk/fall hit and
miss controls, Survival victim damage/drops/statuses, actual 25-second expiry and both-client
PAL/control recovery, plus 389 installed-server cases. The attacker is Creative, not a
Survival fall-damage check. Native positives hit inside the endpoint band; added crossing
behavior is established separately by the server fixtures. Official 1.21.x runtimes were not
run, and the earlier sparse native miss is not attributed to an exact skipped tick. Audit-only
helmet-mitigation/owner-effect assumptions and unchanged-JAR controls are documented in
FULL_PORT_PROGRESS.md. This retained-source comparison is not a new live release-catalog check.

Kick comparison finds the same missing first-person reset on normal/drop animation expiry
and the single-player dropkick branch setting `hitAny=false` in retained official sources.
Local native probes reproduce both failures on the preceding 26.2 port. The fix restores
first-person mode on expiry and preserves the actual hit acknowledgement while retaining the
special single-player explosion effects. All six candidates pass normal/short/full native
keyboard kicks and 365 installed-server cases; damage and charge timings remain unchanged.
The probe rebinds K because full vanilla T dispatch also opens chat. Receiver re-registration
and SDL keycode mistakes in the test harness are documented separately. This is retained-source
comparison and local runtime evidence, not an official-runtime or new live-catalog check.

The core-control reachability check also distinguishes the legacy DapHoldHandler from the
active face-to-face held-G loop. Both retained official variants and this port only call
`startDapHold` from their own otherwise uncalled `tryDetect`; no external starter caller was
found in those complete decompiled source inventories. Their `fireDapComboKey` is named
`key.coopmoves.unused_combo`, is UNKNOWN/unbound and is not registered in Controls. The same
inactive binding supplies the legacy hold keepalive. G release can request joining an existing
group, but cannot create one. Restoring this legacy mode as playable would add an entry/control
flow rather than repair a missing active upstream registration. It is not certified playable
here; the independently active face-to-face G loop must not be conflated with it.

Retained official FallCatchHandler sources send the catch payload before the readiness-reset
pose, and their animation handler does not retire CATCHING. Native preceding-port probes
separate these issues: damage is prevented, but the later pose clears catch playback; an
order-only correction restores playback and exposes persistent CATCHING/first-person mode.
The local correction resets readiness first and completes the existing 1.375-second catch
clip at the next whole tick. All six candidates pass actual R/native falling and unready
controls, both-client catcher PAL and first-person/state recovery, plus 365 installed-server
cases. Range, damage rules, assets and packet layouts remain unchanged. Exact local evidence
and the untested variants are recorded in FULL_PORT_PROGRESS.md, not treated as official
runtime verification or a fresh catalog check.

MarioJumpHandler in both retained official variants preserves horizontal components from the
older impulse getter. On the preceding local 26.x binary, two actual W/Space bounces complete
but observers measure approximately 0.14868 accepted horizontal motion replaced by zero.
The local port now uses getKnownMovement() for those components, retaining the 0.68 vertical
launch and original cooldown/role durations. All six candidates pass two natural bounces,
two out-of-range input controls, both-client role playback and recovery, plus 365 server cases.
The original official runtimes were not reproduced. A separate instrumented END/START-tick
input control is a fixture finding, not a production geometry change or proof of the earlier
untraced timeout's cause. Exact local scope is recorded in FULL_PORT_PROGRESS.md.

The retained modern Fabric ClapHandler rejects requests through KickHandler.isBusy; the older
official NeoForge variant and this port lacked that broader guard. A registered-receiver
negative on the preceding installable port JAR passes idle clap but replaces GRAB_READY with
CLAP. The local source now retains the hand-spin exclusion and adds the modern busy guard.
All six candidates pass actual V timing tiers, synchronized effects, native animal reaction,
grounded Todo self/target and two-target swaps, both-client recovery and 367 server cases.
Only ClapHandler changes in each release archive; payloads and animation ordinals stay stable.
The Todo effect is granted for these focused tests, not earned. Fixture-only unload/NoAI/aim
diagnostics and remaining playthrough limits are recorded in FULL_PORT_PROGRESS.md.

The retained official variants also send stop-spin before the helicopter dive request and
reset ordinary throw visuals during ground-pound landing/timeout. Local native probes reproduce
premature rider detachment and landing 66 followed by pose/animation NONE in the same tick.
The port now delegates the helicopter handoff to the existing keep-rider server path and
protects dive/landing ownership without removing normal throw landing effects. Spin physics,
impact coefficients, resources and packet layouts remain unchanged.

Both retained official PoseNetworking sources relay ready-animation updates without checking
whether grab readiness has ended. A controlled local probe delays an actually emitted ready-idle
update until after a native mount and observes the wrong remote animation. The local relay now
checks the current pose for these two ready frames, outside the existing huddle correction
branch. Valid-ready and unrelated visual relays remain controls. The first untraced Fabric
26.1.2 grab-animation mismatch is not independently attributed by this later reproduction.
All six candidates pass glide, normal pound and helicopter/mega flows plus 374 server cases;
the original official runtimes and Survival participant damage were not certified here.

The subsequent local Survival baseline reproduces lethal rider damage from the shared mega
impact on NeoForge 26.2. Both retained official GroundPoundHandler sources likewise include
the rider in direct area damage and use an unrestricted entity explosion. The user explicitly
chose rider protection for this port. GroundPoundHandler now passes the existing pending-rider
UUID through detachment, excludes only that rider from the direct hit and uses a vanilla
entity-based explosion calculator with rider-only damage/knockback exclusions. Ordinary
nearby damage and later unrelated rider damage remain controls. This is an approved local
behavior change, not a claim about an official runtime fix or an official Survival playthrough.

A later NeoForge 26.1.2 native run also records fall damage to both participants before impact,
despite the inherited per-tick fallDistance reset. The local handler now rejects FALL damage
only for an active diver or their actually mounted, matching pending shared-dive rider.
Detached riders and finished dives retain ordinary falling, and unrelated damage is not
suppressed. Registered-listener regressions reproduce both missing guards independently of
the timing-dependent native run; an unchanged-binary native trace control also passes.
All six current artifacts pass three native Survival flows and 381 installed-server cases per
build, plus 176 codecs and both startup profiles. The prepared no-grief arena uses unarmored
participants, not every Survival loadout or default terrain-destructive setting. Impact strength,
terrain configuration, spin physics, assets, packet layouts and animation ordinals are unchanged.

The December 4 two-client cancellation probe exposed a missed modern-variant correction.
After a player leaves, official Fabric 1.21.11 3.1.0 fails the session when
`s.players.size() < 2`; official native NeoForge 1.21.1 3.1.1 only tests `isEmpty()`.
Our former source followed the latter. On a strong-only candidate with unchanged published
huddle bytecode, the remaining player fills the actual bar and crashes `successHuddle` at
`live.get(1)`. A normal completion/reward control passed on the identical artifact.
The local source now uses the modern minimum-two guard. This is an upstream fix port, not
a new official release or evidence that the official 1.21.x game was run here.

Both inspected upstream variants also create uncancelled non-daemon huddle effect timers.
A local guard-only Fabric 26.3 run passed its gameplay assertions but failed the native client
shutdown watchdog with those timer threads alive. Local huddle timers are now one-shot,
daemon-backed and explicitly cancelled after dispatch; delays and server-thread callbacks
remain unchanged. This additional local fix is not an upstream change. Retained negatives,
controls and decompiled-source hashes stay local under `dist/3.1.1-port.1/` pending publication
permission. Focused validation is tracked in FULL_PORT_PROGRESS.md; full parity remains open.

## Earlier Catalog Checks

Earlier recheck: 2026-12-03. The live Modrinth catalog retains all pinned release hashes and
returns no newer publication (`audit/upstream-recheck-20261203-ordinary.json`). The CurseForge
main/recent-file page also lists the November 6 NeoForge 3.1.1 and Fabric 3.1.0 releases;
the structured observation is `audit/upstream-curseforge-observation-20261203.json`, not a
retained raw page or fresh full-catalog API response. Official NeoForge 1.21.1 and Fabric 1.21.11
archives were restored after temporary-cache loss and decompiled again with recorded new
provenance (`audit/upstream-perfect-source-recheck.json`).

Checked 2026-11-29 against this branch's `f30a18e` source snapshot.
Release metadata rechecked 2026-11-30 using the live Modrinth API: the pinned files/hashes are
unchanged and no newer publication was returned (`audit/upstream-recheck-20261130.json`).
A later live API recheck at 15:12 UTC confirms the same result
(`audit/upstream-recheck-20261130-late.json`). The fresh flair-checkpoint API response also
confirms no newer publication and unchanged pinned hashes
(`audit/upstream-recheck-20261130-flair.json`). The earlier CurseForge release page lists the
pinned NeoForge 3.1.1 file, but the later `files/all` response is an older October cache; direct
refresh previously returned 403. This is not an independent fresh full-catalog check of CurseForge.
The later live API response after the usage-limit interruption confirms unchanged pinned
hashes and no newer publication (`audit/upstream-recheck-20261130-clean.json`); the retrieved
CurseForge file list is still the older October cache, not evidence of a current full catalog.

**Status: the full 3.1.1 source migration is now in the active 26.2 source tree.** It compiles,
boots a real server and client, and passes the focused checks recorded in
[FULL_PORT_PROGRESS.md](FULL_PORT_PROGRESS.md). This is not a claim that every gameplay path
or compatibility integration has been tested. Both loaders have active 26.1.2/26.2/26.3 profiles.

**The 1.21.11 Fabric variant contains additional active systems not present in that baseline.**
Its handshake and slap-bury systems are now integrated. Comparison of its active Black Flash
chrome/grade shaders confirms the same calculations and parameters as our migrated resources.
This still must not be read as complete gameplay/compatibility certification.

## Published Releases

| Release | Platform | Minecraft | Published | Release Notes |
| --- | --- | --- | --- | --- |
| [3.1.1](https://modrinth.com/mod/dap-ur-homies/version/2lJ9hXUx) | NeoForge | 1.21.1 | 2026-11-06 | Inventory-opening crash fix. |
| [3.1.0](https://modrinth.com/mod/dap-ur-homies/version/7I1nbhUQ) | NeoForge | 1.21.1 | 2026-11-06 | Native NeoForge, no Connector. |
| [3.1.0](https://modrinth.com/mod/dap-ur-homies/version/N8lsvTdi) | Fabric | 1.21.1 | 2026-11-06 | Black Flash, VFX, cleanup, Punchy/MCA compatibility. |
| [3.1.0](https://modrinth.com/mod/dap-ur-homies/version/vkFpeIGm) | Fabric | 1.21.11 | 2026-11-06 | Black Flash and VFX updates. |
| [3.0.1](https://modrinth.com/mod/dap-ur-homies/version/4bVLQOj9) | NeoForge listing tag | 1.21.1 | 2026-10-15 | Fire combo controls, Heaven dap rework, control/debug cleanup; hosting tag is not a native-binary certification. |

[CurseForge](https://www.curseforge.com/minecraft/mc-mods/dap-ur-homies/files/9480989)
also lists the NeoForge 3.1.1 release. The shared description still mentions Fabric API; that
description does not accurately describe the native NeoForge release's loader requirements.
This port's NeoForge builds require NeoForge and Player Animation Library, not Fabric API,
Forgified Fabric API, or Connector. The separately built native Fabric profiles require
Fabric Loader, Fabric API and PAL; see the README for the six-target matrix.

## Source And Binary Evidence

- The official [GitHub main](https://github.com/Anteryo/Dap-ur-homie/tree/381fec39057ea933cf8d63ffb5db97aec40346b2)
  was at the older source snapshot inspected during this comparison. The public 1.21.11
  branch and the linked [community fork](https://github.com/itsfirecat/Dap-ur-homie) do not
  provide a matching source release for the new NeoForge binary.
- Downloaded the official NeoForge 3.1.1 and 3.1.0 binaries and verified their SHA-512 hashes
  against Modrinth's version API. Version metadata, download URLs, and expected hashes are
  preserved in [audit/upstream-releases.json](audit/upstream-releases.json).
- Decompiled 3.1.1 with Vineflower 1.12.0 and inspected the resulting common/client code,
  platform adapters, mixins, configuration, and assets. One EMF proxy lambda did not decompile
  successfully; its bytecode was reconstructed during the full port.
- ZIP-entry comparison between the two NeoForge releases finds exactly **two changed entries**:
  `META-INF/neoforge.mods.toml` and `com/cooptest/platform/PlatformNeoForge.class`.
- Also downloaded and SHA-512 verified the official Fabric 1.21.1 3.1.0 release. All 216
  top-level `com.cooptest` class names occur in the NeoForge 3.1.1 release. The asset inventories
  are identical: 163 text entries differ byte-for-byte, but their parsed JSON or LF-normalized
  shader source is identical. This does not establish equivalent method bodies across mappings.
  Evidence and the reproducible comparison are in `audit/official-loader-comparison.json` and
  `scripts/compare-official-loaders.mjs`.
- The gameplay source inventory grows from 100 `com.cooptest` Java files in our baseline to
  254 top-level classes in 3.1.1. There are 164 newly named classes, including 36 platform
  adapters, plus 79 added asset paths. Counts are structural differences, not feature counts.
- The hosting pages label the project MIT, the released mod metadata says All Rights Reserved,
  and its `LICENSE_coopmoves` contains CC0. These inconsistent labels are recorded without
  changing this repository's existing license or treating them as a new license grant.

Reproduce the binary inventory after downloading the pinned files:

```sh
node scripts/compare-upstream.mjs /path/to/3.1.1.jar /path/to/neoforge-3.1.0.jar > audit/upstream-comparison.json
```

The script rejects unrecognized hashes. It does not download or execute mod code.
The full structural comparison is in [audit/upstream-comparison.json](audit/upstream-comparison.json).

## Fabric 1.21.11 Divergence

The official `vkFpeIGm` binary was also downloaded, checked against its published SHA-512,
and decompiled with Vineflower 1.12.0. Compared with the NeoForge 1.21.1 baseline it has
23 additional top-level class names and 29 additional asset paths. Some classes are API adapters
or moved packages, not new features. Shared animation JSON remains semantically identical;
language/sound manifests differ, and two additional recordings are present.

- `HighFiveShakeHandler` and its client handler are actively registered. This is a timed
  directional handshake state machine, not merely the existing shake animation assets.
- The active slap implementation registers `SlapBuryHandler`, including buried-state/jump
  payloads, timed escape, client effects and a push-out mixin.
- Black Flash has extra post-effect files under `assets/cooptest`, including duotone and staged
  definitions. Only chrome/grade are referenced by the inspected active Java. Their shader
  calculations, parameter layouts and pass values match our migrated resources after namespace
  and uniform-block renaming; see `audit/modern-blackflash-comparison.json`. This comparison
  does not prove full-frame equivalence of the 26.x PIP compositing pipeline.
- Restored the actual `clean_dap.ogg` and `dap_follow.ogg` recordings from the checksum-pinned
  modern archive, replacing aliases and adding the upstream subtitles. `dap.hit` still uses
  the documented shipped alias because `dap_hit.ogg` remains absent.
- Ported movement-freeze predicates for Bros and actual hand-spin/monke state. Movement-key
  mappings remain available to feature handlers while ordinary vanilla motion is suppressed.
- Removed obsolete body-to-clothing pose copying: modern player-model outer layers inherit
  transforms from their parents. Wide/slim model regressions cover grabbed/thrown/raised-hand poses.
- The upstream riding mixin's broader `LivingEntity` target is an API adaptation, not a new
  gameplay branch. Our 26.x `Player.travel` target exists and retains the narrower player scope.
- Kept this port's crafting quantity/notification fix rather than importing the newer variant's
  clear-every-slot behavior. Native render snapshots and retargeted mixin selectors remain in use.

Handshake and slap-bury are **in the active shared source**, with focused tests rather than a
blanket claim of parity. The inventory is recorded separately in
`audit/official-loader-comparison.json`; `scripts/compare-official-loaders.mjs` verifies all
three pinned official archives before generating that report. One EMF proxy lambda again
fails Vineflower's reconstruction and must be checked against bytecode, not copied as a stub.

## Applied To The Working 26.2 Port

| Change | Status And Verification |
| --- | --- |
| Shield holder state | Preserves and broadcasts `GRAB_HOLDING`, including the return from shield mode. Existing shield regression now passes. |
| Lifecycle cleanup | Extends disconnect cleanup to uncanceled death and dimension-change events using native NeoForge hooks. Separately guarded cleanup steps prevent one failed subsystem from aborting the rest. |
| Interrupted interactions | Cleans existing fusion/fused-pair, hug, QTE-hug, huddle, and dap-hold state. Huddles release every participant and their center stand; dap-hold cancellation clears joined groups and freeze/window state. |
| Grab lifecycle synchronization | Releases both sides of interrupted mounts immediately, including shield stands and pending throws. Retains the existing 26.x forced-player-mount exception and manual-dismount fix. |
| Persisted movement restrictions | Clears this port's known slow modifier IDs on login and interaction cleanup without removing modifiers belonging to other mods. Adapted from upstream's `CoopSlowCleanup`. |
| Packet registration | Registers active feature protocol types independently of feature enable switches, matching upstream initialization. Gameplay setup remains conditional; charge start/release receivers always acknowledge rejection when disabled. |
| Official 3.1.1 inventory patch | Already present in our creative-tab adapter: duplicate stack insertion is guarded. Added a native event regression that inserts the Mahito potion repeatedly and checks both parent/search sets. No new claim of complete creative-screen rendering coverage. |
| Additional local audit fixes | Honors `enableThrow` and `enableMahito`; rejects non-finite throw power and clamps finite power to its normalized range. These are local fixes, not attributed to the official 3.1.1 changelog. |

## New Or Reworked Systems Imported

The released initialization paths and decompiled implementations show the following additions
relative to our older source. Their source and assets have now been imported and adapted for
26.2. See the progress report for the distinction between compiled, exercised and unverified behavior.

| System | Scope Identified In Released Code |
| --- | --- |
| Black Flash / Todo | Paired and solo flows, repeated dap timing, slide/fluid walking, rewards/statistics, custom lightning/aura geometry, silence, and post effects. |
| High-five / ready interactions | Ready-five/hug/push flows, high-five passing and streaks, combined high-five/dap moves, updated positioning and camera locks. |
| Hand spin / spin yeet | Paired spin sessions, movement synchronization, input, camera/roll, release and impact packets; distinct from the older helicopter spin. |
| Bros | Paired movement, abilities, shielding, physics, render synchronization, and cleanup. |
| Dap extensions | Flair, running/positioning, duo poses, hearts, new rewards, and follow-up paths; legacy bully code is present but inactive in both inspected official variants. |
| Strong slap / sike follow-up / spear | Additional action handlers, commands, payloads, client effects, and animations. |
| Huddle rework | Updated group state machine, HUD, free look, geometry effects, and rally beacon; all are now in the active full-source port. |
| Pact / rally / flair barrier | Handshake records and pact persistence, group revival, barrier mechanics. |
| Hood / cuffs | Equipment enforcement, interaction restrictions, state synchronization and administrative commands. |
| Fire / Heaven dap | New control routing, animation changes, crater implementation and effects, adapted for 26.x. |
| Rendering / compatibility | Impact shaders, chroma/radial blur, screen squish, shockwaves, speed lines, Punchy, MCA, EMF and shaderpack hooks. |

Some defects from the earlier audit are also present in the inspected release assets, including
the `hug_starts`/`hug_start` mismatch and absent `ground_pound_dive`/`ground_pound_land` definitions.
Replacing assets wholesale therefore would not fix them automatically.

The legacy Bully source inventory is not an active gameplay promise. Both retained official
Fabric 1.21.11 and NeoForge 1.21.1 `BullyDapHandler.register()` methods install an empty tick
callback. Searches across each complete decompiled source tree find only declarations of
`tryBullyDap`, `tickPrimedVisual`, `tickFallSessions` and `tickActiveDaps`, with no caller.
The port preserves that inactive state. The active earned post-dap Duo Pose has its own
registered F-hold/window/session flow and must be verified separately.

## Migration And Version Status

The full import now uses 26.x extraction/submission pipelines, captured geometry, native entity
render-state modifiers, modern GUI pipelines, picture-in-picture impact compositing, migrated
post-effect resources and retargeted mixins. The EMF proxy lambda has been reconstructed.
No no-op renderer or disabled-feature stub was added to make compilation succeed.

| Minecraft | Status |
| --- | --- |
| 1.21.1 | No further port development planned; official native NeoForge release exists. Historical `main` left untouched. |
| 26.1.2 | Both loaders' packaged 300-test server suites, disabled/independent-QTE startup profiles, 132-phase client/network audits and separate 15-phase reconnect probes pass. |
| 26.2 | Both loaders' packaged 300-test server suites, disabled/independent-QTE startup profiles, 132-phase client/network audits and separate 15-phase reconnect probes pass. |
| 26.3 | Both loaders' packaged 300-test server suites, disabled/independent-QTE startup profiles, 132-phase client/network audits and separate 15-phase reconnect probes pass. |

That table records the preceding full packaged checkpoint, not the changed held-fish input
artifacts. The subsequent input fix passes six 321-case development server suites and focused
installable COD two-client checks with daps disabled at startup. A new full packaged matrix
for those changed JARs remains open.

The decompiled modern Fabric charged-dap handler retains the same release/waiter behavior that
the local regressions exposed. Local hardening intentionally goes beyond that implementation:
freeze released charge/fire, reject repeated or expired releases, reserve pending pairs,
clear inverse waiters during cleanup, reject invalid/claimed participants and tolerate null
cancellation. Twenty shared server cases now cover these paths plus tier 0-3/session and triple
entry. Twelve failed before the fixes. See `audit/charged-dap-verification.json`; these tests do
not certify the full delayed animation, perfect/legendary/fire/Heaven or combo sequences.

The newer Fabric client's decompiled result/cancellation code also exhibits the global-result
reset and incomplete local-cancellation behavior fixed by the live-charge audit. The current
port scopes result cleanup to its two participants, clears local/observer charge animations,
rejects charge requests explicitly, and blocks late charge-visual packets after rejection.
PAL 1.2.8 cancellation also clears retained triggers; network NONE restores first-person mode.
The 80-test/32-phase checkpoint is `audit/live-charge-verification.json`. It establishes a
completed tier-1 state/animation/recovery flow with controlled charge clocks, not every tier's
effects, default timing, auditory balance or mid-sequence interruption.

The decompiled modern Fabric `PoseNetworking` also trusts payload UUIDs and indexes pose
ordinals without validating their range. The port now validates ownership/current player
instance for all four generic C2S families, bounds pose/animation ordinals, and accepts only
finite `[0,1]` progress or the `-1` cancellation sentinel. Corresponding S2C guards and client
executor dispatch prevent malformed state from reaching animation helpers. Nine server
regressions and a rendered-client invalid-ordinal crash reproduced before the fixes; positive
controls retain ordinary relay/cancellation. These intentional local fixes do not constitute
full per-ability authorization or a real reconnect/concurrency/flooding audit.
The earlier report is `audit/pose-packet-verification.json`: all six packaged profiles pass
91 server tests, the client rejection probe and the expanded 36-phase two-client flow.

The inspected modern Fabric bootstrap also registers shared QTE input and advances the generic
QTE manager only with daps enabled. The port now registers that infrastructure independently,
preserves dispatch priority, honors each consuming feature's gate, checks the current player
instance and validates button values. This keeps strong-slap/huddle input routing separate from
dap startup; it does not change huddle's existing entry prerequisites or certify every QTE ability.
The earlier checkpoint is `audit/qte-routing-verification.json`: 99 server tests, 175 codecs,
43 socket phases and separate eight-case independent-QTE startup profiles on all six targets.
Live generic QTE coverage uses default clocks and programmatic bound G/H inside the displayed
windows, with expected buttons seeded for deterministic coverage. Full ability sequences remain open.

The inspected modern Fabric ordinary tier handlers likewise launch detached 710ms impact and
1667ms reset threads, and its positioning manager removes a completed session by player key
without checking that the entry still refers to that session. Local fixes now use an owned
ordinary-tier cue queue, bind internal positioning callers to actual player instances, validate
participants, and remove only the completed session itself. The previous packaged port
reproduces sixteen new regressions with three passing normal-completion controls. A separate
two-client failure led to suppressing C2S echoes when applying server poses. This does not
certify the remaining mid/perfect/fire/Heaven timers or queued positioning slides/yaw.
The earlier checkpoint is `audit/ordinary-dap-timeline-verification.json`: all six packaged
profiles pass 118 server tests and 47 socket phases, including nineteen timeline/positioning
cases and native client replacement-animation retention/recovery. The normal-completion
controls count vanilla impact-sound and custom reset packets, not comprehensive audio/physics.

### Flair Window Follow-Up

Both inspected upstream variants retain a UUID-only flair timeout. A preceding packaged
26.2 port reproduces nine lifecycle/replacement failures with fourteen passing controls.
Local flair windows now own their native players/world/position, expire on the server thread,
and remove only their own map entries. Cleanup/replacement explicitly clears abandoned
prompts. The original 180ms pre-impact, 340ms post-impact and 520ms minimum window, tier shake
scaling, clean/perfect buffs and run's short Speed V burst are preserved. Separate tests cover
those rewards and input burn rules; the full dap-run move and flair blast physics remain open.
The new socket phases use seeded impact delays and payload input to observe both clients'
prompt cancellation/replacement and perfect rewards, not physical key events or exact pixels.
`audit/flair-window-verification.json` is the earlier checkpoint: all six profiles pass 141
required server tests, 175 codecs and 53 socket phases, with both burial-packet delivery fences
in each rendered client. Its exact packaged baseline XML records the nine flair failures and
fourteen positive controls. Full higher-tier/combo/lifecycle and add-on certification remains open.

### Clean Mid-Tier Follow-Up

The inspected NeoForge 3.1.1 and modern Fabric 3.1.0 implementations use detached clean-tier
210ms impact and 880ms unfreeze threads. Their MID_DAP_HIT natural-end branch also stops PAL
without releasing local first-person mode. The preceding packaged port reproduces twelve
server regressions with five passing controls; a separate isolated two-client run reproduces
the first-person leak after charge, movement freeze and actual PAL playback have cleared.

Clean cues now use the existing server-owned timeline with generation-owned freeze entries
and cleanup of only their own flair window. The original timing, shake, sound/particle/blast
calls and 33-tick animation duration are retained; natural completion releases first-person
mode and PAL's retained trigger. `audit/clean-dap-verification.json` records all six packaged
profiles passing 158 required server tests, 175 codecs and 62 socket phases, plus both startup
configurations. Twelve failures/five controls are checked against exact baseline XML, and
the independent client failure shows the first-person leak before its targeted fix. This is not
ownership coverage for perfect/extender/fire/Heaven callbacks or queued positioning slides/yaw.

### Facing Perfect-Dap Follow-Up

Both inspected official variants retain UUID-only facing sessions, direct untracked freeze
packets and no central cleanup hook for this handler. The preceding packaged port reproduces
seventeen failures and four passing controls. The facing-perfect branch now uses the same
pair-owned timeline as ordinary/clean daps, with player-instance/world validity, generation-
owned freeze release, conditional session retirement and charge-reentry rejection. The 420ms
approach now reaches its exact final separation even when ticks cross the deadline; coincident
actors use a valid horizontal direction. Original impact/aura/completion timings are retained.

Focused development evidence passes 179 server tests and two-client phases 63-72: real bound-G
entry, both PAL roles, actual native impact delivery, rejected concurrent charge, complete
movement/first-person recovery and seeded interruption with replacement retained past the old
4083ms deadline. Charge/release classification and Black Flash randomness are controlled.
`audit/facing-dap-verification.json` records all six packaged profiles passing 179 required
server tests, 175 codecs and 72 socket phases, with both startup configurations rerun. The
collector verifies exact enabled and baseline XML case sets, installed mod/PAL hashes, both
clients' acknowledgements and the checksum-pinned official archives/decompiled source used
for comparison. This does not certify the separate normal-facing loop or legacy perfect/extender timers.

Fresh Modrinth metadata at `audit/upstream-recheck-20261130-facing.json` reports unchanged
pinned release hashes and no newer versions. The retrieved CurseForge file index still shows
its older October 15 snapshot, so it is not independent current-catalog confirmation.

### Ready Pose And Charge Follow-Up

Both inspected official charge-start handlers exclude grab-ready through the catch-ready gate;
that original rule is preserved. Push-ready can enter charging, so the modern port now retires
that stance before its pair-owned dap timeline proceeds. The previous packaged checkpoint
reproduces nine finalized server failures with four passing controls, including grab/catch-ready
rejection and item/cooldown rejection preserving armed push readiness. The early draft's wrong
grab-handoff expectation is not counted as a gameplay bug.

The handoff clears only readiness, preserving unrelated immunity/jump/cooldown state. Active
push actions and superseded player senders are excluded, and late ready-pose packets cannot
replace an accepted/pending charge. A separate two-client run reproduced missing local PAL/
first-person playback after the server accepted a push-ready charge. The acknowledgement now
restores missing playback only on the initial zero-charge/zero-fire acknowledgement for a still-active optimistic charge with no current pose or
animation. Existing grab-ready rejection recovers without an additional cancellation rewrite.
Packaged runs also reproduced duplicate NONE readiness corrections stopping an accepted
charge after its initial acknowledgement. The client ignores that duplicate only while its
tracked charge animation is active; real charge cancellation still clears tracking/playback.
The failing intermediate NeoForge JAR and logs are pinned separately from the older server baseline.

`audit/ready-charge-verification.json` records all six packaged builds passing 192 server
tests, 175 codecs and 82 socket phases, including phases 73-82 for this follow-up. Both loaders'
disabled-feature and independent-QTE startup profiles now use installable JARs. Push arming
and charge clocks are seeded; R/G use programmatic bound keys and real packets. Full push-
launch/catch/default-arm sequences remain unverified. A forced post-maintenance stall proves
and checks the flair expiry assertion's extra-tick correction; no gameplay flair timing changed.
An earlier Fabric 26.1.2 H-key QTE timeout remains unexplained despite the unchanged diagnostic
rerun passing; its failed logs are retained and no QTE fix is claimed.
`audit/upstream-recheck-20261130-ready-charge.json` reports unchanged pinned hashes and no newer
Modrinth versions, not independent live confirmation of the cached CurseForge file index.

### Non-Facing Perfect Dap Follow-Up

Both inspected official charge handlers retain a separate non-facing perfect branch with
UUID clocks, uncancelled delayed effects and asynchronous turns. The preceding packaged
ready-charge checkpoint reproduces eleven finalized failures with three passing controls.
The modern branch now scopes its impact/spark cues, movement/block leases and queued
positioning/release work to the original pair generation and player/world instances. The
original 150/260/290/812/1210/1625/2410ms effect and release boundaries remain distinct.
Five further boundary cases and focused socket phases 83-92 pass, including actual bound-G
selection outside the facing-perfect angle and PAL/first-person/movement recovery.
`audit/perfect-dap-current-matrix.json` rechecks all six 211-test packaged suites, startup
profiles and complete visual/92-phase flows. A slow-client probe exposed the flair fixture's
tick-count/real-clock mismatch; test-only wall-clock retention fixed that probe, and all normal
packaged reruns subsequently passed. A later traced zero-impact reentry failure established
that configuration-mutating QTE fixtures were ticking unrelated perfect fixtures. Separate
native environment batches now isolate them without changing gameplay clocks or callbacks.
The first untraced one-impact failure cannot be directly attributed to that cause. The earlier
partial report remains historical; missing temporary diagnostics are listed in the current
report, not counted as freshly reread. The separate earlier Netty launch failure remains
unexplained despite a verified later classpath and passing run.

No direct production call to the private extender starter appears in either decompiled
official source inventory. It remains dormant, not a newly advertised QTE feature; this
source observation does not rule out reflective third-party calls. Fresh metadata in
`audit/upstream-recheck-20261201.json` reports unchanged pinned release hashes and no newer
Modrinth versions. It does not independently refresh the CurseForge full index.

### Normal-Facing Follow-Up

The separate normal-facing hold handler has also been compared in both recreated official
source inventories. Its public UUID cleanup clears maps without notifying the surviving
client. The new follow-up reproduces ten failures/four controls against the retained preceding
port JAR and adds nine boundary cases, including a separately reproduced coincident-position
alignment failure. All six packaged targets pass 234 tests and full 103-phase visual/network
flows, including actual vanilla confirmation, hold/release playback and partner cancellation;
see `audit/normal-facing-current-matrix.json`. The earlier partial report remains historical.
Original impact/hold/end timings and spacing are preserved. Broader pact/sealing, physical input,
actual lifecycle travel and optional compatibility remain unverified.

### Strong-Slap And G-Key Routing Follow-Up

Both official strong-slap handlers (the modern Fabric class is under `com.cooptest.slap`)
retain the same delays and incomplete leave cleanup. The modern Fabric charge client also
contains G dispatch to `FusionClientHandler.handleQTEGPress` and `handleGKeyPress`, plus a
frozen-player allowance; the NeoForge baseline and this port lacked those calls. The missing
port was reproduced with two real clients and corrected from the official modern source.

All six packaged targets pass 267 tests, including sixteen strong core cases and seventeen
delayed/status boundaries, plus 107 socket phases. Real bound G inside the default type-1
green window advances the server stage and partner cancellation clears both clients; see
`audit/strong-slap-current-matrix.json`. The earlier partial report remains historical.
That 107-phase checkpoint predates the natural workflow follow-up.
All six current packaged targets now also complete actual client `/slap` arming and bound G
charge/release, all six default green windows, native PAL charge/hit and control recovery,
neck resistance and native golden-apple use restoring sound settings and look control. See
`audit/strong-workflow-current-matrix.json` (267 server tests/120 socket phases). No production
JAR changed for this verification-only follow-up. Its first health-only resistance assertion
mistook existing dap absorption for missing damage; retained native NBT and corrected
health-plus-absorption accounting establish that distinction without changing gameplay.
This still does not certify full-duration status/rejoin, enchanted apples, finished food
consumption, acoustic output, physical input, compatibility add-ons or broader abilities.
The refreshed official API still returns no newer release and unchanged pinned files
(`audit/upstream-recheck-20261201-strong.json`).

### Strong-Slap Disconnect Follow-Up

The later disconnect follow-up rechecked the official Modrinth catalog again on December 1;
no version newer than the pinned comparison appeared and the pinned file hashes are unchanged
(`audit/upstream-recheck-20261201-disconnect.json`). The official CurseForge main/recent file
listing still shows November 6 NeoForge 1.21.1 3.1.1 and Fabric 1.21.1/1.21.11 3.1.0. This is a
main/recent-page check, not a fresh independent full-catalog API response. Both retained official
strong-slap client variants lack a disconnect reset; the new local cleanup is a verified bug fix,
not an additional upstream feature. All six packaged targets now pass actual menu-disconnect
recovery, the existing 267-test/120-phase checks, and a separate 15-phase socket scenario with
real reconnect, unchanged earned three-minute expiry, and native enchanted-apple use against a
separately seeded second status. A deliberately injected old-connection callback preserves the
actual rejoined effect. Entry-by-entry archive comparison limits the production change to
`StrongSlapClientHandler.class` on every target. The strict retained evidence is
`audit/strong-disconnect-current-matrix.json`; it explicitly does not certify full gameplay parity.

### Ordinary Slap Follow-Up

Both retained official ordinary-slap sources use the same detached weak/fish/front impact and
aerial look-release patterns. This port's preceding installable NeoForge 26.2 JAR reproduces
21 core and six boundary failures with six positive controls. The new server-thread ownership,
entry guards, charge handoff and scoped aerial look release pass an expanded 300-test
development-server suite on all six targets. This is an additional local bug-fix follow-up,
not a newly published upstream feature.
The two pinned negative reports are `audit/ordinary-slap-baseline.json` and
`audit/ordinary-slap-boundary-baseline.json`. All six packaged profiles pass the expanded
132-phase scenario, including natural weak/front/fish input. The native front-slap check
also exposed retained first-person state after its PAL animation ended; the local completion
fix uses the original 0.875-second animation asset without changing animation protocol ordinals.
`audit/ordinary-slap-progress.json` retains the passing six-target development XML/stdout.
The completed installable-JAR checkpoint is `audit/ordinary-slap-current-matrix.json`: exact
300-test suites, all 132 normal phases, and separate 15-phase actual reconnect/full-expiry
probes on every target. It retains the original failure evidence, scope limitations and an
unresolved intermittent Fabric 26.2 QTE failure; passing reruns are not a claimed fix for it.
The subsequent test-only follow-up reproduces and fixes a false next-tick acknowledgement
in the audit: a newer QTE window resets the sampled flag after the native key was accepted.
`audit/strong-qte-ack-verification.json` records six focused 13-phase post-acceptance-stall
passes and two quiet controls on unchanged installable artifacts. A real missed-input control
still fails. No production QTE window or upstream gameplay behavior was changed. The earlier
uninstrumented Fabric failure remains consistent with, not directly proven to share, this cause.
The fresh Modrinth catalog in `audit/upstream-recheck-20261203-ordinary.json` reports no newer
publication and unchanged pinned file hashes. Direct CurseForge retrieval returned HTTP 403;
the main page was freshly crawled and still listed the compared November releases, while the
all-files page was an older cached listing, not an independent fresh full catalog.

### Held-Fish Input Follow-Up

Both retained official variants reject nonempty hands at client/server charge start and gate
shared charge receivers only on `enableDap`, although their slap release supports all four raw
fish. The port now accepts held raw fish and allows slaps independently of daps, while keeping
fish/slap-only charges out of dap matching, fire accumulation and Heaven readiness. This is
intentional local hardening, not a newly published upstream feature. The old installable JAR
reproduces fifteen server input failures with six controls and an actual two-client bound-G
COD charge rejection. All six changed targets pass 321 development server tests and focused
native COD probes with daps disabled before startup. The previous complete 300/132/reconnect
checkpoint is historical for these changed JARs; full gameplay parity is not claimed.
Both 26.2 loaders also pass all four raw-fish variants through actual held-G charge/release
with daps enabled. `audit/slap-input-progress.json` retains the fourteen focused native probes,
six server suites and exact official sources supporting this input/configuration comparison.
The December 4 verification follow-up also refreshes the complete packaged 132-phase and
server configuration checks on both 26.2 loaders. The production JARs stay unchanged while
a test-only aerial oracle is aligned with impact/release rather than attack entry. A measured
stall passes; premature release is rejected. Earlier untraced aerial and unrelated flair
failures remain retained, not directly attributed or claimed as gameplay fixes. See
`audit/slap-input-packaged-progress.json` and `audit/aerial-slap-epoch-verification.json`.
This is not a newer upstream publication or a fresh six-target reconnect checkpoint.

### Independent 26.3 Port Lead

A separate CurseForge project, [Dap Your Homies by JonahsNotMyName](https://www.curseforge.com/minecraft/mc-mods/dap-your-homies),
labels itself an unofficial Fabric 26.3 port, not an Anteryo release. Its
[3.1.2 changelog](https://www.curseforge.com/minecraft/mc-mods/dap-your-homies/files/9585237)
lists a perfect-dap impact-frame crash with mobs visible, item/effect naming and model/icon
repairs, plus registry renames that remove existing items on upgrade. Those are leads for
independent regression coverage, not evidence that this port has the same faults or a reason
to copy incompatible registry changes. No code or registry renames from that project have
been imported. The official CurseForge 1.21.1 NeoForge 3.1.1 file page still identifies Anteryo;
the older cached full file index is not independent current-catalog confirmation.

## Earlier Backport Verification

- JDK 25, NeoForge 26.2.0.93, PAL `1.2.8+mc.26.2`.
- `./gradlew build runGameTestServer`: **28 tests passed**, comprising 27 mod tests and one
  built-in Minecraft test. Includes 88 packet codec round trips.
- `./gradlew -I scripts/verify-disabled-features.gradle runGameTestServer`: an isolated server
  with all 15 registration-gating feature switches disabled also passes all 88 codec checks.
  Its generated config is kept under `build/run-26.2/protocol-disabled/`, not the normal run directory.
- Added tests exercise both grab roles at the death/dimension event boundary, shield death,
  canceled death, logout and pending-throw cancellation, interrupted three-person groups,
  login modifiers, duplicate creative entries, and malformed throw power. Posted lifecycle events test the registered callbacks, not a full
  death/respawn or cross-dimension travel session.
- All three prior runtime audit failures now pass. The historical audit is retained rather
  than erased; unrelated no-grief, resource, configuration and rendering findings remain open.
- Tests discard outbound packets; real client/server negotiation and observer delivery are
  not established by codec or server-state tests. No new two-client playthrough was performed.
- Nothing was pushed, no existing 1.21.1 branch was changed, and no 26.1.2/26.3 release was made.

The above counts describe the earlier selected-fix milestone, not the current full port.
The earlier full-source checkpoint used 164 gameplay codecs and 109 client receivers. The
expanded handshake/slap-bury suite now contains 175 codecs, 116 client receivers, native rendering,
two independent clients, and the feature-specific limits in
[FEATURE_VERIFICATION.md](FEATURE_VERIFICATION.md). See [FULL_PORT_PROGRESS.md](FULL_PORT_PROGRESS.md)
for current target results. Local audit fixes additionally protect terrain in no-grief mode,
cancel high-five-pass work on both sides, honor its enable switch and pact hold duration,
clean Spin Yeet's launched state, and isolate concurrent hand-spin observer tracks.

Current static resource/config findings are in [audit/feature-assets-current.json](audit/feature-assets-current.json).
The earlier `feature-assets.json` is preserved as the baseline report.
