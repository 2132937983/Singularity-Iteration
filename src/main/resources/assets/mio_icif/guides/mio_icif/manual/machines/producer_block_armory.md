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
The Armory flies a stored suit to its owner on command.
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
5. Wear the remote in a charm or belt accessory slot. A paired remote is also a basic command link: without an Entanglement Relay the command wheel still gives HOLD POINT, FOCUS, Fall back, Cease fire, roles and deployment (since 0.1.11.310, see Quantum command).
6. Open the Armory section of the Equipment Console and click "Wear" on a suit card.

## Notes

- The Armory needs stored EU before it accepts an owner. Only the owner can open, use or break a bound Armory.
- The Armory accepts equipment from every mod: the armour positions take armour for that body slot, and the hands take any item that is not body armour. A modpack can keep items out with the item tag `mio_icif:armory_blacklist` (empty by default).
- Each summon costs EU. The cost increases with the distance and with a change of dimension.
- Since 0.1.10.32 the Armory is a gantry: an iris hatch on top twists open before a piece launches and as a returning piece comes in; small holograms of the stored suits circle above it (within 8 blocks); while it repairs and charges a ring with running arcs lies on the floor and a scan ring moves along its sides (amber or violet blinking: waiting for power or mana). A summon from far away or from another dimension opens a transfer gate in the sky for each piece: the piece leaves it with afterimages, and a piece that flies home to the sky goes into a gate. The console shows the suit under the mouse as a hologram beside its window, and a frame in the colour of the charge round each stored suit piece. Client option armory_fx.
- Since 0.1.11.290 the Armory is a one-block holo table (the upper half from an old save is removed when it loads; the stored suits are kept): a small hologram of one stored suit stands on the iris, turns once in 10 s, then the next suit comes up; six lights on the front rim stand for the six suits (cyan stored, amber out as a Wingman, green being serviced, dark empty), the light of the shown suit is larger; the front screen has a row per suit with its status and how many pieces are stored. While it repairs and charges, two arms on the back reach over the hologram with sparks and a scan ring moves up and down it; when a unit is installed at the table the arms put it into the chest of that suit's hologram, the chest flashes, and that suit stays on the table for 5 s. For a summon the hologram steps aside and the pieces fly out of the iris.
- Since 0.1.11.291 the Armory has 3 upgrade slots, on the Settings page of the side panel at the right of its screen, with the input, buffer and repair speed below them: each transformer upgrade raises the input one tier (HV 512 → EV 2,048 → IV 8,192 → LuV 32,768 EU/t), each energy storage upgrade adds 1,000,000 EU of buffer, each overclocker upgrade doubles the repair (1, 2, 4, 8 points a piece per tick). Each piece charges at its own charge rate (quantum 12,000 EU/t a piece; before, every piece took 256 EU/t), and a tick spends at most 4 times the input, from the buffer first. An empty quantum suit (40 million EU): about 65 minutes without upgrades (the HV input is the limit), about 1 minute with 3 transformer upgrades. The machine overclock slider does not show for the Armory.
- Since 0.1.11.314 the Armory screen is one vanilla frame: the six suit rows on the left (click a name to select the suit, double-click to rename it; the "n/6" under it counts the slots). The energy and the maintenance state are written under the energy bar; without a grid the reason stands in the title row. The side panel on the right has three pages: **View** (the selected suit as a hologram; drag to turn, scroll to zoom), **Mods** (click a Nano or Quantum piece: its lattice or units, the installed modules with × to take one out; put a module in the slot below and press Install) and **Opts** (three access buttons: Locked, Deposit, Open; the 3 upgrade slots and their read-out; the owner; Unbind needs Shift-click).
- Since 0.1.11.315 the console's Armory tab shows one card per suit: name, rank in gold, state (home n/6; out with mode and flight time; repair countdown), pieces and buttons. The buttons follow the state: at home "Fill / Wear / Deploy / Ally", out "Recall", and under repair "Deploy" is greyed. The old Wear / Wingman / Companion switch and the separate Wingman list are gone; a Wingman's health and charge bars sit on its card. The "Worn" row at the top shows your armour and "Return"; the squad row has the Wingman count, the mode (also used for the next deploy), the auto finisher and Recall all; empty suit slots and a missing projector fold into one line each. Hover a name for the stat card.
- Since 0.1.11.292 the Armor Showcase is a glass display pod: link a pod within 16 blocks to a suit with the remote and that suit launches from the iris on top of the pod (see the Armor Showcase).
- Since 0.1.11.293 an Armory can have one hangar within 16 blocks (a 3 x 3 x 3 multiblock with six racks round a launch pad, linked with the remote): every suit not in a display pod hangs on its rack, is repaired and charged 8 times faster, and launches from its rack; Wingmen take off from and land on the pad (see the Armory Hangar).
- Since 0.1.11.311, each suit at home on the console's Armory tab has a "Fill" button on its card (off by default, cyan when on): 3 s after a Wingman of this Armory is shot down, the first suit with it on that is home and not under repair flies in, at the usual cost. Only the owner can change it.

## Wingmen

A Wingman is a stored suit that flies and fights next to you as an empty suit of armor. It wears the real items of the suit (four armor pieces, main hand, off hand), so it has the armor value, the weapon damage and the enchantments of the suit.

- **Deploy:** press "Deploy" on a suit card in the Armory page of the console. The suit needs at least one armor piece. The cost is the same as a summon.
- **Modes:** Offensive (attacks what you attack, else the nearest hostile mob near you), Dispersal (each holds a sector of a wide ring around you and draws the mobs that hunt you), Escort (stays close and destroys hostile projectiles that fly at you: those of hostile mobs, of mobs hunting you, of players of another team or of none; potions and ender pearls pass). The mode button of the console sets every Wingman. Your hit calls the squad on a hostile mob only; a neutral creature is attacked when it fights you, or on a focus order. (The Fulton mode was removed in 0.1.11.43; a Wingman saved in it flies as Escort.)
- **Recall:** "Recall" or "Recall all" in the console, or crouch and use an empty hand on your Wingman. A Wingman also goes home when you log off or become a spectator. When you die, your Wingmen guard the place for up to 2 minutes (your dropped items too): they form up when you come back within 24 blocks, take your new orders, and fly home when the time is over.
- **Other dimensions (the Nether, the End):** when you go through a portal, the Wingmen following you come along and land beside you where there is room; there is no need to go back and deploy again. A Wingman on a HOLD POINT order, one you pilot, and one on its way home stay in the old dimension and go home to the Armory. So in the Nether or the End, simply take your squad through the portal with you; a Wingman that drops into the void off the End's edge is removed at once and its gear goes back to the Armory.
- **Shot down (since 0.1.11.304):** a fatal hit shoots a Wingman down: it spins and falls smoking, and when it hits the ground (water, a wall, or after 4 s at most) it bursts and its gear goes back to the Armory (to your inventory if the Armory is gone, else it drops at the Wingman); nothing is lost. That suit is repaired for 2 minutes before it can fly as a Wingman again (you can still wear it); meanwhile its status light on the Armory and its hangar rack breathe green, the rack shows the time left and the console says "Repair 1:23". A falling Wingman cannot be hurt. Only the void and /kill remove it at once. You and your other Wingmen cannot hurt it.
- **Wear:** a Wingman wears its gear as a player does: hits on it wear the armor, its melee hits and shots wear the weapon (1 each). Nothing breaks: when any piece is below 10 % durability, the Wingman returns to the Armory, which repairs it, and a suit below 10 % cannot deploy. Bows and crossbows use no arrows. Energy weapons use their own charge; out of charge, the Wingman fights in melee for 10 seconds before it tries to fire again, and you are told once.

## Sortie and return

- A player has at most 4 Wingmen (config Wingmen.maxPerPlayer), counting the ones in unloaded chunks.
- A suit out as a Wingman shows "Out" in the console. Its positions are kept for the Wingman: "send home", pipes and storage buses put nothing there, and the pieces come back to their places.
- When the Armory is far away or in another dimension, the Wingman drops in where there is room above you (up to 18 blocks), else beside you; with no room at all it does not deploy and nothing is paid.
- "Recall all" in the console also reaches the Wingmen in unloaded chunks: their chunk loads for a moment and the suit goes straight home. The same happens when you log off.
- Upkeep is 160 EU per second by default (config Wingmen.upkeepEuPerSecond). At deployment the Armory charges the Wingman with an upkeep reserve of 10 minutes (96,000 EU, config Wingmen.reserveMinutes; less when the Armory has less). The electric pieces of the suit pay first, then the reserve, then the Armory (only while it is loaded), so a Wingman in plain armor flies about 10 minutes away from your base. The rest of the reserve goes back to the Armory when the Wingman returns. After 5 seconds without upkeep the Wingman returns (config Wingmen.lowPowerSeconds).
- The flight time left (what the suit charge and the reserve pay for) shows in the suit card of the console, in the squad HUD and in Jade; it turns red under one minute, and "Armory" means the Armory is paying.

## Wingman safety

- Mob capture tools (soul vials, the mob imprisonment tool, containment jars, capture balls) cannot take a Wingman: an item used on a Wingman does nothing, and the Wingman is in the capture blacklist tags of these mods and in c:capturing_not_supported.
- Each deployment has a sortie token. A copy of a Wingman whose suit already went home (for example from a capture tool of an older version) is removed when it appears, without items. The owner gets a chat message.
- If the tick of a Wingman or of an effect that it made (a slash of SlashBlade, for example) fails, the suit goes home and the Wingman leaves instead of a crash. The server log has the details.
- A Wingman has all player attributes (reach, sweeping, luck and others), so weapons of other mods work in its hands.

## Wingman tactics

- **Targets:** first the mob you hit (since 0.1.11.303 every ranged Wingman fires on it, at most two melee Wingmen take turns on it and the rest take the threats round it), then a creeper near you (more urgent when it fuses), the mob that hit you, mobs that hunt you (ranged attackers first), then the nearest hostile mobs. Wingmen spread over different targets unless you call one.
- **Ranged weapons:** the Wingman picks a firing position with a clear line of fire on the far side of the target, up high, never with you in the line. A mob that comes too close makes it boost away with its thrusters. Before a shot it aims, a laser from the muzzle that brightens: 6 ticks for a crossbow or a gun, 8 for a bow, 10 for a trident, 12 for the rocket launcher and the plasma gun (whose hits do x1.25). The aim runs alongside the cooldown, so only the first shot of a fight comes later. The farther the target, the wider the spread.
- **Combos and stagger (since 0.1.11.303):** for a second after you hit a mob, a Wingman's blows on it do x1.3, with a flash and a tone for you. Heavy blows, kicks and the dive slam stagger a mob (1 s, 0.75 s, 1.25 s; 0.75 s for the mobs round a slam): it can hardly move, its melee blows do nothing and a fusing creeper's fuse goes back. Bosses and mobs of 100 health or more are not staggered.
- **Pressure (since 0.1.11.304):** idle hostile mobs within 8 blocks that see a Wingman turn on it (three at most per Wingman), and an idle mob a Wingman hits fights back. Under 30% health a Wingman calls for help: you hear a warning, and your other Wingmen within 32 blocks drop their targets and go for its attacker for 5 s. An escort's intercepts are counted: 4, 6 with a Deflector, 8 with a Deflector Mk II; after 1 s without one they come back one per 1.5 s, and with none left it cannot shoot projectiles down. On the squad panel a hit flashes the card red and the lost health shows white before it drains; under 30% the card's edge pulses red; the intercepts left of an escort and of the Guard show under its bar. A Wingman shot down keeps a dark card on the squad panel with "REPAIR 1:42" until the repair ends or the suit flies again. A slam landing near you and the entangled volley shake the camera a little (as the impact camera shake option sets).
- **Roles (since 0.1.11.305):** Wingmen in Offensive mode take roles by themselves from their weapons and the squad order; the squad panel shows the role where it said "Formation". Every ranged Wingman is a **Suppressor**: it shoots ranged mobs and mobs in a group first, and its hits slow for 2 s. The melee Wingman with the heaviest weapon (an axe before a sword) is the **Vanguard**: it goes at mobs head on from your side, prefers the tough ones and the ones coming for you, shoves mobs off you and draws up to 5 mobs. The other melee Wingmen are **Flankers**: they come in from behind, join the squad's fights, finish the wounded, and a blow in the back does x1.25. With four or more attacking Wingmen the last melee one stays as the **Guard**: it keeps by you as an escort does (mobs coming for you, intercepts, shoves) and does not take your calls. The roles are given out again every second; Wingmen in other modes have none.
- **Melee and blades:** it comes in from the flank or from behind, strikes and boosts away, then makes a new pass. A creeper is knocked away from you.
- **Effects:** a scan laser and a hologram marker show its target, in the colour of its mode; the guns flash and a ring of light marks a boost; since 0.1.11.129 a Wingman flies electromagnetically too: thin breathing rings under its soles while it hovers, electromagnetic pulses at its shoulders as it turns, a red light trail and an arc net at speed, and an electromagnetic hum. Client option wingman_fx.
- **Idle landing:** with no target for 2 seconds while you stand on the ground, a Wingman sets down on the ground next to you and switches its thrusters off. It also lands at the post of a hold order. A target, an order, or you walking away, flying or gliding make it take off at once.
- **Caves and rooms (since 0.1.11.220):** a Wingman finds its way: a target round a corner, up a shaft or in another tunnel is reached along a path, not by pressing against the rock, and it no longer climbs to the ceiling. Where floor to ceiling is at most 6 blocks, or in a room where its target stands on the floor, it sets down and goes on foot: it steps up one block, makes a thruster hop to anything higher, closes in on a far target with a thruster skate, and shoots standing on the floor. It flies again in the open, when you fly off fast or when its target is in the air. The command wheel's Mode page (Mode ▸ on the Squad page) sets its stance (Auto stance, In the air, On foot); the config can turn the automatic ground form off.
- **Pathing (since 0.1.11.316):** a Wingman no longer flies or walks into lava or fire, nor off a drop its goal is not down at; in melee it stops in reach instead of flying through the mob; in a fight it keeps clear of your body and camera; two on one target come from both sides; with no whole way it flies as near as it can; a shot needs a clear line (only the head showing: it aims at the head; a squadmate in the line: it moves); a stuck Wingman that jumps back comes out behind you with a flash and a thruster sound.
- **Sound and rhythm (since 0.1.11.317):** a squad dive-slams at most once in 3 s, and the slam warning is a bell; only your own Wingman's slam or one within 6 blocks shakes the view. Each Wingman has its own pitch, the body layer of a hit is the drone's metal knock, and only one of the squad sounds it per 2 ticks. The first two cuts of a combo come at uneven gaps, a reeling target is sometimes cleft at once, a Wingman peels off aside and up, back in a flip or low underneath, and the last kill of a group may get a flourish. During the hit-stop the target holds still too (not bosses or players). Kills of one Wingman merge into one line ("W1: 3 down") and urgent calls are not pushed off; damage without an attacker (fire, a fall) under 3 hearts is not called. The aim laser shows for your own Wingmen only, in the last 40 % of a slower aim, and a target gets one marker; the hover bob is out of step; the launches of a salvo sound one after another.
- **Big moments (since 0.1.11.318):** a squad finisher now gathers for 0.6 s first: a gold ring closes on the target's feet, every Wingman's blade or muzzle lights up and the sound rises; then the Wingmen strike one after the other by role (the vanguard slams, the flanker stabs, the rest cut, guns fire), and the closing blow ends with a white cross and low thunder, for the same total damage as before. A Wingman's sparks and smoke follow the worse of its lost health and its wear: sparks below 60 %, smoke and an unsteady flight below 30 %. With a shield it wears a faint cyan shell, which breaks into cyan shards with a glass crack; at 15 s of flight time left it sags once and comes to, and its thrusters flicker; a heavy blow (at least 6, and at least a fifth of its maximum health) staggers it. In a long fight your own Wingmen's lock markers and light trails brighten with the fight's heat; the finisher charge chimes at 50 % and 75 % and rings a chord when full, and the finisher strip on the squad panel turns gold.
- **Travel (since 0.1.11.319):** when you teleport away or leave your Wingmen outside the simulation distance, they jump back behind you within a second (they used to freeze where they were), unless they are on a hold, piloted, rescuing or on another task. A Wingman that is only following, not fighting, does not drown, so it dives with you; in a fight it still drowns unless it wears the hydrophobic coat, and the ground form takes to the air in water. When you turn round standing, the formation swings round you instead of through your head, and out of a fight they keep clear of your body too. Your clicks pass through your own Wingmen (placing, digging and doors are no longer blocked); sneak to click one, to interact or to send it home with an empty hand. When you run faster than a Wingman walks (about 6.6 blocks a second), it takes to the air sooner. When you switch to spectator mode, your Wingmen wait where they are for 30 s before they go home.
- **Robustness (since 0.1.11.320):** a sortie's kills, a retreat and a Clean Slate climb survive a chunk unload or a restart, and after a restart the squad panel's shot-down cards come back from the Armory's repairs. The wheel's Recall all also brings home Wingmen in unloaded chunks, like the console's.
- **Choosing targets:** it attacks only creatures that it, you or another of your Wingmen can see, and those that hunt you, hit you, were hit by you or are marked by you. One behind rock that it can neither reach nor see is no target; one in another tunnel, a long way round, only while it hunts you. A target out of sight is searched for where it was last seen, and given up if it is not there. A stuck Wingman tries another way, backs off, then gives up its target; it jumps back to you only when you cannot see it.
- **Animations:** with GeckoLib installed, standing, looking round, landing, hits, walking, running, the thruster skate, jumps and thruster hops are keyframe animations; in a fight the legs follow the keyframes and the arms keep their weapon poses. Without GeckoLib the poses stay as before.
- **SlashBlade blades:** the arm holds the blade still at the ready and plays each cut: a diagonal cut for a combo, a flat sweep for the dash, an overhead cut with both hands for a Slash Art. The combo inputs come every 8 ticks so that every cut plays out.

- **Combat numbers (since 0.1.11.308):** the combo, backstab and heavy shot damage, stagger on or off, the repair time after a shoot-down, the health of the call for help, and drawing mobs (on or off, how many) are set in the common config, Wingmen.combat.

With an Entanglement Relay on a quantum suit you can also give your Wingmen orders (hold point, suppress, focus, form up; hold on the holo table) from the command wheel, and use the suit actions: suit up, eject, remote pilot and more (see Quantum command).

## Recipe

<RecipesFor id="mio_icif:producer/block_armory" fallbackText="-" />
