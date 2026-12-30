---
navigation:
  title: "Phase Modulator"
  icon: mio_icif:module/item_module_phase_modulator
  parent: suit/index.md
  position: 40
item_ids:
  - mio_icif:module/item_module_phase_modulator
  - mio_icif:module/item_module_phase_modulator_mk2
---

# Phase Modulator

<ItemImage id="mio_icif:module/item_module_phase_modulator" scale="3" />

## Function

Shifts the suit out of phase: creature, projectile and blast damage passes through you; no attacks or mining meanwhile.
Lava, fire, drowning and the void still hurt.
From level 2 a shock wave ends it.

## Data

| Item | Value |
|---|---|
| Fits | Chestplate |
| Suit | Quantum |
| Bay | 1 |
| Discipline | Bastion |
| Power | none |
| Works | always |

| Figure | Mk.I | Mk.II | Resonance |
|---|---|---|---|
| Out of phase | 1 s | 1.5 s | 2 s |

## Couplings

- **Phase Counter**  (Quantum Deflector): Damage that passed through you during a phase shift returns as a shock wave when it ends.

## Notes

- The shock wave from level 2 has a radius of 4 blocks and deals 4 damage.
- The reflex Phase out fires this action on a hit that would kill you.

## Recipe

<RecipesFor id="mio_icif:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_modulator_mk2" fallbackText="-" />
