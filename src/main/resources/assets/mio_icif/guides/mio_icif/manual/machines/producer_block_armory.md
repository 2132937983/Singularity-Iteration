---
navigation:
  title: "Armory"
  icon: mio_icif:producer/block_armory
  parent: machines.md
  position: 9
item_ids:
  - mio_icif:producer/block_armory
---

# Armory

<Row>
  <BlockImage id="mio_icif:producer/block_armory" scale="3" />
</Row>

## Function

The Armory stores six suits. Each suit has six pieces: helmet, chestplate, leggings, boots, main hand and off hand.
The Armory flies a stored suit to its owner on command, or sends it out as a Wingman that fights next to you.
The Armory repairs and charges the stored pieces with EU. Botania gear uses mana from the Armory mana tank.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | HV (512 EU); one tier up for each transformer upgrade (EV 2,048, IV 8,192, LuV 32,768) |
| Priority input per tick | 512 EU/t (follows the transformer upgrades) |
| Energy storage | 1,000,000 EU; 1,000,000 EU more for each energy storage upgrade |
| Upgrade slots | 3 (transformer, energy storage, overclocker) |
| Maintenance budget | 4 times the input in EU/t (HV 2,048) |
| Charging | each piece at its own charge rate (quantum 12,000 EU/t a piece) |
| Repair | 1 point a piece per tick, doubled by each overclocker upgrade (at most 8) |

The game measured these values from the block entity of this version.

## Procedure

1. Connect an HV cable to the Armory.
2. Right-click the powered Armory to become its owner.
3. Put your gear into the suit slots in the GUI.
4. Sneak and right-click the Armory with an Armory Remote Controller to pair the remote.
5. Wear the remote in a charm or belt accessory slot (carrying it works too).
6. Open the Armory section of the Equipment Console and click "Wear" on a suit card, or "Deploy" to send it out as a Wingman.
7. Hold **X** to open the command wheel and give your squad orders (see [Squad command](../suit/wingman_command.md)).

## Rules

- The Armory needs stored EU before it accepts an owner. Only the owner can open, use or break a bound Armory.
- The Armory accepts equipment from every mod: the armour positions take armour for that body slot, and the hands take any item that is not body armour. A modpack can keep items out with the item tag `mio_icif:armory_blacklist` (empty by default).
- Each summon costs EU. The cost increases with the distance and with a change of dimension.

## Upgrades and charging

The 3 upgrade slots are on the Opts page of the side panel at the right of the screen, with the input, the buffer and the repair speed below them. Each transformer upgrade raises the input one tier (HV 512 → EV 2,048 → IV 8,192 → LuV 32,768 EU/t), each energy storage upgrade adds 1,000,000 EU of buffer, and each overclocker upgrade doubles the repair (1, 2, 4, 8 points a piece per tick).

Each piece charges at its own charge rate (quantum 12,000 EU/t a piece), and a tick spends at most 4 times the input, from the buffer first. An empty quantum suit (40 million EU) takes about 65 minutes without upgrades (the HV input is the limit) and about 1 minute with 3 transformer upgrades. The machine overclock slider does not show for the Armory.

## The holo table

The Armory is a one-block holo table. A small hologram of one stored suit stands on the iris, turns once in 10 s, then the next suit comes up. Six lights on the front rim stand for the six suits: cyan stored, amber out as a Wingman, green being serviced (breathing green while a suit is under repair), dark empty; the light of the shown suit is larger. The front screen has a row per suit with its status and how many pieces are stored.

While it repairs and charges, two arms on the back reach over the hologram with sparks and a scan ring moves up and down it (amber or violet blinking: waiting for power or mana). When a unit is installed at the table, the arms put it into the chest of that suit's hologram, the chest flashes, and that suit stays on the table for 5 s.

For a summon the hologram steps aside, an iris hatch twists open and the pieces fly out; a returning piece comes in the same way. A summon from far away or from another dimension opens a transfer gate in the sky for each piece: the piece leaves it with afterimages, and a piece that flies home to the sky goes into a gate. Client option armory_fx.

## Screen and console

The Armory screen is one vanilla frame. The six suit rows are on the left: click a name to select the suit, double-click to rename it; the "n/6" under it counts the slots. The energy and the maintenance state are written under the energy bar; without a grid the reason stands in the title row. The side panel on the right has three pages:

- **View:** the selected suit as a hologram; drag to turn, scroll to zoom.
- **Mods:** click a Nano or Quantum piece to see its lattice or units and the installed modules (× takes one out); put a module in the slot below and press Install.
- **Opts:** three access buttons (Locked, Deposit, Open), the 3 upgrade slots and their read-out, the owner, and Unbind (Shift-click).

The Armory tab of the Equipment Console shows one card per suit: name, rank in gold, state (home n/6; out with mode and flight time; repair countdown), pieces and buttons. The buttons follow the state: at home "Fill / Wear / Deploy / Ally", out "Recall", and under repair "Deploy" is greyed. A Wingman's health and charge bars sit on its card. The "Worn" row at the top shows your armour and "Return"; the squad row has the Wingman count, the mode (also used for the next deploy), the auto finisher and Recall all. Empty suit slots and a missing projector fold into one line each. Hover a name for the stat card; the console also shows the suit under the mouse as a hologram beside its window, with a frame in the colour of the charge round each stored piece.

**Fill** (off by default, cyan when on, only the owner can change it): 3 s after a Wingman of this Armory is shot down, the first suit with Fill on that is home and not under repair flies in, at the usual cost. If none can, you are told why.

## Display pods and the hangar

- **Armor Showcase:** link a glass display pod within 16 blocks to a suit with the remote, and that suit launches from the iris on top of the pod (see [Armor Showcase](producer_block_armor_showcase.md)).
- **Armory Hangar:** an Armory can have one hangar within 16 blocks (a 3 x 3 x 3 multiblock with six racks round a launch pad, linked with the remote). Every suit not in a display pod hangs on its rack, is repaired and charged 8 times faster and launches from its rack; Wingmen take off from and land on the pad. A rack shows the repair time left (see [Armory Hangar](producer_block_armory_hangar.md)).

## Wingmen

A Wingman is a stored suit that flies and fights next to you as an empty suit of armor. It wears the real items of the suit (four armor pieces, main hand, off hand), so it has the armor value, the weapon damage and the enchantments of the suit.

- **Deploy:** press "Deploy" on a suit card in the console, or use Send one more on the command wheel. The suit needs at least one armor piece. The cost is the same as a summon.
- **What it does:** a Wingman decides by itself; there is no mode to set. In this order: it shoots down hostile projectiles that fly at you (those of hostile mobs, of mobs hunting you, of players of another team or of none; potions and ender pearls pass); badly hurt, it breaks off; it fights, first the mob you hit, then the mobs that go for you, then the nearest hostile mobs; with nothing to do it follows you. When three or more mobs hunt you, the Wingmen draw them off. The squad panel says what each one does and why. Your hit calls the squad on a hostile mob only; a neutral creature is attacked when it fights you, or on an order.
- **Back to me:** the one thing to tell it. On the wheel, "Back to me" makes the Wingmen break off at once and stay by you; they still shoot down projectiles and fight only what goes for you or for them. They are free again when you hit a hostile mob (after 5 s), or when you choose "Act freely".
- **Recall:** "Recall" or "Recall all" in the console or on the wheel, or sneak and use an empty hand on your Wingman. A Wingman also goes home when you log off; when you switch to spectator mode it waits where it is for 30 s first. When you die, your Wingmen guard the place for up to 2 minutes (your dropped items too): they form up when you come back within 24 blocks, take your new orders, and fly home when the time is over.
- **Other dimensions (the Nether, the End):** when you go through a portal, the Wingmen following you come along and land beside you where there is room. A Wingman on a HOLD POINT order, one you pilot, and one on its way home stay in the old dimension and go home to the Armory; you are told how many stayed behind. A Wingman that drops into the void off the End's edge is removed at once and its gear goes back to the Armory.
- **Shot down:** a fatal hit shoots a Wingman down: it spins and falls smoking, and when it hits the ground (water, a wall, or after 4 s at most) it bursts and its gear goes back to the Armory (to your inventory if the Armory is gone, else it drops at the Wingman); nothing is lost. That suit is repaired for 2 minutes before it can fly as a Wingman again (you can still wear it); the console says "Repair 1:23" and the squad panel keeps a dark card with the time. A falling Wingman cannot be hurt, and you and your other Wingmen cannot hurt it. Only the void and /kill remove it at once.
- **Wear:** a Wingman wears its gear as a player does: hits on it wear the armor, its melee hits and shots wear the weapon (1 each). Nothing breaks: when any piece is below 10 % durability, the Wingman returns to the Armory, which repairs it, and a suit below 10 % cannot deploy. Bows and crossbows use no arrows. Energy weapons use their own charge; out of charge, the Wingman fights in melee for 10 seconds before it tries to fire again, and you are told once which Wingman it is.
- **Clicks:** your clicks pass through your own Wingmen, so placing, digging and doors are not blocked. Sneak to click one.

## Sortie and return

- A player has at most 4 Wingmen (config Wingmen.maxPerPlayer, up to 8), counting the ones in unloaded chunks.
- A suit out as a Wingman shows "Out" in the console. Its positions are kept for the Wingman: "send home", pipes and storage buses put nothing there, and the pieces come back to their places.
- When the Armory is far away or in another dimension, the Wingman drops in where there is room above you (up to 18 blocks), else beside you; with no room at all it does not deploy and nothing is paid.
- "Recall all" (console or wheel) also reaches the Wingmen in unloaded chunks: their chunk loads for a moment and the suit goes straight home. The same happens when you log off.
- Upkeep is 160 EU per second by default. At deployment the Armory charges the Wingman with an upkeep reserve of 10 minutes (96,000 EU; less when the Armory has less). The electric pieces of the suit pay first, then the reserve, then the Armory (only while it is loaded), so a Wingman in plain armor flies about 10 minutes away from your base. The rest of the reserve goes back to the Armory when the Wingman returns. After 5 seconds without upkeep the Wingman returns.
- The flight time left (what the suit charge and the reserve pay for) shows in the suit card of the console, in the squad HUD and in Jade; it turns red under one minute, and "Armory" means the Armory is paying. At 15 s left the Wingman sags once, comes to, and its thrusters flicker.

## Wingman safety

- Mob capture tools (soul vials, the mob imprisonment tool, containment jars, capture balls) cannot take a Wingman: an item used on a Wingman does nothing, and the Wingman is in the capture blacklist tags of these mods and in c:capturing_not_supported.
- Each deployment has a sortie token. A copy of a Wingman whose suit already went home (for example from a capture tool of an older version) is removed when it appears, without items. The owner gets a chat message.
- If the tick of a Wingman or of an effect that it made (a slash of SlashBlade, for example) fails, the suit goes home and the Wingman leaves instead of a crash. The server log has the details.
- A Wingman has all player attributes (reach, sweeping, luck and others), so weapons of other mods work in its hands.
- A sortie's kills, a retreat and a Clean Slate climb survive a chunk unload or a restart; after a restart the squad panel's shot-down cards come back from the Armory's repairs.

## Choosing targets

A Wingman goes first for the mob you hit, then a creeper near you (more urgent when it fuses), the mob that hit you, mobs that hunt you (ranged attackers first), then the nearest hostile mobs. On the mob you hit every ranged Wingman fires, at most two melee Wingmen take turns, and the rest take the threats round it. Otherwise the Wingmen spread over different targets.

It attacks only creatures that it, you or another of your Wingmen can see, and those that hunt you, hit you, were hit by you or are marked by you. One behind rock that it can neither reach nor see is no target; one in another tunnel, a long way round, only while it hunts you. A target out of sight is searched for where it was last seen, and given up if it is not there.

## Roles

Wingmen take roles by themselves from their weapons and the squad order, given out again every second; the colour on the squad panel shows the role. Wingmen called back to you have none. You can set a role for one Wingman in the console's squad strip.

- **Suppressor:** every ranged Wingman. It shoots ranged mobs and mobs in a group first, and its hits slow for 2 s.
- **Vanguard:** the melee Wingman with the heaviest weapon (an axe before a sword). It goes at mobs head on from your side, prefers the tough ones and the ones coming for you, shoves mobs off you and draws up to 5 mobs.
- **Flanker:** the other melee Wingmen. They come in from behind, join the squad's fights, finish the wounded, and a blow in the back does x1.25.
- **Guard:** with four or more Wingmen in the fight the last melee one keeps by you (mobs coming for you, intercepts, shoves) and does not take your calls; while nothing threatens you it fights near you.

## Fighting

- **Ranged weapons:** the Wingman picks a firing position with a clear line of fire on the far side of the target, up high, never with you or a squadmate in the line; when only the head of the target shows, it aims at the head. A mob that comes too close makes it boost away with its thrusters. Before a shot it aims with a laser from the muzzle that brightens: 6 ticks for a crossbow or a gun, 8 for a bow, 10 for a trident, 12 for the rocket launcher and the plasma gun (whose hits do x1.25). The aim runs alongside the cooldown, so only the first shot of a fight comes later. The farther the target, the wider the spread.
- **Melee and blades:** it comes in from the flank or from behind, stops in reach, strikes and peels off (aside and up, back in a flip or low underneath), then makes a new pass. The first cuts of a combo come at uneven gaps, a reeling target is sometimes cleft at once, and the last kill of a group may get a flourish. A creeper is knocked away from you.
- **Combos and stagger:** for a second after you hit a mob, a Wingman's blows on it do x1.3, with a flash and a tone for you. Heavy blows, kicks and the dive slam stagger a mob (1 s, 0.75 s, 1.25 s; 0.75 s for the mobs round a slam): it can hardly move, its melee blows do nothing and a fusing creeper's fuse goes back. Bosses and mobs of 100 health or more are not staggered. During the hit-stop the target holds still too (not bosses or players). A squad dive-slams at most once in 3 s, warned by a bell.
- **Pressure:** idle hostile mobs within 8 blocks that see a Wingman turn on it (three at most per Wingman), and an idle mob a Wingman hits fights back. A heavy blow on a Wingman (at least 6, and at least a fifth of its maximum health) staggers it.
- **Calls for help:** under 30 % health a Wingman calls for help: you hear a warning, and your other Wingmen within 32 blocks drop their targets and go for its attacker for 5 s. Damage without an attacker (fire, a fall) under 3 hearts is not called.
- **Breaking off:** a Wingman breaks off by itself when its health is under 25 %, or when one more hit like the last would shoot it down. It flies back to you, and the mobs on it turn to the nearest squadmate that fights. With an enemy near you, it stays high above you. It repairs itself 2 s after the last hit: 1 health a second or more, 160 EU each, from the suit, the reserve or the Armory. It goes back in at 60 % health. It stays in the fight when you are under 40 % health yourself.
- **Intercepts:** a Wingman's intercepts are counted: 4, 6 with a Deflector, 8 with a Deflector Mk II; after 1 s without one they come back one per 1.5 s, and with none left it cannot shoot projectiles down. The intercepts left show under its bar.
- **Squad finisher:** when the squad's charge is full, the finisher first gathers for 0.6 s: a gold ring closes on the target's feet, every Wingman's blade or muzzle lights up and the sound rises. Then the Wingmen strike one after the other by role (the vanguard slams, the flanker stabs, the rest cut, guns fire), and the closing blow ends with a white cross and low thunder. The charge chimes at 50 % and 75 % and rings a chord when full, and the finisher strip on the squad panel turns gold (see [Squad command](../suit/wingman_command.md)).

## Moving with you

- **Following:** while you stand and look round, the formation stays where it is; it turns after your view has been more than 75° off for a second, or when you move, and then it swings round you instead of through your head. Its height follows your floor, not each jump. On foot, Wingmen keep your pace and run when they fall behind. They keep clear of your body and camera. When you teleport away or leave your Wingmen outside the simulation distance, they jump back behind you within a second, unless they hold a point, are piloted, rescuing or on another task. A stuck Wingman tries another way, backs off, then gives up its target; it jumps back to you only when you cannot see it, and comes out behind you with a flash and a thruster sound.
- **Water:** a Wingman that is only following, not fighting, does not drown, so it dives with you; in a fight it drowns unless it wears the hydrophobic coat. The ground form takes to the air in water.
- **Idle landing:** while you stand on the ground and nothing happens, your Wingmen first hover on guard for 5 seconds; then the front pair sets down next to you and switches its thrusters off, and the outer pair follows a moment later. At the post of a hold order a Wingman lands after 2 seconds. A target, an order, or you flying or gliding make it take off at once; when you walk on, the landed Wingmen crouch for a moment and lift one after another.
- **Ready and watching:** hovering at its place a Wingman holds itself ready, knees bent and arms forward, and every few seconds drifts a little and snaps back on a shoulder jet. Each watches its own sector outward from the formation (the front pair 30° off your heading, the outer pair 75°), sweeping its head; it turns at once to a hostile mob within 16 blocks, and now and then it looks back at you. In flight it dips into a start, flares back with its legs forward on a stop and settles, and banks into turns even at escort speed; the engine works harder as it speeds up, and a hard brake thumps.
- **Caves and rooms:** a Wingman finds its way: a target round a corner, up a shaft or in another tunnel is reached along a path, not by pressing against the rock; it does not fly or walk into lava or fire, nor off a drop its goal is not down at; with no whole way it flies as near as it can. Where floor to ceiling is at most 6 blocks, or in a room where its target stands on the floor, it sets down and goes on foot: it steps up one block, makes a thruster hop to anything higher, closes in on a far target with a thruster skate, and shoots standing on the floor. It flies again in the open, when its target is in the air, and when you run faster than it walks (about 6.6 blocks a second). The wheel's Mode page sets its stance (Auto stance, In the air, On foot).

## Looks and sound

- **Effects:** a scan laser and a hologram marker show its target, in the colour of its mode; the guns flash and a ring of light marks a boost. A Wingman flies electromagnetically: thin breathing rings under its soles while it hovers, electromagnetic pulses at its shoulders as it turns, a red light trail and an arc net at speed, and an electromagnetic hum. In a long fight your own Wingmen's lock markers and light trails brighten with the fight's heat. The aim laser shows for your own Wingmen only, in the last 40 % of a slower aim, and a target gets one marker. Client option wingman_fx.
- **Damage:** its sparks and smoke follow the worse of its lost health and its wear: sparks below 60 %, smoke and an unsteady flight below 30 %. With a shield it wears a faint cyan shell, which breaks into cyan shards with a glass crack.
- **Sound:** each Wingman has its own pitch, the body layer of a hit is a metal knock, and only one of the squad sounds it per 2 ticks; the launches of a salvo sound one after another. Only your own Wingman's slam or one within 6 blocks shakes the view (as the impact camera shake option sets), and so does the entangled volley.
- **Callouts:** kills of one Wingman merge into one line ("W1: 3 down") and urgent calls are not pushed off.
- **Animations:** a Wingman moves with its whole body, with or without GeckoLib. In the air it draws its legs up before a start, lies flat in a dash with the weapon behind it, throws its legs forward in a hard stop, and leans into a slide or a turn. The arms and legs follow the body with a small delay, then settle. On foot its steps agree with the distance (no sliding): it steps round as it turns, climbs a step with its own move, bends its knees when it lands and kneels after a hard landing. An aimed gun, crossbow or bow points at the target at all angles of the body. Out of a fight a gun is carried low in both hands, muzzle down, and a melee weapon is held by the hip. A landed guard stands still most of the time, now and then looks round or checks its suit, and never looks down with a hostile mob within 8 blocks.
- **SlashBlade blades:** the arm holds the blade still at the ready and plays each cut: a diagonal cut for a combo, a flat sweep for the dash, an overhead cut with both hands for a Slash Art. The combo inputs come every 8 ticks so that every cut plays out.

## Commanding the squad

Hold **X** for the command wheel. Its squad page has five slots: that one or there, back to me, the finisher, Send one more, Recall all. A paired Armory Remote, worn or carried, is enough for them. An Entanglement Relay on a quantum suit adds area suppression, the data link, the quantum recall and the suit actions (suit up, send the suit, remote pilot, Clean Slate); without it those slots are amber. See [Squad command](../suit/wingman_command.md).

## Server config

The common config's Wingmen section (Wingmen.combat for the fight numbers):

| Key | Default | What it sets |
|---|---|---|
| maxPerPlayer | 4 | Wingmen per player, 1 to 8, counting unloaded ones |
| upkeepEuPerSecond | 160 | upkeep of one Wingman |
| reserveMinutes | 10 | upkeep reserve charged at deployment (0 = none) |
| lowPowerSeconds | 5 | seconds without paid upkeep before it returns |
| scanRange | 24 | blocks round you in which a Wingman looks for targets by itself |
| leash | 28 | a target farther than this from you is dropped (not on an order; never below scanRange) |
| speedCostPercent | 100 | percent of the maneuver flight's speed cost paid for escort speed above cruise (0 = free) |
| emergencyRescue | on | catch a lethal fall, swap suits near death |
| groundForm | on | the automatic stance sets down in low places |
| pathNodesPerTick | 256 | path search cells per Wingman per tick (fewer saves server time) |
| combat.comboPercent | 130 | blow damage on a mob you hit in the last second |
| combat.backstabPercent | 125 | a flanker's blow in the back |
| combat.heavyShotPercent | 125 | rockets and plasma |
| combat.stagger | on | heavy blows stagger mobs under 100 health |
| combat.repairSeconds | 120 | repair after a shoot-down (0 = none) |
| combat.helpPercent | 30 | health under which a Wingman calls for help (0 = never) |
| combat.drawAggro | on | idle mobs near a Wingman attack it |
| combat.aggroCap | 3 | mobs drawn onto one Wingman (a vanguard: 2 more) |

The quantum section has the command settings: the hold and suppression radii, the quantum recall's cost and cooldown, and recallUnloadedWingmen (on: the quantum recall, Recall all and the logout recall also reach Wingmen in unloaded chunks).

## Recipe

<RecipesFor id="mio_icif:producer/block_armory" fallbackText="-" />
