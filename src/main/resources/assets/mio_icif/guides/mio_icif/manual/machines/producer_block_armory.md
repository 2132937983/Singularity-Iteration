---
navigation:
  title: "Armory"
  icon: mio_icif:producer/block_armory
  parent: machines.md
  position: 9
item_ids:
  - mio_icif:producer/block_armory
  - mio_icif:normal/item_armory_remote
---

# Armory

<Row>
  <BlockImage id="mio_icif:producer/block_armory" scale="3" />
</Row>

## Function

The Armory stores six suits. Each suit has six pieces: helmet, chestplate, leggings, boots, main hand and off hand.
The Armory flies a stored suit to its owner on command, or sends it out as a Wingman that fights next to you.
The Armory repairs and charges the stored pieces with EU. Botania gear uses mana from the Armory mana tank.

## Technical data

<SiSpecs id="mio_icif:producer/block_armory" />

| Item | Value |
|---|---|
| Input voltage tier | HV (512 EU); one tier up for each transformer upgrade (EV 2,048, IV 8,192, LuV 32,768) |
| Energy storage | 1,000,000 EU; 1,000,000 EU more for each energy storage upgrade |
| Maintenance budget | 4 times the input in EU/t (HV 2,048) |
| Charging | each piece at its own charge rate (quantum 12,000 EU/t a piece) |
| Repair | 1 point a piece per tick, doubled by each overclocker upgrade (at most 8) |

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

## Call a suit

1. Hold **X** and scroll to the page Armory. This page opens first when you wear no suit and have no squad.
2. Choose a suit. The text in the middle shows its use, its pieces and the cost.
3. Hold Shift when you choose to send the other suits also. Each suit that can fly follows as a Wingman.
4. Choose "Send home" to send back what you wear.

- Each piece goes back to the suit that it came from.
- An item in your hand that is not from the Armory stays in your inventory.
- The chestplate starts with the scheme that you used with it last.
- The parts of a suit fly to you and close in order. Each new piece protects you from the moment of contact.
- You can move, fly and fight during this time. The option "Suit-up style" sets the speed.

On the left of the view, a small figure shows the pieces that come. The number is the time in seconds until the suit is closed.

## Upgrades and charging

The 3 upgrade slots are on the Opts page of the screen, with the input, the buffer and the repair speed beside them. Each transformer upgrade raises the input one tier (HV 512 → EV 2,048 → IV 8,192 → LuV 32,768 EU/t), each energy storage upgrade adds 1,000,000 EU of buffer, and each overclocker upgrade doubles the repair (1, 2, 4, 8 points a piece per tick).

Each piece charges at its own charge rate (quantum 12,000 EU/t a piece), and a tick spends at most 4 times the input, from the buffer first. An empty quantum suit (40 million EU) takes about 65 minutes without upgrades (the HV input is the limit) and about 1 minute with 3 transformer upgrades. The machine overclock slider does not show for the Armory.

## The table

The Armory is one whole block. When nobody is near, it is closed: a white case with a dark window in the front.

The six bars in the window are your six suits. A tall bar is a suit that is ready. A short bar is a suit that has little charge, is out as a Wingman, or is under repair. No bar: the place is empty. You can read them without power too.

Walk to it or look at it from near, and the roof opens. Small units come up and hold a small hologram of one suit, then of the next one. While the Armory repairs and charges, they turn round that suit. When you install a unit at the table, they put it into the chest of the hologram, and that suit stays for 5 s.

You can put an Armory into a wall or a floor. The roof needs a free block above it to open for the hologram.

For a summon the hologram goes away, the roof opens and the pieces fly out; a returning piece comes in the same way. A summon from far away or from another dimension opens a transfer gate in the sky for each piece: the piece leaves it with afterimages, and a piece that flies home to the sky goes into a gate. Client option armory_fx.

## The screen

The screen is the hangar as you see it from its pad: six bays in a row, each with its suit in full view. The phase heads at the sides of a bay move as they do in the hangar (see [Armory Hangar](producer_block_armory_hangar.md)). The six marks under a suit are its six pieces: light for a piece that is there, orange for a worn one, dark for a missing one.

- **Choose a suit:** click its bay, scroll over the bays, or press the left and right arrow keys. Double-click to rename it.
- **Put gear in:** click a bay with an item on the mouse to put the item into that suit. Shift-click gear in your inventory to fill the chosen suit first.
- **Charge and wear:** the bar under a piece is its charge, the thin orange line its wear.

The chosen suit has four buttons:

| Button | What it does |
|---|---|
| Wear | this suit flies to you and is put on; what you wore flies back |
| Deploy / Recall | sends the suit out as a Wingman; calls it back while it is out |
| Take in | the armour you wear and the weapons in your hands fly into this suit's free places, for half the price of wearing it |
| First | repairs and charges this suit before the others; press again to undo |

Hover a button and the line below shows its price in EU. A grey button tells you why when you hover it: not enough energy, still under repair, no more Wingmen allowed, and so on.

The right side has three pages:

- **View:** a large picture of the suit; drag to turn, scroll to zoom. Missing pieces are named at the top left. While the suit is out you see the health, energy, distance and flight time of the Wingman. Fill is at the bottom right.
- **Mods:** click a Nano or Quantum piece to see its installed units (× takes one out) and how full the bay is. Point at a unit below to compare: figures, couplings, and what would stow. Then press Install. "Vs." on the line of the core compares the cores that fit into this piece side by side. When something does not fit, the reason is written there.
- **Opts:** access (Locked, Deposit, Open), the 3 upgrade slots, the linked hangar and display pods, the owner, and Unbind (Shift-click).

**Fill** (off by default, only the owner can change it): 3 s after a Wingman of this Armory is shot down, the first suit with Fill on that is home and not under repair flies in, at the usual cost. If none can, you are told why.

## Equipment Console

Away from the Armory, use the Armory tab of the Equipment Console. It shows one card per suit: name, rank in gold, state (home n/6; out with mode and flight time; repair countdown), pieces and buttons. The buttons follow the state: at home "Fill / Wear / Deploy / Ally", out "Recall", and under repair "Deploy" is greyed. A Wingman's health and charge bars sit on its card. The "Worn" row at the top shows your armour and "Return"; the squad row has the Wingman count, the auto finisher and Recall all, and the manual settings change stance, role, hold fire and the temper of the squad. Empty suit slots and a missing projector fold into one line each. Hover a name for the stat card; the console also shows the suit under the mouse as a hologram beside its window, with a frame in the colour of the charge round each stored piece.

## Display pods and the hangar

- **Armor Showcase:** link a glass display pod within 16 blocks to a suit with the remote, and that suit launches from the iris on top of the pod (see [Armor Showcase](producer_block_armor_showcase.md)).
- **Armory Hangar:** an Armory can have one hangar within 16 blocks, linked with the remote. Every suit not in a display pod stands in the hangar, is repaired and charged 8 times faster and flies out of its own place; Wingmen leave from there and come back there. There is a full-size hangar you can walk into and a small one of 3 x 3 x 3 blocks (see [Armory Hangar](producer_block_armory_hangar.md)).

Each of the three has one job: the **Armory** stores and services the gear, the **hangar** makes the service faster and lets you see it, and a **display pod** shows one suit on its own. A suit is in one place only: when it is in a display pod, it is not in the hangar.

## Wingmen

A Wingman is a stored suit that flies and fights next to you as an empty suit of armor. It wears the real items of the suit (four armor pieces, main hand, off hand), so it has the armor value, the weapon damage and the enchantments of the suit.

- **Deploy:** press "Deploy" on a suit card in the console, or use Send one more on the command wheel. The suit needs at least one armor piece. The cost is the same as a summon.
- **What it does:** a Wingman decides by itself; there is no mode to set. In this order: it shoots down hostile projectiles that fly at you (those of hostile mobs, of mobs hunting you, of players of another team or of none; potions and ender pearls pass); badly hurt, it breaks off; it fights, first the mob you hit, then the mobs that go for you, then the nearest hostile mobs; it catches a squadmate that falls, and gives charge to one that runs dry; with nothing to do it follows you. When three or more mobs hunt you, the Wingmen draw them off. The squad panel says what each one does and why. Your hit calls the squad on a hostile mob only; a neutral creature is attacked when it fights you, or on an order.
- **Back to me:** the one thing to tell it. On the wheel, "Back to me" makes the Wingmen break off at once and stay by you; they still shoot down projectiles and fight only what goes for you or for them. They are free again when you hit a hostile mob (after 5 s), or when you choose "Act freely".
- **Recall:** "Recall" or "Recall all" in the console or on the wheel, or sneak and use an empty hand on your Wingman. A Wingman also goes home when you log off; when you switch to spectator mode it waits where it is for 30 s first. When you die, your Wingmen guard the place for up to 2 minutes (your dropped items too): they form up when you come back within 24 blocks, take your new orders, and fly home when the time is over.
- **Other dimensions (the Nether, the End):** when you go through a portal, the Wingmen following you come along and land beside you where there is room. A Wingman on a HOLD POINT order, one you pilot, and one on its way home stay in the old dimension and go home to the Armory; you are told how many stayed behind. A Wingman that drops into the void off the End's edge is removed at once and its gear goes back to the Armory.
- **Shot down:** a fatal hit shoots a Wingman down: it spins and falls smoking, and when it hits the ground (water, a wall, or after 4 s at most) it bursts and its gear goes back to the Armory (to your inventory if the Armory is gone, else it drops at the Wingman); nothing is lost. That suit is repaired for 2 minutes before it can fly as a Wingman again (you can still wear it); the console says "Repair 1:23" and the squad panel keeps a dark card with the time. A falling Wingman cannot be hurt, and you and your other Wingmen cannot hurt it. Another Wingman that can be there in time catches it before it hits the ground (see "Damage and rescue" below). Only the void and /kill remove it at once.
- **Wear:** a Wingman wears its gear as a player does: hits on it wear the armor, its melee hits and shots wear the weapon (1 each). Nothing breaks: when any piece is below 10 % durability, the Wingman returns to the Armory, which repairs it, and a suit below 10 % cannot deploy. Bows and crossbows use no arrows. Energy weapons use their own charge; out of charge, the Wingman fights in melee for 10 seconds before it tries to fire again, and you are told once which Wingman it is.
- **Clicks:** your clicks pass through your own Wingmen, so placing, digging and doors are not blocked. Sneak to click one.

## Sortie and return

- A player has at most 4 Wingmen (config Wingmen.maxPerPlayer, up to 8), counting the ones in unloaded chunks.
- A suit out as a Wingman shows "Out" in the console. Its positions are kept for the Wingman: "send home", pipes and storage buses put nothing there, and the pieces come back to their places.
- When the Armory is far away or in another dimension, the Wingman drops in where there is room above you (up to 18 blocks), else beside you; with no room at all it does not deploy and nothing is paid.
- When you are too far from the Armory to see it take off, or in another dimension, a Wingman needs 2 to 10 seconds to arrive, and the squad panel counts them down. Until then its gear is still in the Armory: take a piece out and it comes without that piece, break the Armory and the call is off.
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

The squad shares out the targets as one: first the mob you hit, then a creeper about to blow, the mobs that hit or hunt you (ranged attackers first), then the other hostile mobs near you. Each target gets as many Wingmen as it takes; the rest see to other threats. A Wingman keeps its target to the end unless something more urgent comes up. One it cannot catch, hurt or reach it leaves for a while, so that another can try.

The squad weighs its chances. With the upper hand all of them hunt. In an even fight one stays by you. Hard pressed, or when you are badly hurt, they close up round you. When they would lose, they only keep your way out clear and start no new fight. The top line of the squad panel says which it is.

It attacks only creatures that it, you or another of your Wingmen can see, and those that hunt you, hit you, were hit by you or are marked by you. One behind rock that it can neither reach nor see is no target; one in another tunnel, a long way round, only while it hunts you. Of a target out of sight it knows only the last place, less surely as time goes by; one Wingman looks there, and it is given up if it is not there.

## Roles

Wingmen take roles by themselves from their weapons and the squad order; the colour on the squad panel shows the role. Wingmen called back to you have none. You can set a role for one Wingman in the console's squad strip.

- **Suppressor:** every ranged Wingman. It shoots ranged mobs and mobs in a group first, and its hits slow for 2 s.
- **Vanguard:** the melee Wingman with the heaviest weapon (an axe before a sword). It goes at mobs head on from your side, prefers the tough ones and the ones coming for you, shoves mobs off you and draws up to 5 mobs.
- **Flanker:** the other melee Wingmen. They come in from behind, join the squad's fights, finish the wounded, and a blow in the back does x1.25.
- **Guard:** the one that stays by you, between you and what comes: it strikes what comes near, intercepts and shoves. How many stay depends on how the fight stands; with the upper hand none does while there are three or fewer.

## Damage and rescue

A hit for more than a twentieth of a Wingman's full health damages a part. Which one depends on where the hit came from and what it was. The squad panel names the worst part, and the stat card in the console lists them all.

| Part | What it does when it is damaged |
|---|---|
| Left and right thruster | Slower flight and slower stops, and it hangs to that side |
| Power core | Less thrust, and up to 60 % more charge for its flight |
| Sensors | It sees less far, down by up to 55 % |
| Weapon mounts | Wider shots and slower blows |
| Data link | The squad does not hear what it sees and gives it no jobs |

- **Repairs:** in the field a part is only patched (to 30 % wear). At home all of them are whole again in about a minute and a half. A badly damaged suit cannot fly for up to 50 seconds after it came home.
- **Catching a squadmate:** when one is shot down, the squad works out who can be there before the ground. That one takes hold of it, they slow down together, and it is towed to a place with fewer enemies and let go. Its core starts again after about 3 seconds, it flies home by itself, and its repair takes half as long. Too low, too far, everybody busy, or you without protection and under attack: then nobody comes, and it is shot down as above.
- **Sharing charge:** a Wingman with less than 45 seconds of flight left gets charge from one with more than 200. So does your suit under 8 % charge. The giver pays with the charge of its own suit and keeps at least 30 % of it.
- **Keeping watch:** under the open sky, after 8 seconds without an enemy and while you stay where you are, one of them circles 13 blocks out and looks outwards. They take turns of about 35 seconds.
- **It knows your suit:** in the totality of an Eclipse suit the squad leaves the space round you to you and goes for archers and for the outer ring; it starts to come back 3 seconds before the end. While you are decoherent, half of them stay close to you and do not chase, even when they win. Out of power, more of them stay than usual. Under optical camouflage they do not fire first and do not keep watch.

## Fighting

- **Ranged weapons:** the Wingman picks a firing position with a clear line of fire on the far side of the target, up high, never with you or a squadmate in the line; when only the head of the target shows, it aims at the head. A mob that comes too close makes it boost away with its thrusters. Before a shot it aims with a laser from the muzzle that brightens: 6 ticks for a crossbow or a gun, 8 for a bow, 10 for a trident, 12 for the rocket launcher and the plasma gun (whose hits do x1.25). The aim runs alongside the cooldown, so only the first shot of a fight comes later. The farther the target, the wider the spread.
- **Melee and blades:** it comes in from the flank or from behind, stops in reach, strikes and peels off (aside and up, back in a flip or low underneath), then makes a new pass. The first cuts of a combo come at uneven gaps, a reeling target is sometimes cleft at once, and the last kill of a group may get a flourish. A creeper is knocked away from you.
- **Combos and stagger:** for a second after you hit a mob, a Wingman's blows on it do x1.3, with a flash and a tone for you. Heavy blows, kicks and the dive slam stagger a mob (1 s, 0.75 s, 1.25 s; 0.75 s for the mobs round a slam): it can hardly move, its melee blows do nothing and a fusing creeper's fuse goes back. Bosses and mobs of 100 health or more are not staggered. During the hit-stop the target holds still too (not bosses or players). A squad dive-slams at most once in 3 s, warned by a bell.
- **Pressure:** idle hostile mobs within 8 blocks that see a Wingman turn on it (three at most per Wingman), and an idle mob a Wingman hits fights back. A heavy blow on a Wingman (at least 6, and at least a fifth of its maximum health) staggers it.
- **Calls for help:** under 30 % health a Wingman calls for help: you hear a warning, and your other Wingmen within 32 blocks drop their targets and go for its attacker for 5 s. Damage without an attacker (fire, a fall) under 3 hearts is not called.
- **Breaking off:** a Wingman breaks off by itself when its health is under 25 %, or when one more hit like the last would shoot it down. It flies back to you, and the mobs on it turn to the nearest squadmate that fights. With an enemy near you, it stays high above you. It repairs itself 2 s after the last hit: 1 health a second or more, 160 EU each, from the suit, the reserve or the Armory. It goes back in at 60 % health. It stays in the fight when you are under 40 % health yourself.
- **Dodging:** when a shot is about to hit it and nobody can stop it, a Wingman kicks aside to where there is room, and away from a creeper about to blow. It cannot while its thrusters cool down.
- **Intercepts:** the squad gives each projectile at you to the Wingman best placed for it, so no two go for the same one. A Wingman's intercepts are counted: 4, 6 with a Deflector, 8 with a Deflector Mk II; after 1 s without one they come back one per 1.5 s, and with none left it cannot shoot projectiles down. The intercepts left show under its bar.
- **Squad finisher:** when the squad's charge is full, the finisher first gathers for 0.6 s: a gold ring closes on the target's feet, every Wingman's blade or muzzle lights up and the sound rises. Then the Wingmen strike one after the other by role (the vanguard slams, the flanker stabs, the rest cut, guns fire), and the closing blow ends with a white cross and low thunder. The charge chimes at 50 % and 75 % and rings a chord when full, and the finisher strip on the squad panel turns gold (see [Squad command](../suit/wingman_command.md)).

## Moving with you

- **Formation:** each of one to six Wingmen has a place of its own, and the nearest takes the nearest. When you sprint through the air they line up in your wake; in a narrow passage they come one after another along the way you took, and spread again outside. In flight the squad is one body with weight: in a hard turn it swings round on the outside instead of each one cutting across, it closes up when walls come near on the sides, and it opens in the open.
- **Following:** while you stand and look round, the formation stays where it is; it turns after your view has been more than 75° off for a second, or when you move, and then it swings round you instead of through your head. Its height follows your floor, not each jump. On foot, Wingmen keep your pace and run when they fall behind. They keep clear of your body and camera. When you teleport away or leave your Wingmen outside the simulation distance, they jump back behind you within a second, unless they hold a point, are piloted, rescuing or on another task. A stuck Wingman tries another way, backs off, then gives up its target; it jumps back to you only when you cannot see it, and comes out behind you with a flash and a thruster sound.
- **Water:** a Wingman that is only following, not fighting, does not drown, so it dives with you; in a fight it drowns unless it wears the hydrophobic coat. The ground form takes to the air in water.
- **Idle landing:** while you stand on the ground and nothing happens, your Wingmen first hover on guard for 5 seconds; then the front pair sets down next to you and switches its thrusters off, and the outer pair follows a moment later. At the post of a hold order a Wingman lands after 2 seconds. A target, an order, or you flying or gliding make it take off at once; when you walk on, the landed Wingmen crouch for a moment and lift one after another.
- **Ready and watching:** hovering at its place a Wingman holds itself ready, knees bent and arms forward, and every few seconds drifts a little and snaps back on a shoulder jet. Each watches its own sector outward from the formation (the front pair 30° off your heading, the outer pair 75°), sweeping its head; it turns at once to a hostile mob within 16 blocks, and now and then it looks back at you. In flight it dips into a start, flares back with its legs forward on a stop and settles, and banks into turns even at escort speed; the engine works harder as it speeds up, and a hard brake thumps.
- **Caves and rooms:** a Wingman finds its way: a target round a corner, up a shaft or in another tunnel is reached along a path, not by pressing against the rock; it does not fly or walk into lava or fire, nor off a drop its goal is not down at; with no whole way it flies as near as it can. Where floor to ceiling is at most 6 blocks, or in a room where its target stands on the floor, it sets down and goes on foot: it steps up one block, makes a thruster hop to anything higher, closes in on a far target with a thruster skate, and shoots standing on the floor. It flies again in the open, when its target is in the air, and when you run faster than it walks (about 6.6 blocks a second). The squad strip of the console sets its stance (Auto stance, In the air, On foot).

## Looks and sound

- **Effects:** a scan laser and a hologram marker show its target, in the colour of its mode; the guns flash and a ring of light marks a boost. A Wingman flies electromagnetically: thin breathing rings under its soles while it hovers, electromagnetic pulses at its shoulders as it turns, a red light trail and an arc net at speed, and an electromagnetic hum. In a long fight your own Wingmen's lock markers and light trails brighten with the fight's heat. The aim laser shows for your own Wingmen only, in the last 40 % of a slower aim, and a target gets one marker. Client option wingman_fx.
- **Damage:** a damaged thruster cuts out and sparks and the body hangs to that side; a damaged core steams, damaged sensors make the visor flicker, damaged mounts make the arms shake, and with a damaged data link the light lines break up. A tow and a gift of charge show as a line between the two. Its sparks and smoke follow the worse of its lost health and its wear: sparks below 60 %, smoke and an unsteady flight below 30 %. With a shield it wears a faint cyan shell, which bursts into cyan shards when it breaks.
- **Sound:** each Wingman has its own pitch, the body layer of a hit is a metal knock, and only one of the squad sounds it per 2 ticks; the launches of a salvo sound one after another. The drive follows the thrust, and a damaged one sounds uneven. The client options wingman_engine_volume and wingman_callout_volume set the drives and the radio. With wingman_radio_voices, recorded English voices say the most important lines (see [Sound](../sound.md)). Only your own Wingman's slam or one within 6 blocks shakes the view (as the impact camera shake option sets), and so does the entangled volley.
- **Callouts:** kills of one Wingman merge into one line ("W1: 3 down") and urgent calls are not pushed off.
- **Animations:** a Wingman moves with its whole body, with or without GeckoLib. Its core shows in the way it flies: a propulsion core leans deep, brakes hard and rolls into a side dodge, a gravity core stays level and hangs loose, a solar core glides with open arms. The head turns to the threat, or into the turn, before the body does. In the air it draws its legs up before a start, lies flat in a dash with the weapon behind it, throws its legs forward in a hard stop, and leans into a slide or a turn. The arms and legs follow the body with a small delay, then settle. On foot its steps agree with the distance (no sliding): it steps round as it turns, climbs a step with its own move, bends its knees when it lands and kneels after a hard landing. An aimed gun, crossbow or bow points at the target at all angles of the body. Out of a fight a gun is carried low in both hands, muzzle down, and a melee weapon is held by the hip. A landed guard stands still most of the time, now and then looks round or checks its suit, and never looks down with a hostile mob within 8 blocks.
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
