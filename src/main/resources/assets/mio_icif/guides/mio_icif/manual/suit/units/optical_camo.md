---
navigation:
  title: "Optical Camouflage"
  icon: mio_icif:module/item_module_optical_camo
  parent: suit/index.md
  position: 32
item_ids:
  - mio_icif:module/item_module_optical_camo
  - mio_icif:module/item_module_optical_camo_mk2
  - mio_icif:module/item_module_thermal_camo
  - mio_icif:module/item_module_thermal_camo_mk2
---

# Optical Camouflage

<ItemImage id="mio_icif:module/item_module_optical_camo" scale="3" />

## Function

Always: the coat cools to the air around it, creatures notice you later.
Its action bends light around you: creatures beyond 2.5 blocks lose sight of you while the heat allows.
An attack, a hit, an EMP or an overheat ends it.

## Data

| Item | Value |
|---|---|
| Fits | Chestplate |
| Suit | Nano, quantum with a Living Nano Lining |
| Bay | 2 |
| Discipline | Veil |
| Power | 2 EU/t |
| Works | with hostile creatures or explosives near you |

| Figure | Mk.I | Mk.II | Resonance |
|---|---|---|---|
| Unseen | +6 heat/s | +4.5 heat/s | +3.5 heat/s |
| Noticed, sneaking | 40% | 25% | 15% |
| Noticed, walking | 75% | 60% | 45% |

Action **Optical Camouflage**: heat 10, cooldown 3 s.

## Couplings

- **Cold Radiation**  (Thermal Control System): The optical camouflage heats the suit 30 % less.
- **Ambush**  (Threat Sensor): The first blow out of the camouflage does 40 % more damage to a creature that is not after you.

## Notes

- The camouflage lasts as long as the heat allows. A second press ends it.
- Falls and fire do not end it. It cannot run together with the Hardened Mesh.
- With PvP on, the smart guidance of other players cannot lock you.

## What you see

- A violet dashed ring on the ground shows how far creatures notice you now. It shrinks when you sneak. Only you see it.

## Older units

This unit has all functions of <ItemLink id="mio_icif:module/item_module_thermal_camo" />.
An old item still installs, as this unit. You can also craft it alone into the new item.

## Recipe

<RecipesFor id="mio_icif:module/item_module_optical_camo" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_optical_camo_mk2" fallbackText="-" />
