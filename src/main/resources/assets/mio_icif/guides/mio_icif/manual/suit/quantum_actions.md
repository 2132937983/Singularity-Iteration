---
navigation:
  title: "Quantum suit: coherence"
  icon: mio_icif:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - mio_icif:module/item_quantum_bay_expander
---

# Quantum suit: coherence

The quantum suit has one reading: **coherence**. Each action takes some of it. The suit restores it for EU.

## Coherence

- The suit holds 100 coherence. A Coherence Capacitor adds room.
- It comes back 1.5 s after the last action, 8 points per second, for 2,500 EU per point.
- **Decoherence**: at 0 all actions lock for 4 s and a running force field falls.
- An action that would bring the coherence to 0 warns first. When more was missing, the lock takes longer.

## Actions

| Action | Unit | Coherence | Cooldown |
|---|---|---|---|
| Quantum Blink | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 25 | 2.5 s per charge |
| Phase Shift | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 35 | 8 s |
| Force Field | <ItemLink id="mio_icif:module/item_module_deflector_mk2" /> | 15, then 10 per second | 6 s |
| Time Dilation | <ItemLink id="mio_icif:module/item_module_behavior_predictor_mk2" /> | 60 | 25 s |
| Entangled Volley | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 20 | 10 s |

- **Quantum Blink**: a jump to the point you look at. It never goes through a wall. A second unit level gives more range and charges.
- **Phase Shift**: attacks, projectiles and blasts pass through you. You cannot attack or mine meanwhile.
- **Force Field**: a dome of 4 blocks. Hostile projectiles stop in it and hostile creatures are outside. Press again to drop it.
- **Time Dilation**: hostile creatures within 10 blocks move 70 % slower, their projectiles fly at a quarter of the speed. Bosses slow half as much.
- **Entangled Volley**: all Wingmen in this dimension hit your targets at the same moment.

Force Field and Time Dilation need level 2. The focus can give a Mk.I unit that level.

## Combos

- **Quantum Tunnel**: a Phase Shift within 1 s after a blink costs half.
- **Frozen Volley**: a volley inside your own Time Dilation hits up to 8 slowed creatures at once for 1.5 times the damage.
- **Static Barrage**: drop the Force Field with the key, and each projectile in it flies back to its shooter.

## Totality

Four quantum pieces with an Advanced Propulsion core or a Graviton Bulwark form the eclipse suit.

- When it overdraws, it does not decohere at once. For 8 s its actions cost no coherence, cool down in half the time, and every discipline resonates.
- After that the suit is decoherent for 12 s. The next totality is possible 60 s after the start of the last one.

## Recipe

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
