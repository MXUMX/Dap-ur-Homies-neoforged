# Dap ur Homies: Features and Keybinds

Default controls in the current 26.x port source, shared by the NeoForge and Fabric builds. This describes the local `3.1.1-port.2` development snapshot, not a certification that every feature has passed multiplayer playthrough testing. Features can be disabled in the server configuration.

The six registered mod bindings are `G`, `H`, `R`, `T`, `V`, and `M`, under **Dap ur Homies** in Minecraft's Controls menu. `Shift`, `Space`, `W/A/S/D`, and sprint below mean the default vanilla controls. Some contextual handlers still read physical keys directly; rebinding the main action does not update every contextual shortcut. `F` is a contextual input, not a registered mod binding, and can also trigger vanilla swap-offhand.

*   Charged dap with `G`: hold to charge, then release near your partner with an empty main hand
*   Dap timing tiers: determined by the players' charge/release timing; no separate key
*   Dap combo chain: fully charge `G` while stationary facing your partner, then release roughly 0.3 seconds apart; follow the `G` / `H` prompts, pressing three times when shown. Enabled by default for new installs; existing configs with `enableDapCombo: false` stay disabled until changed
*   Dap hold/group dap: the legacy mode has no active starter and its hold-loop input is unbound and unavailable in Controls, matching both inspected official builds; releasing `G` sends a nearby group-join request, but does not start this mode. This is separate from the active face-to-face `G` hold loop below
*   Face-to-face / normal dap: use `G` while facing your partner; both hold `G` during the handshake loop and release to end it
*   Fire dap: hold `G` while moving to build fire charge, then release near your partner; press `G` again during the fire-combo follow-up prompt. Natural moving charge and the follow-up pass on all six development builds; mounted and other variants still need playthrough verification. The old `J` shortcut is not used
*   Heaven dap: keep moving with `G` held for another five seconds at maximum fire until Heaven-ready; both partners must be ready and meet the high-speed requirement, then release `G` in contact. No separate key. Natural entry, flight/cutscene, safe return and sound/control recovery pass on all six development builds with granted Speed and no-grief terrain
*   Legendary dap: high charge with at least 25 blocks/second of combined recent speed selects legendary tier on release. The ordinary charged-pair outcome deliberately kills both players, including with offhand totems; this is separate from satisfying Heaven's conditions. No separate key
*   Dap flair and sike follow-up: press `G` during the corresponding on-screen follow-up window
*   High five with `H`, with an empty main hand
*   High five combo: both players press `H` again during the combo window
*   Passing high five: use `H` while passing another player with their hand raised; positioning selects the passing variant
*   Ready high five: both players enter grab-ready with `R`, then press `H` close together; jumping selects the airborne variant
*   Sike / fake-out high five: hold right-click before pressing `H`, outside grab-ready mode; press `G` during the follow-up prompt
*   Directional handshake: raise your hand with `H`, then right-click to toggle handshake-ready; use `W/A/S/D` during the handshake and `F` to end it
*   Friendship pact: both fully charge `G` and right-click each other, then keep holding `G` through the face-to-face handshake loop until the pact seals. Repeat the handshake to confirm an existing pact, then release `G`. `/handshake` shows your active pact, `/handshake <player>` shows the record, and `/handshake <player> broken` declares a betrayal
*   Hug: both players enter grab-ready with `R`, face each other nearby, and hold `Shift` for about one second without right-click; release and press `Shift` again to cancel once the hug is established
*   QTE interactions, including dap chains and fusion: press the displayed `G` / `H` prompt; the old list's separate "QTE hug" is not a separately wired input flow in this snapshot
*   Post-dap duo pose: both players hold `F` for at least 0.2 seconds within the three-second window after a qualifying dap/combo, within five blocks of each other; keep holding through the pose. Release together within 0.5 seconds for the synchronized finish, or let one player release to end it after that grace period. The ending locks movement for about 1.625 seconds before normal controls return
*   Huddle: hold `G` + `Shift` near other players with an empty main hand; hold `G` to keep the group open, release to begin, then tap `G` for the shared bar and final break prompt; press `Shift` again to leave after the initial grace period. Huddle fixes and validation are still in progress; avoid huddles in the published `port.1` beta
*   Grab players with `R`: toggle grab-ready with empty hands; the other player right-clicks you within reach to be picked up. Press `R` again to cancel readiness or drop your passenger
*   Escape another player's grab with `Shift`
*   Throw grabbed players: hold right-click to charge, then release; `T` is not the throw control
*   Human shield mode: left-click while holding a player to toggle it; disable shield mode before throwing. Native melee/arrow damage redirection and exit/drop recovery pass on all six development builds
*   Spin after being thrown: press and hold `Shift` while airborne to spin and slow your fall; release to stop spinning. Ordinary spin does not grant fall-damage immunity
*   Helicopter pickup/flight: while spinning after a throw, brush close to a grounded player to automatically pick them up and launch upward together; release `Shift` to begin the shared mega ground pound. The local `port.2` build protects the rider from that shared impact, not from unrelated damage
*   Ground pound: release `Shift` to stop an ordinary spin, then press it again within 0.3 seconds to dive; helicopter mode starts the mega dive directly on release
*   Airborne steering after a throw: `W/A/S/D`; releasing the keys stops added steering acceleration, not existing momentum. Four-direction steering and release/landing recovery pass on all six development builds
*   Elytra boost after a throw: press `Space` with an elytra equipped. Native boost, repeat-input handling and landing/control recovery pass on all six development builds with non-flying Creative fixtures
*   Spear strike / missile steering: hold right-click while airborne after a throw, holding a spear or trident in the main hand and without riding another entity; steer with the mouse. Item IDs containing `spear`, `lance`, `pike`, or `javelin` qualify by default; `spearItemMatches` customizes that list and `spearAnyItem` permits any nonempty main-hand item. Missile mode is controlled by `/spearmissile on` or `/spearmissile off` (operator permission required)
*   Hand spin: both players enter grab-ready with `R`, face each other, and hold physical `G`; release `G` to exit
*   Spin Yeet: hold `M` near a living entity to start spinning it, then release `M` to launch it
*   Push interaction: enter grab-ready with `R`, then hold `Shift` + right-click for about 1.5 seconds to prepare. Keep holding `Shift`; the other player right-clicks you to launch. Release `Shift` to leave push-ready mode. Jumping just before accepting selects the high boost; the old push handler without `R` readiness is not initialized
*   Fall catch: enter catch/grab-ready with `R` and position yourself to catch the falling player; catching is proximity-based
*   Fall dap: hold `G` during a long fall without an elytra; it requires at least 20 blocks of tracked falling distance, ordinary dap charge and another 750 ms of fall charge. Descend close above another player to hit; sprinting with a fully charged dap suppresses it
*   Squash animation: a fall-dap hit squashes the target for 25 seconds, damages them and drops their main-hand/offhand items and helmet; no separate key. Native hit, miss and full recovery pass on all six development builds with a Creative attacker and Survival victim
*   Mario jump off another player: press `Space` while on their head
*   Kick with `T`; while sprinting, hold `T` to charge and release it for a drop kick. `T` also opens Minecraft chat by default; rebind the mod's `T` action to `K` in Controls to avoid the conflict. Normal kicks, short-charge releases and full dropkicks pass on all six development builds with that rebind
*   Clap with `V`, with an empty main hand while not in a conflicting interaction; pressing again within 600 ms selects the medium clap, or within 200 ms selects the strong clap, which frightens nearby animals. Nearby players clapping together can trigger synchronized effects. `V` is not the human-shield toggle
*   Todo effect: while the effect is active, aim at an entity and press `V` to swap places with it. To swap two other entities instead, hold right-click with an empty main hand, aim at the first entity and press `V`, then aim at the second and press `V` again
*   Todo slide / kick: earn Todo through Black Flash, throw your partner with a charged right-click release, then aim at them while airborne and press `V` after the throw animation finishes. Turn with the mouse during the slide and left-click / Attack a living target to kick it; a successful kick grants another Black Flash reward to you and the swapped partner
*   High-five/dap clash: tap physical `Space` during the clash; newly pressing physical `G`, `H`, `R`, or either `Shift` cancels it
*   Black Flash chain: a synchronized perfect `G` dap can randomly trigger Black Flash; press `G` again during each follow-up spark window to chain up to four hits. These are timed re-dap windows, not the generic `G` / `H` QTE prompt. Each landed hit grants the Todo effect used by the `V` swap; use left-click / Attack during its slide attack
*   Meteor strike: press physical `G` when the ability is granted and ready; no separate registered meteor key
*   Slap / fish slap: hold and release `G` while targeting another player; holding a supported raw fish selects fish slap
*   Strong slap: toggle arming with `/slap`, then charge/release `G` behind another player and follow the QTE prompts
*   Buried-player escape: press `Space` after the initial stuck period; another player can also dig you out
*   Broken-neck resistance: attempting to look upward with the mouse triggers the resistance input
*   Sit mechanic with `/sit`; a nearby helper holds `F` to reach down, then releases `F` within 1.5 blocks to help the sitter up. Use `/sit` again to stand normally. Native Survival assist/recovery and out-of-range release pass on all six development builds
*   Black hood: right-click another player while holding the hood to equip it; its original equipper or an operator can `Shift` + right-click the hooded player to remove it
*   Cuffed-player interactions: `Shift` + right-click with an empty hand to carry a cuffed player; `Shift` + right-click an entity or block to drop them; right-click the cuffed player with food or a potion to administer it. Cuffing itself is command-controlled, not a dedicated key
*   Bros mode: both players hold `G` + `H` near each other to enter, then release both before using abilities; press `Shift` to leave
*   Bros shield break / reformation: depleting the shield automatically separates the pair and deals 18 damage to each player. Walk back together and use `G` + `H` to reform; an early rejoin keeps only the recovered shield strength, which regenerates over 45 seconds outside Bros mode. No separate key
*   Bros Rush: both players tap `G`
*   Bros Pulse: both players tap `H`
*   Bros shield recharge: both players hold `G`
*   Bros Bunker: both players hold `H`
*   Bros movement: `W/A/S/D`, sprint, and mouse turning control the shared pair; small obstacles use automatic stepping. The inspected Bros handler does not have a dedicated jump input
*   Mahito potion effect: drink the Mahito potion, then dap your partner with `G` to consume your effect and curse them. The curse begins after about two seconds and kills its victim after about six seconds; this is intentional. Drinking milk before the dap removes your potion effect and prevents that transfer. No dedicated Mahito key
*   First-person animation support: automatic; no dedicated mod key
*   Custom sounds: automatic; no dedicated key
*   Custom player animations through Player Animation Library: automatic; no dedicated key
*   Client comfort settings with `/dap settings`; `/coopshake` toggles camera shake and `/coopflash` toggles impact frames
*   Main config file: `config/coopmoves.json`; client comfort config: `config/coopmoves_client.json`
*   Inactive legacy shortcuts: `J` (Divine Flame) and `L` (Bonk) exist in source handlers but are not registered by the current client initializer; neither is an available mod keybind in this snapshot

Source basis: [client registration](src/main/java/com/cooptest/TestCoopClient.java), [grab/mouse controls](src/main/java/com/cooptest/GrabInputHandler.java), and the registered contextual handlers in [client](src/main/java/com/cooptest/client), [highfive](src/main/java/com/cooptest/highfive/client), [spin](src/main/java/com/cooptest/spin/client), and [bros](src/main/java/com/cooptest/bros/client). Operator/debug commands are outside this gameplay-keybind list.
