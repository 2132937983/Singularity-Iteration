---
navigation:
  title: "Nano suit units"
  icon: mio_icif:armor/item_armor_nano_chestplate
  parent: suit/index.md
  position: 1
item_ids:
  - mio_icif:module/item_module_myofiber
  - mio_icif:module/item_module_thermoregulator
  - mio_icif:module/item_module_emp_emitter
  - mio_icif:module/item_module_optical_camo
  - mio_icif:module/item_module_kinetic_mesh
  - mio_icif:module/item_module_recon_cloud
  - mio_icif:module/item_module_jammer
  - mio_icif:module/item_module_thermal_camo
  - mio_icif:module/item_module_gecko_setae
  - mio_icif:module/item_module_shock_gel
  - mio_icif:module/item_module_heat_sink_fins
  - mio_icif:module/item_module_micro_capacitor
  - mio_icif:module/item_module_solar_skin
  - mio_icif:module/item_module_toxin_filter
  - mio_icif:module/item_module_self_repair
  - mio_icif:module/item_module_hydrophobic
  - mio_icif:module/item_module_kinetic_generator
  - mio_icif:module/item_nano_lattice_densifier
  - mio_icif:module/item_module_myofiber_mk2
  - mio_icif:module/item_module_thermoregulator_mk2
  - mio_icif:module/item_module_emp_emitter_mk2
  - mio_icif:module/item_module_optical_camo_mk2
  - mio_icif:module/item_module_kinetic_mesh_mk2
  - mio_icif:module/item_module_recon_cloud_mk2
  - mio_icif:module/item_module_jammer_mk2
  - mio_icif:module/item_module_thermal_camo_mk2
  - mio_icif:module/item_module_gecko_setae_mk2
  - mio_icif:module/item_module_shock_gel_mk2
  - mio_icif:module/item_module_heat_sink_fins_mk2
  - mio_icif:module/item_module_micro_capacitor_mk2
  - mio_icif:module/item_module_solar_skin_mk2
  - mio_icif:module/item_module_toxin_filter_mk2
  - mio_icif:module/item_module_self_repair_mk2
  - mio_icif:module/item_module_hydrophobic_mk2
  - mio_icif:module/item_module_kinetic_generator_mk2
  - mio_icif:module/item_living_nano_lining
  - mio_icif:armor/item_armor_nano_helmet
  - mio_icif:armor/item_armor_nano_chestplate
  - mio_icif:armor/item_armor_nano_leggings
  - mio_icif:armor/item_armor_nano_boots
---

# Nano suit units

The nano suit takes upgrade units. Its units are light: a fully loaded nano suit draws about 13 EU/t for its units (Mk.II units draw 20 % less), plus 40 EU/t while the reserve refills.
Its strong effects are bursts. A burst uses the nano reserve and adds heat.
Install units in the Armory's Modification Bay. An old Universal Suit Modification Station still works too.

## Nano core

- **Reserve** (0 to 100): bursts use it. It refills by 2 points per second while you wear a nano piece with units. Each point costs 400 EU from the suit, so refilling draws 40 EU/t. A working solar skin in open daylight makes it refill 25 % faster.
- **Heat** (cap 100): each burst adds heat. The suit sheds 4 heat per second. The thermoregulating membrane makes it shed twice as fast (Mk.II 2.5 times).
- **Heat-sink fins**: each fins unit adds 50 to the cap (Mk.II 75). Fins on the chestplate and the leggings add up. Mk.II fins also shed heat 25 % faster.
- **Overheat**: at the cap the suit overheats. Bursts lock until the heat falls below 40 % of the cap. Without fins you also move 20 % slower while you wear the suit.
- **Lattice points (LP)**: helmet 4, chestplate 6, leggings 4, boots 4. A <ItemLink id="mio_icif:module/item_nano_lattice_densifier" /> adds 2 LP, at most twice per piece.
- **Two copies**: a unit on two worn pieces works once, at the higher tier. Heat-sink fins are the exception: they add up.
- **No power**: units without a switch (hydrophobic coat, shock gel, heat-sink fins, micro-capacitor, kinetic generator, solar skin) work even when the suit is empty.

## Burst keys

Press **V** (primary) or **B** (secondary). The Singularity Management Panel assigns a burst unit to each key. "auto" picks: Kinetic Dash, Optical Camouflage, Kinetic Armor Mesh, EMP, Recon Cloud.
The Kinetic Armor Mesh and the Optical Camouflage cannot be on the two keys at the same time, and they never run together.

## Units

| Unit | Fits | LP | Power | Burst | Class |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:module/item_module_myofiber" /> | Leggings | 2 | 3 EU/t | Dash | Nano |
| <ItemLink id="mio_icif:module/item_module_thermoregulator" /> | Chestplate | 2 | 2 EU/t | - | Nano |
| <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | Chestplate | 3 | - | EMP | Nano |
| <ItemLink id="mio_icif:module/item_module_optical_camo" /> | Chestplate | 3 | - | Camo | Nano |
| <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | Chestplate | 2 | - | Mesh | Nano |
| <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | Helmet | 2 | - | Recon | Nano |
| <ItemLink id="mio_icif:module/item_module_jammer" /> | Helmet | 2 | 4 EU/t | - | Nano |
| <ItemLink id="mio_icif:module/item_module_thermal_camo" /> | Chestplate | 2 | 2 EU/t | - | Nano |
| <ItemLink id="mio_icif:module/item_module_gecko_setae" /> | Boots | 2 | 1 EU/t | - | Nano |
| <ItemLink id="mio_icif:module/item_module_shock_gel" /> | Boots | 1 | - | - | Nano |
| <ItemLink id="mio_icif:module/item_module_heat_sink_fins" /> | Chest / Legs | 1 | - | - | Nano |
| <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | Any | 1 | - | - | Nano |
| <ItemLink id="mio_icif:module/item_module_solar_skin" /> | Helmet / Chest | 1 | +6 EU/t | - | Nano |
| <ItemLink id="mio_icif:module/item_module_toxin_filter" /> | Helmet | 1 | 1 EU/t | - | Shared |
| <ItemLink id="mio_icif:module/item_module_self_repair" /> | Any | 1 | 2 000 EU per heal | - | Shared |
| <ItemLink id="mio_icif:module/item_module_hydrophobic" /> | Chest / Legs | 1 | - | - | Shared |
| <ItemLink id="mio_icif:module/item_module_kinetic_generator" /> | Leggings | 1 | +8 EU per block (sprint 16) | - | Shared |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | Chestplate | 1 | 6 EU/t | - | Shared |
| <ItemLink id="mio_icif:module/item_module_blast_warning" /> | Helmet / Chest | 1 | 2 EU/t | - | Shared |

## Bursts

| Burst | Reserve | Heat | Cooldown | Duration / reach | Mk.II |
|---|---|---|---|---|---|
| Kinetic Dash | 20 | 22 | 2 s | about 8 blocks | 10 blocks |
| EMP | 35 | 55 | 10 s | radius 6, stun 3 s | radius 8, stun 4.5 s |
| Optical Camouflage | 6 per second | 10 on start | 3 s after it ends | up to 15 s | 4.5 per second, up to 22.5 s |
| Nano Recon Cloud | 15 | 15 | 10 s | 24 blocks, 90° ahead, 10 s | 32 blocks all around, 15 s |
| Kinetic Armor Mesh | 25 | 30 | 15 s | 6 s, damage ×0.7 | 8 s, damage ×0.6 |

- Kinetic Dash: not while riding or gliding. On landing only the fall from before the dash counts.
- EMP: erases hostile projectiles in flight. It spares your own, your Wingmen's, your allies', other players' when PvP is off, fishing hooks and arrows stuck in the ground. It stuns mechanical and energy creatures (iron and snow golems, blazes, vexes, guardians, shulkers, breezes) and stops creeper fuses. It never stuns your Wingmen, pets, allies or golems built by players. Locks on you break for 3 s. With PvP on, other players (not team mates) lose their camouflage and their guidance for 3 s.
- Optical Camouflage: creatures farther than 2.5 blocks lose you and cannot pick you. It ends on a second press, when you attack or shoot, when a creature, a projectile or an explosion hurts you (falls and fire do not), on an EMP or an overheat. With PvP on, other players' smart guidance cannot lock you.
- Nano Recon Cloud: the creatures glow for you only. Other players only when the PvP switch allows.
- Kinetic Armor Mesh: cuts the damage after the armour, never below 5 % of the original. It ends when the unit or the chestplate comes off.

## What each unit does

Numbers are Mk.I, then Mk.II in brackets.

- **Nano Myofiber**: sprint +15 % (+22 %). Steps up one block when you do not sneak. Kinetic Dash. HF sync source, 1 level (2).
- **Thermoregulating Membrane**: no freezing. Fire damage ×0.5 (×0.3), lava ×0.7 (×0.5). Heat sheds ×2 (×2.5).
- **Toxin & Radiation Filter**: blocks poison and wither (Mk.II also hunger and nausea). Radiation damage ×0.4 (×0.15), and the same share of radiation effect ticks is skipped. A full nano suit with a working filter is fully protected from radiation.
- **Micro-Capacitor Lattice**: +250 000 EU (+400 000 EU) storage in its piece.
- **Gecko Setae**: sneak into a wall to climb at 0.2 blocks per tick (0.3). Mk.I slides down slowly when you stop; Mk.II clings. No slow-down on soul sand and honey, grip on ice. The nano boots walk on powder snow.
- **Shock Gel**: the fall protection of the nano boots costs 70 % less (85 %). A jump within 8 ticks after a landing from 2 blocks or more rebounds ×1.5 (×1.8).
- **Heat-Sink Fins**: heat cap +50 (+75) each; they add up. No overheat slow-down. Mk.II sheds heat 25 % faster.
- **Thermal Camouflage**: creatures notice you at 40 % of the distance while sneaking and 75 % while walking (25 % and 60 %). No effect on players.
- **Jammer**: hostile creatures farther than 12 blocks (8) lose track of you and cannot pick you. Bosses and a creature you hit in the last 5 s are not fooled. Guided weapons cannot lock you.
- **Self-Repair Coat**: after 5 s (4 s) without taking damage or attacking, it heals 0.5 health (1.0) every 2 s, 2 000 EU per heal. It can be switched off in the panel. Only one copy works.
- **Hydrophobic Coat**: no water drag, swimming +30 % (+50 %).
- **Kinetic Generator**: 8 EU per block walked, 16 sprinting (Mk.II double). It charges its own piece first, then the other worn electric armour.
- **Solar Skin**: 6 EU/t (12 EU/t) in open daylight; the reserve refills 25 % faster then.

## Self-repair

When the coat starts: a chime, the unit lamp lights softly and a mint cross shows left of your hearts. The first heal comes at once, then one every 2 s. Each heal sends a mint scan up the suit from the feet to the head (Mk.II: a second one down from the head) and flashes the healed heart; at full health a second chime. In first person the scan runs up your arm.

## How the quiet units show

- Thermoregulating membrane: when it cuts fire or lava damage, white steam with a touch of orange vents from both sides of the chest with a soft hiss (at most once a second); when it clears frost, a frost shell cracks off the body and ice chips and snowflakes fall with a crisp crack. While you carry heat a faint haze rises from the chest, and ×2 (Mk.II ×2.5) beside the heat gauge shows the faster shedding. Mk.II steam is whiter and thicker, and a pale blue cold ring opens at the chest.
- Heat-sink fins: the chestplate fins sit behind the shoulders, the leggings fins on the outside of the legs. They lie folded and open one by one above 40 % heat, folding again near 30 %, with a light metal click each way. Their edges warm from dark through orange to red, with a little haze while they work. Overheated, they open all the way, glow red and throw sparks behind you with a low hum, and you keep full speed. On the HUD a second mark on the heat gauge shows where the part begins that the fins add. Mk.II fins are longer, with a pale blue cold edge at the tips.
- Micro-capacitor lattice: the piece that holds it shows a fine gold hexagon lattice, as bright as the piece is charged; full, it breathes slowly; empty, it is dark. Charging, the gold fills the lattice from the bottom up; the moment it is full the lattice flashes, a gold ring opens and an amethyst chime sounds. A big drain at once sends a few gold arcs from the lattice to the core with a soft crackle. In the tooltip the energy bar shows the capacitor share in gold, with "of which micro-capacitor +250 000 EU" below; with a capacitor in the helmet, the visor energy bar of the detail view marks the same share in gold. Mk.II: a lattice twice as dense, white gold, with a higher chime.
- Thermal camouflage: while on, the suit seams slowly cool to a dim violet (Mk.II a deeper blue violet) and now and then a faint cold ripple runs up the body; sneaking, the seams dim further and a thin cold mist creeps along the ground at your feet. All of it is faint and does not make you easier for other players to see. Only you see the rest: with hostile creatures near, a faint violet dashed ring on the ground marks the distance at which they would now notice you, smaller when sneaking; a hostile in its normal range that has not noticed you shows a crossed-out eye; the moment one targets you, a red "!" flashes over it, the edge of your view and your seams flash dark red and a low bass note sounds.
- Jammer: tiny magenta static specks flicker on the top corners of the helmet (Mk.II brighter and more often). With hostile creatures near, you see a broken, faint magenta ring on the ground at the jam range, its gaps and jitter changing like a bad signal (only you see it). When a creature loses track of you, a cloud of magenta static and a "?" appear over it with a short electronic crackle, and you also see the red tracking line between you snap in the middle into static. Another player aiming at you with smart guidance sees static over you in the lock frame.
- Gecko Setae: climbing a wall leaves faint green hexagon prints where your hands and boots pressed, fading in 2 s, with a soft sticky step (Mk.II prints brighter). While you cling, a thin green line glows round your soles; a Mk.I sliding down leaves a faint scrape on the wall with a soft brushing sound, and a Mk.II catching the wall opens a small green ring on it with a crisp click. On ice, soul sand and honey each step flashes green specks under you, and a sudden stop opens a small green ring at your feet with a light click. On powder snow you leave shallow footprints that fade in 3 s and kick up a few snow grains. The climbing dust is thinner.
- Shock Gel: a landing from 2 blocks or more flashes your soles blue and runs a pale blue gel ripple over the ground (larger the higher you fell) with a few blue drops and a soft squelch. While the rebound window is open you see a blue ring at your feet shrink inward and your soles pulse; jump before it closes. A rebound also pulls a short pale blue trail up behind your feet. When the fall protection takes energy, a short row of cells over the reserve gauge shows the whole cost, lights the part the gel saved in blue and gives it in percent. Mk.II is a deeper blue with two ripples, a higher rebound sound and a longer trail.
- Nano Myofiber: thin mint fibers run down the front and back of the leggings. Sprinting, each stride sends a light wave down them from thigh to calf and short mint speed lines trail behind your calves. Stepping up a block flashes them from foot to hip with a small mint arc and a light thunk. In HF sync they shimmer fast (brighter per level), and when the sync starts or rises a level a light runs from your legs through your body and sword arm and bursts at your hand. While your reserve covers a dash they breathe faintly; below that they refill from the bottom as the reserve comes back (only you see this). Mk.II has one more fiber each side with a white core when lit, a faster wave, longer speed lines and a higher thunk.
- Solar Skin: in open daylight a fine gold photovoltaic grid lies over the pieces that carry it (helmet top and brow, chestplate shoulders and upper chest), and every few seconds a glint sweeps across it from the sun's side. Stepping into the sun the grid wakes from the top down with a quiet rising chime; stepping into shade it fades without a sound. It is brightest and white-gold at noon, dimmer and orange at dawn and dusk (the power made does not change). On the HUD "+N EU/s" stands in gold beside the reserve gauge. Mk.II has twice as many cells with deep blue faces, brighter and more frequent glints and a higher chime.
- Toxin filter: each time it stops a poison, wither, hunger, nausea or radiation, a pale green puff leaves the sides of the helmet with a hiss, and "Filtered: ..." comes up as a message at the top of the view (radiation at most once a second).
- Hydrophobic coat: in water a trail of silver air glints; out of the water the drops fly off at once with a shake.
- Kinetic generator: a small yellow spark at each footfall, brighter when sprinting, with a charge strip down the legs.
- Compute core (quantum): a few cyan points run up the spine, faster with the bandwidth load.
- Coherence capacitor (quantum): three coils on your legs light up with the coherence above 100; full, a ring at the knees and a hum; spending it, arcs leave the coils.

## Living Nano Lining

A <ItemLink id="mio_icif:module/item_living_nano_lining" /> on a quantum piece gives it 4 LP for nano units.
A burst fired from a lined quantum piece costs quantum coherence instead of reserve: 0.8 × the reserve cost, at least 8. It adds no heat.
The optical camouflage there drains 0.8 coherence per reserve point per second.

## Mk.II

Every unit made for the nano lattice has a Mk.II item. It is crafted from the Mk.I unit, three family materials and one of three price tiers:

- **Cheap** (solar skin, kinetic generator, hydrophobic coat, micro-capacitor, shock gel, heat-sink fins, toxin filter, self-repair): four Reinforced Iridium Plates and a Super Circuit.
- **Middle** (thermoregulator, gecko setae, thermal camouflage, jammer): four Compressed Super Iridium Plates and a Living Circuit.
- **Bursts** (myofiber, EMP, optical camouflage, recon cloud, armor mesh): four Degenerate Zero Matter and a Living Circuit.

Mk.I nano units no longer need Nano Superfluid Metal. The burst units take Reinforced Iridium Plates instead; the thermoregulator, jammer, thermal camouflage, gecko setae and micro-capacitor take Advanced Alloy Plates.
Mk.II is stronger (the item tooltip shows how) and draws 20 % less power. It takes the same lattice points.
To upgrade, put the piece in the Modification Bay and one Mk.II item in the unit slot. The Mk.I unit is replaced and comes back.

## HF sync

An active nanosaber in the main hand syncs with the Nano Myofiber and the Kinetic Armor Mesh weave. Each Mk.I source gives one level, each Mk.II source two, at most three.
Level 1: attack speed +12 %, armour penetration 15 %. Level 2: +15 %, 22 %. Level 3: +18 %, 30 %. The blade trembles harder at each level.

## Nano to quantum

When you craft a quantum piece from a nano piece, shared units move onto the quantum piece. Nano-only units and the lattice densifiers come back as items.

## Server settings

The common config section NanoSuit has a switch for each unit, PvP switches (all on by default) and the numbers.

<ItemLink id="mio_icif:producer/block_armory" />
<ItemLink id="mio_icif:producer/block_quantum_modification_station" />
