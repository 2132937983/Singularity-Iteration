---
navigation:
  title: "Kinetic Armor Mesh"
  icon: mio_icif:module/item_module_kinetic_mesh
  parent: suit/index.md
  position: 37
item_ids:
  - mio_icif:module/item_module_kinetic_mesh
  - mio_icif:module/item_module_kinetic_mesh_mk2
---

# Kinetic Armor Mesh

<ItemImage id="mio_icif:module/item_module_kinetic_mesh" scale="3" />

## Function

The weave locks into plates for a moment and cuts the damage that is left after the armour (95 % at most in total).
It also syncs with an active nanosaber.

## Data

| Item | Value |
|---|---|
| Fits | Chestplate |
| Suit | Nano, quantum with a Living Nano Lining |
| Bay | 2 |
| Discipline | Bastion |
| Power | none |
| Works | always |

| Figure | Mk.I | Mk.II | Resonance |
|---|---|---|---|
| Damage left | -30% | -40% | -50% |
| Hardened | 6 s | 8 s | 10 s |

Action **Hardened Mesh**: heat 30, cooldown 15 s.

## Couplings

- **Stored Momentum**  (Nano Myofiber): When the mesh has absorbed 8 damage, the next dash makes no heat and goes 2 blocks farther.

## Notes

- The mesh cuts the damage that is left after the armor. At least 5 % of the first damage always comes through.
- It ends when the unit is stowed or the chestplate comes off.

## Recipe

<RecipesFor id="mio_icif:module/item_module_kinetic_mesh" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_kinetic_mesh_mk2" fallbackText="-" />
