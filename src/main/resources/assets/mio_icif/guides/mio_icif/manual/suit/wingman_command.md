---
navigation:
  title: "Squad command"
  icon: mio_icif:module/item_module_entanglement_relay
  parent: suit/index.md
  position: 5
---

# Squad command

Hold **X** to command your Wingmen from the command wheel. Orders reach your Wingmen at any distance in your dimension.

A paired Armory Remote (worn or carried) gives the basic orders: the whole SQUAD page and the manual settings of the console; the squad HUD shows as well. Area suppression, the quantum actions, the data link, the quantum recall and Suit up, Send the suit, Remote pilot and Clean Slate on the SUIT page need a quantum suit with an active <ItemLink id="mio_icif:module/item_module_entanglement_relay" />; without it those slots are amber.

You need few orders: the Wingmen decide by themselves whom to fight, when to protect you and when to break off (see Wingman tactics on the Armory page).

## Command wheel

Hold **X** to open the wheel, move the mouse to a slot and let go; a click works too, and the centre cancels. A tap on **X** (without opening the wheel) is the Smart Ping: a focus attack on the enemy in your crosshair, PROTECT on a friend, or a HOLD POINT order on the ground there. A tap while you sneak, on a Wingman of yours, adds it to the selection or takes it out. A tap while you pilot a Wingman brings you back to your body. The wheel opens without Wingmen or an Entanglement Relay as well: the slots that need Wingmen are grey, the Gear page works. **G** only switches the mode of an electric tool.

The wheel has five pages, each slot one click: **Squad**, **Scheme**, **Actions**, **Suit** and **Gear**. Scroll the mouse wheel or click the tabs on top to turn pages. It opens on Squad when you have Wingmen to order, else on Scheme when you wear a nano or quantum piece, else on Suit. While it is open the vanilla HUD is hidden; the line at the bottom says what the slot under the mouse does, or why it can't be used. Grey means not now, amber means it needs the relay, red is a dangerous action, and the gold rim is the squad finisher's charge.

When the wheel opens, it takes the point and the creature in your crosshair (up to 256 blocks; a look at the sky gives a point 48 blocks ahead in the air). The Wingman cards on top choose all Wingmen or one: click a card, or press a number key (0 for all, 1–6 for the Wingman with that W number). Hold Shift or Ctrl with a click or a number to choose several: orders go to the chosen ones only.

| Squad page | What it does |
|---|---|
| Focus / Protect / Hold point | The slot at the top does what your crosshair says. On an enemy: attack it until it is down (up to 128 blocks from the Wingman), then go back to the point or the friend it kept before. On a friend (another player, a tamed animal, a villager, a golem that is not hostile to you): stay with it, fight what goes for it and stop the shots at it, until you say otherwise. On the ground: fly there and guard the point, engage hostile creatures within the hold radius (10 blocks), no fighting on the way. On the sky: each Wingman holds the place where it is now. With Shift: patrol a ring above the area and clear every hostile creature in it (14 blocks by default, server config suppressRadius); this needs the relay. |
| Back to me / Act freely | Ends the orders; the Wingmen break off at once and stay by you. They shoot down projectiles and fight only what goes for you or for them. They are free again when you hit a hostile mob, or when you choose the slot again (it reads Act freely). |
| Squad finisher | Can be picked when the finisher is charged and off cooldown; its label names the style it will use. See below. |
| Send one more | Deploys the next suit that can fly from the Armory paired with your remote; with Shift, every suit that can. |
| Recall all | Sends the Wingmen home to the Armory (with one selected, only that one). |

**Manual settings:** if you do not want to leave something to the Wingmen, use the second row of the squad strip in the Armory console. The first button chooses all Wingmen or one. The next ones set the stance (Auto stance, In the air, On foot), the role and cease fire; the last one sets the temper of the whole squad. **Role:** with one Wingman selected, steps its role: automatic, vanguard, flanker, guard (melee) or automatic, suppressor, guard (ranged). With all selected, every Wingman goes back to automatic roles. A role that no longer fits the weapon in hand is not used. **Cease fire:** a Wingman picks no target of its own, answers no squadmate's call and draws no mobs; an attack order still runs, and it still shoots down projectiles at you. Cease fire stays through saves and recalls. **Temper:** careful, it hunts less far, breaks off at 40 % health and keeps one more Wingman by you; bold, it hunts farther, presses on in an even fight and breaks off at 12 %; balanced is between them (25 %). Bosses, the target you call and the cover when you are badly hurt stay the same.

**Scheme page:** the four schemes and the Suit page of the management panel. **Actions page:** all actions of the units and cores that run, with their cooldowns. See [Schemes and focus](schemes.md).

**Suit page:** Suit up, Send suit, Pilot, Quantum recall, Call a piece, Clean Slate (red) (see Suit actions below).

**Gear page:** tactical map, holo table, jetpack mode, data link on/off, HUD on/off, HUD layout, Singularity panel.

## Keys

Since 0.1.11.230 the keys are consolidated; by default only these are taken:

| Key | Does |
|---|---|
| **X** | Hold: the command wheel (scroll for pages, number keys pick Wingmen). Tap: the Smart Ping. |
| **V** / **B** | Main action / second action. The suit chooses them by the scheme, or you set them on the Suit page. Hold **B**: the ring of all actions. |
| **G** | With an electric tool in hand: switch its mode. |
| **Left Alt** | Tap: open the Singularity panel. Hold: the suit detail view. |
| Sprint | Throttle of the Special Maneuver Mode and the jetpack boost. |

The tactical map, piece call, remote pilot, jetpack mode, HUD on/off and layout, core burst, boost and detail view can still have keys of their own in the controls, unbound by default. On an update from an older version, bindings still on their old default move to the new one; keys you set yourself stay as they are.

A Wingman on an order no longer follows you: it guards its point instead of staying within 28 blocks of you. A Wingman in an unloaded chunk cannot move; the squad list shows it as unloaded, and the quantum recall or "Recall all" in the console reaches it.

## Data link

With the data link on, the hostile creatures your Wingmen see (24 blocks around each) are marked on the holomap, the tactical map and the holo table. With the Fleet Datalink coupling you also get the world markers and your crosshair target becomes the Wingmen's first target.

## Quantum recall

Every Wingman you own folds back into its Armory at once: in any dimension, loaded or not (an unloaded Wingman's chunk loads for a moment). It costs 30 coherence and has a 30 s cooldown.

## Suit actions

The actions of the wheel's Suit page:

- **Suit up:** the selected Wingman (else the nearest) flies in front of you; its pieces fly onto you one by one, then your old pieces fly onto it, and it goes back to the squad in your old gear. A slot with Curse of Binding is left alone; with fewer than two armor pieces left the Wingman goes home.
- **Eject:** the suit you wear leaves your body and assembles into a Wingman in front of you. It needs at least two armor pieces, none in need of repair; there is no launch cost, only the upkeep reserve is charged. It belongs to the Armory of your paired remote and takes that Armory's first free suit position when it goes home.
- **Remote pilot:** you fly one Wingman directly, seeing through its eyes (a key can be bound in the controls). The movement keys fly along your look, jump goes up, sneak goes down, sprint goes faster, attack strikes or fires (a strike has a short wind-up, then hits what is in the crosshair), use boosts along the look. Your body stays where it is and your other Wingmen guard it. It ends at the first hurt to your body, when the Wingman is more than 128 blocks from the body or in another dimension, or when the command link fails. To leave it yourself, tap X or choose Back to your body on the wheel.
- **Clean Slate:** choose it twice within 3 seconds (the first time only asks). Every loaded Wingman climbs into a ring 12 blocks above you and bursts, one after another; the gear flies home to the Armory. It is a show: nothing is destroyed and no one is hurt.
- **Call a piece:** a small panel opens; choose a piece to fly from the Armory onto you. When the Armory has more than one, scroll to choose. The text shows the suit it comes from.
- **Quantum recall:** see below.
- **Emergency rescue (automatic):** in a lethal fall (the void too) the nearest Wingman within 64 blocks races to catch you, then swaps suits with you when you wear less armor than it. Under 25% health with fewer than two armor pieces on, it comes to swap suits at once. Each Wingman rescues at most once a minute. Config Wingmen.emergencyRescue turns it off.

## Modules on a Wingman

Since 0.1.11.312 the suit itself sets what a Wingman can take: each nano piece +3 max health, each quantum piece +5 max health and +2.5 shield, and any frame core +5 shield more. The shield comes back a point a second after 4 s without a hit, 300 EU a point. Every module has one effect on a Wingman (in the table below and on the console's stats card).

| Module | On a Wingman |
|---|---|
| Living Nano Lining | +2.5 max health per piece; out-of-combat repair heals 2 a pulse (1 without). |
| Resonance Field | +4 max health (Mk.II +8), damage taken x0.85 (Mk.II x0.75). It breaks no blocks. |
| Deflector | Intercept range 5 → 7.5 blocks (Mk II 8.5) with a shorter interval; intercepts 4 → 6 (Mk II 8). |
| Solar Array Frame Core, Micro-Energy Lattice | Charge the suit and the upkeep reserve under open sky. |
| Any nano or quantum piece | After 5 s out of combat it heals every second, 160 EU each, to full health (other gear repairs only a badly hurt Wingman, to 60 %). An energy weapon in hand that runs dry is charged straight from the suit and the reserve, leaving 2 minutes of upkeep. |
| Propulsion core (chest frame core) | With 3 or more hostiles within 5 blocks: arc discharge, 8 damage each and a knockback. Cooldown 15 s, 400k EU. |
| Graviton core (chest frame core) | With 3 or more hostiles within 6 blocks of its target: a gravity well pulls them in and slows them for 2 s. Cooldown 20 s, 400k EU. |
| Nano suit (any piece) | Against a target of 40 max health or more: nano burst, ×1.3 damage and faster for 4 s. Cooldown 30 s, 200k EU. |
| Deflector Mk II or better | Below 40% health: a force field, hits do ×0.25 for 6 s. Cooldown 30 s, 500k EU. |
| Seismic Ore Scanner | search range +25% underground (no sky) |
| Grid Telemetry Sensor | upkeep −10% |
| Biometric Scanner (ESP) | search range +25% |
| Behavior Predictor | melee damage +10% |
| Tactical 3D Holomap | search range +15% |
| Threat Sensor | spots mobs hunting you from ×1.5 as far, blast damage ×0.6 |
| Fire-Control Computer | aim time −30%, ranged damage +15% |
| Nano Myofiber | melee damage +15% |
| Thermal Control System | fire damage ×0.4, time between shots −15% |
| Electronic Warfare Array | staggers last ×1.25, spoils bow draws near it every 3 s |
| Optical Camouflage | draws no aggro; mobs it hits do not turn on it; 15% of attacks miss it |
| Environment Seal | immune to poison and wither, never drowns |
| Micro-Energy Lattice | takes +25% reserve along; charges it 200 EU/s in combat and under open sky |
| Adaptive Soles | knockback resistance +50%, walks 25% faster |
| Nano Recon Cloud | its target glows |
| Kinetic Armor Mesh | projectile damage ×0.7 |
| Self-Repair Coat | repairs after 2 s out of combat, +1 per pulse |
| Phase Jump Drive | boost cooldown halved |
| Phase Modulator | damage to bosses +20% |
| Coherence Capacitor | upkeep −20% |
| Entanglement Relay | its combos, staggers and kills charge the squad finisher ×1.5 |
| Quantum Compute Core | all damage +8% |

## Stats card before a sortie

On the Armory console, hold the mouse over a suit's name or status to see what it would fly as: health, shield and armour, its melee blow or ranged fire (likely a suppressor), how long it flies on its own charge and the reserve, which modules work on a Wingman and what they do, and its record and rank.

## Service record and rank

Each suit has a service record: its number, the day it first flew, its time in the air, kills, sorties, times shot down, whom it caught and who caught it, and the last 12 things that mattered. The chestplate carries it, so it goes along into another row, into another Armory and onto you; a suit without a chestplate is counted by its row. Point at the name of the suit in the console to read it, and hold Shift for all of it.

Damage and skill cooldowns go with the chestplate too: a suit that comes home and is sent out again at once is still damaged, and its skills still have to wait.

 At 10, 50, 150 and 400 kills it is promoted to Regular, Veteran, Ace and Legend, with a callout and a burst of light. Rank is only for show: gold rank bars on the squad card and under the name on the console, no stat changes. What a suit has been through leans its temper a little: one that often caught others is readier to do it again. The effect is small and needs no care from you. The callsign is the suit's name, which the console can rename.

## Power and wear warnings

A Wingman calls out with 60 s and with 15 s of its own flight time left, and when a piece of its gear is down to a fifth of its durability. When power or wear sends it home while it still has half its health, its target is alive and you have given no other order, it says it is finishing that target first and fights on for at most 15 s; it leaves when the target dies, its health drops under half or the time is up. Its squad card reads "Finishing, then home" meanwhile.

## Squad HUD

While the command link works, a squad panel on the left lists each Wingman by its number (W1 to W6: the Armory suit it came from, so the number stays when other Wingmen come and go) with what it does or the order it follows, its distance from you and its flight time left. The small line under that is the reason, for example "it is after you", "friend in the line", "no way through" or "low on power". An amber reason is something it cannot do, or something for you to know. The line on top of the panel is how the whole squad carries itself: pressing, in an even fight, covering you, getting you out, or at ease when there is no enemy. The ring round the number is its health. The short arcs over the ring are the shots it can still stop. The arcs under the ring are its rank. Wingmen out of view get a mark on the ring round the aim point; it turns red, as the marker does, when a Wingman is hit, calls for help or is shot down. Since 0.1.11.309: the ring of a Wingman shot down breaks in three and shows its repair time; an unloaded Wingman gets a hollow marker and its distance at its last place, and the console lists its dimension and coordinates; when the rows do not fit they shrink to one line, and the last row says how many more there are; the callouts sit under the panel, or to its right when there is no room. While you hold the detail view, the suit panel takes the place of the squad panel. Only your own Wingmen leave a lasting lock marker on their targets; other players' Wingmen only flash. In the world, hold points, suppression rings and focus targets are marked for you alone.

## How orders end

- A focus attack is an order for a while: it ends when the target is down, lost, or out of reach three times. The Wingman then goes back to the point or the friend it kept before, or to you.
- Hold point and Protect stay until you end them, give another order or recall. A badly hurt Wingman within 48 blocks of you comes to you for repair first, then goes back to its post.
- When the friend it protects is down, or cannot be found for 10 seconds, the Wingman tells you and forms up.
- It reports when it is in position, when there is no way, when the target is lost and when the friend is down. It does not pretend to follow an order it cannot carry out.
- Cease fire, Hold point and Protect are kept through saves and restarts.

## Squad finisher

Since 0.1.11.311 the squad's combos (hits on the mob you just hit), staggers and kills charge the squad finisher; at 100% it can be released. Out of combat for 20 s the charge runs down slowly; it costs no energy. Release it with **Squad finisher** on the wheel's Squad page, or set V/B to "Squad finisher" in the Singularity panel. With **Auto finisher** on (console, Armory tab; off by default) the squad releases it by itself when it is full and a fitting target is near.

Each release picks one of the styles that fit the fight, at random, never the same twice in a row:

- **Sync dive:** always fits (the only one against a flying target or with 2 Wingmen). Every Wingman dives at the target at once: one blow of 3 times their damage together; hostiles within 4 blocks take 50% and reel for 3 s.
- **Encircle:** with 4 or more hostiles within 6 blocks of the target, the target over 8 blocks from you. The Wingmen ring the target, the ring closes and pulls the mobs in, then bursts.
- **Role relay:** with 3 or more roles in the squad and a target of 40 max health or a boss. The vanguard slams and staggers, the flanker cuts from behind, the suppressor fires on every mob near and slows them, the guard shields you, then the closing blow.

A boss takes half. It needs at least 2 Wingmen; Wingmen holding fire, retreating or on another order (except hold) stay out. Cooldown 60 s. The charge, the next style or the cooldown show under the squad panel.

## Boss fights

With a boss (the Ender Dragon, the Wither, an elder guardian, or any creature tagged as a boss) within 48 blocks of you:

- The Wingmen may go up to 64 blocks from you instead of 28.
- Ranged Wingmen circle the boss at 14 blocks; while End crystals stand, they shoot those first, one crystal each.
- Melee Wingmen go in only while the dragon is perched or the Wither has no armour yet; otherwise they stay by you.
- The Warden is no boss: it is still left alone.
- The boss's name and health show under the squad panel.

## Reinforcement

On the console's Armory tab, each suit at home has a "Fill" button on its card (off by default, cyan when on). A suit with it on flies in 3 s after a Wingman of the same Armory is shot down, or flies home damaged or out of power: the readiest that is home, not under repair, has armour and more than half its charge, at the usual cost and within the cap. When none can fly yet, the call is kept for 2 minutes, and the first that can comes. It ends when you leave the game. It calls "reinforcing".

## Working with you

- A mob your landing shockwave or nano EMP hits is marked for 5 s: the squad takes it as your called target, and its stagger lasts 1.5 times as long.
- When you block a blow with a shield, a guard near, or a Wingman called back to you, dashes in, shoves the attacker 3 blocks back and staggers it (once per 2 s per Wingman).

## 3D holo table

With a <ItemLink id="mio_icif:module/item_module_holomap_mk2" />, choose Holo table on the wheel's Gear page. A hologram of the terrain around you rises in front of you: the columns grow out from the centre, interference bands and a scan line run over it. It shows you, your Wingmen with their numbers and orders, hostile creatures (the ones in the data link with a ring), other players and, with Ore Hologram, the scanned ores.

- Drag: turn the table. Mouse wheel: 24, 48 or 96 blocks.
- Left click on the terrain: HOLD POINT there. Right click: SUPPRESS there. Left click on an enemy: FOCUS. Left click on a friend: PROTECT.
- H: HOLD. F: FORM UP. 1 to 6: choose the Wingman with that number. 0: all Wingmen. Hold Shift or Ctrl to choose several. A held key acts once.
