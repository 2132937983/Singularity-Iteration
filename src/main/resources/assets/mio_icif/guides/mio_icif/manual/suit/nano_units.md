---
navigation:
  title: "Nano suit: heat"
  icon: mio_icif:armor/item_armor_nano_chestplate
  parent: suit/index.md
  position: 2
item_ids:
  - mio_icif:armor/item_armor_nano_helmet
  - mio_icif:armor/item_armor_nano_chestplate
  - mio_icif:armor/item_armor_nano_leggings
  - mio_icif:armor/item_armor_nano_boots
  - mio_icif:module/item_nano_lattice_densifier
  - mio_icif:module/item_living_nano_lining
---

# Nano suit: heat

The nano suit has one reading: **heat**. Each action adds heat and takes EU from the whole suit.

## Heat

- The suit holds 100 heat. A Thermal Control System adds room.
- It sheds 4 heat per second. The Thermal Control System makes this faster.
- **Critical**: from 60 % of the cap up to the overheat, sprint, attack and mining speed are 10 % higher.
- **Overheat**: at the cap all actions lock until the heat is below 40 % of the cap. Without a Thermal Control System you also move 20 % slower.

## Actions

| Action | Unit | Heat | EU | Cooldown |
|---|---|---|---|---|
| Kinetic Dash | <ItemLink id="mio_icif:module/item_module_myofiber" /> | 22 | 8,000 | 2 s |
| EMP | <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 55 | 14,000 | 10 s |
| Optical Camouflage | <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 10, then 6 per second | 2,400 | 3 s |
| Recon Cloud | <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | 15 | 6,000 | 10 s |
| Hardened Mesh | <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | 30 | 10,000 | 15 s |

The camouflage and the Hardened Mesh never run together.

## Living Nano Lining

- <ItemLink id="mio_icif:module/item_living_nano_lining" /> on a quantum piece gives an inner bay of 4 for nano units.
- An action from that piece takes coherence and no heat: 0.8 of its energy points, at least 8.

## Low energy

Below 10 % charge the sensors, links and work units stop. They start again at 15 %. Movement and protection go on.

## Server settings

The section NanoSuit of the common config has a switch for each unit, the PvP switches and the figures. The switch of an old unit turns off its part of the new unit.

<RecipesFor id="mio_icif:module/item_nano_lattice_densifier" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_living_nano_lining" fallbackText="-" />
