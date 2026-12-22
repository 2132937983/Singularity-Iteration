---
navigation:
  title: "Quantum actions"
  icon: mio_icif:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - mio_icif:module/item_module_phase_jump_drive
  - mio_icif:module/item_module_phase_jump_drive_mk2
  - mio_icif:module/item_module_phase_modulator
  - mio_icif:module/item_module_phase_modulator_mk2
  - mio_icif:module/item_module_coherence_capacitor
  - mio_icif:module/item_module_entanglement_relay
  - mio_icif:module/item_module_deflector_mk2
  - mio_icif:module/item_module_behavior_predictor_mk2
  - mio_icif:module/item_quantum_bay_expander
---

# Quantum actions

Since 0.1.10.0 the quantum suit has active abilities. They use the action keys **V** and **B**, the same keys as the nano bursts. Choose what each key does in the Singularity Management Panel: select a quantum piece and use the two key rows under "Quantum core". By default the keys take the first two actions that you wear.

## Coherence

The actions are paid with **coherence**, shown as the grating of light left of the hotbar (0 to 100). The pattern is sharp when the coherence is high. It comes back by itself 1.5 s after the last action, 8 points per second, paid with EU from the suit.
When it reaches 0 the core **decoheres**: for 4 s no action works, a running force field falls, the visor glitches and the sensors refresh at half speed.

## Actions

| Action | Unit | Coherence | Cooldown |
|---|---|---|---|
| Quantum Blink | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 25 | 2.5 s per charge |
| Phase Shift | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 35 | 8 s |
| Force Field | <ItemLink id="mio_icif:module/item_module_deflector_mk2" /> | 15, then 10 per second | 6 s after it falls |
| Time Dilation | <ItemLink id="mio_icif:module/item_module_behavior_predictor_mk2" /> | 60 | 25 s |
| Entangled Volley | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 20 | 10 s |

- **Quantum Blink:** you jump to the point you look at, up to 12 blocks (Mk.II: 20 blocks and two charges). It never goes through a wall: your eyes, waist and feet need a clear line to the landing, and your body must fit there. No fall damage right after the jump.
  While a charge is ready, a faint mark on the ground shows the landing (you only). Your body narrows to a slit and is gone. The light dies off along the way, as a wave does in a wall. At the other end rings run together and make the body again. A blocked jump sends a ripple to the thing in the way.
- **Phase Shift:** for 1 s (Mk.II: 1.5 s) creature attacks, projectiles and blasts pass through you. You cannot attack or mine meanwhile. Lava, fire, drowning and the void still hurt. The Mk.II ends with a shock wave.
  A disc of light goes through your body, and only an outline that bends the light behind it is left. What passes through you leaves rings on both sides. For you the world turns pale and cold. In the last 0.3 s your body flickers back and you hear a short rising tone.
- **Force Field:** press once to raise a dome of 4 blocks, press again to drop it. Hostile projectiles stop in the air and fall when the dome falls; fireballs burst on it. Hostile creatures are pushed out.
  The dome is a standing wave: a fine pattern that no two domes share. Each blow leaves a small disc at the place where the field held. When the coherence will not last 1 more second, the pattern blurs and turns red, and you hear a beeping. When the dome stops something, a mark on the edge of your view points at it.
- **Time Dilation:** for 4 s hostile creatures within 10 blocks move 70 % slower (bosses half as much) and their projectiles fly at a quarter of their speed, while you move 20 % faster. The game has one clock for everybody, so this is a local slow. A server option (single player only, off by default) slows the whole game instead.
  Everything in the bubble keeps its place in a wave that all but stands still. The pattern is wide and red, because its waves are stretched. The wave on the ground shows the edge of the bubble. In the last 3 s you hear a tick each second. At the end the bubble closes to the middle and the projectiles fly on.
- **Entangled Volley:** every Wingman in your dimension fires at your Smart Guidance locks, or at the creature you look at. The bolts are timed so that they all strike at the same moment. Since 0.1.11.303 each Wingman's bolts hit as hard as its weapon: an iron sword or a bow deals the configured damage (8 by default), other weapons in proportion, from x0.5 to x2.5.
  A thread runs from you to each Wingman, and the same pulses run on it from both ends at once. The thread to a Wingman out of range breaks halfway. All bolts land in one moment: one wave stands on each target. Under the aim point "SYNC HIT xN" shows.

A Mk.I deflector and a Mk.I behavior predictor keep their old effect; the Mk.II items add the action. Actions affect other players only with PvP on (server config section QuantumSuit has one switch per action).

## Combos and synergies

Since 0.1.10.1 the actions chain into combos (Quantum Tunnel, Frozen Volley, Static Barrage) and pairs of quantum units can be entangled for synergies. The suit computer also has a compute bandwidth. See Entanglement and synergies.

## Expansion bay

Put a <ItemLink id="mio_icif:module/item_quantum_bay_expander" /> into the unit slot of the Universal Suit Modification Station together with a quantum piece. The piece gets one more unit slot: helmet 5, chestplate 4, leggings 3, boots 3. The expansion is permanent; pieces without it keep their old slot count.

## Coherence capacitor

The <ItemLink id="mio_icif:module/item_module_coherence_capacitor" /> (leggings or boots) adds 50 to the coherence maximum and makes it regenerate 25 % faster.

## Recipes

<RecipesFor id="mio_icif:module/item_module_phase_jump_drive" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_jump_drive_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_modulator_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_coherence_capacitor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_entanglement_relay" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_deflector_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_behavior_predictor_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
