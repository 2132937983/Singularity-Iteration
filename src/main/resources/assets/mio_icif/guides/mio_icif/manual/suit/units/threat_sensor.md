---
navigation:
  title: "Threat Sensor"
  icon: mio_icif:module/item_module_threat_sensor
  parent: suit/index.md
  position: 25
item_ids:
  - mio_icif:module/item_module_threat_sensor
  - mio_icif:module/item_module_blast_warning
---

# Threat Sensor

<ItemImage id="mio_icif:module/item_module_threat_sensor" scale="3" />

## Function

Yellow when a creature looks at you, red when it hunts you.
Counts down to incoming arrows, fireballs, lit TNT and swelling creepers, and shows which way to step aside.

## Data

| Item | Value |
|---|---|
| Fits | Helmet / Chestplate |
| Suit | Nano and quantum |
| Bay | 1 |
| Discipline | Insight |
| Power | 6 EU/t |
| Works | with hostile creatures or explosives near you |
| Display | Needs a nano or quantum helmet |

| Figure | Mk.I | Resonance |
|---|---|---|
| Creatures | 32 blocks | 40 blocks |
| Blasts | 28 blocks | 36 blocks |

## Couplings

- **Threat Sight**  (Biometric Scanner (ESP)): Creatures that hunt you glow red through walls, with a ring that counts down to their attack.
- **Blast Forecast**  (Behavior Predictor): A coming blast shows its radius as a sphere, and an arrow points the way out.
- **Ambush**  (Optical Camouflage): The first blow out of the camouflage does 40 % more damage to a creature that is not after you.

## Detected explosives

| Explosive | Radius | Timer |
|---|---|---|
| Primed TNT, also of other mods | 4 | fuse |
| TNT minecart, swelling creeper | 4 / 3 (charged 6) | fuse / swell |
| Industrial TNT (ITNT) | 8 | fuse |
| Nuke | 40 | fuse (30 s) |
| Dynamite, sticky dynamite | 3 / 2 | fuse, "--" for a remote charge |
| Rocket, ghast fireball, wither skull, dragon fireball | 5 / 2 / 2 / 3 | time to impact |

A dashed circle on the ground shows the radius. A front runs out from the explosive and reaches the circle at the blast.
A data pack can add an explosive with the data map or the entity type tag mio_icif:blast_warning.

## Incoming shots

- The sensor follows the arrows, tridents, thrown items and fireballs of others for the next 2 s of their flight.
- A shot that passes near you is orange, with the seconds to its nearest point. A shot that hits you is red.
- An arrow beside the aim point shows the way to step aside.

## Older units

This unit has all functions of <ItemLink id="mio_icif:module/item_module_blast_warning" />.
An old item still installs, as this unit. You can also craft it alone into the new item.

## Recipe

<RecipesFor id="mio_icif:module/item_module_threat_sensor" fallbackText="-" />
