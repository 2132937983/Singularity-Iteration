---
navigation:
  title: "Quantum actions"
  icon: siteration:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - siteration:module/item_module_phase_jump_drive
  - siteration:module/item_module_phase_jump_drive_mk2
  - siteration:module/item_module_phase_modulator
  - siteration:module/item_module_phase_modulator_mk2
  - siteration:module/item_module_coherence_capacitor
  - siteration:module/item_module_entanglement_relay
  - siteration:module/item_module_deflector_mk2
  - siteration:module/item_module_behavior_predictor_mk2
  - siteration:module/item_quantum_bay_expander
---

# Quantum actions

Since 0.1.10.0 the quantum suit has active abilities. They use the action keys **V** and **B**, the same keys as the nano bursts. Choose what each key does in the Singularity Management Panel: select a quantum piece and use the two key rows under "Quantum core". By default the keys take the first two actions that you wear.

## Coherence

The actions are paid with **coherence**, shown as the ring around the crosshair (0 to 100). It comes back by itself 1.5 s after the last action, 8 points per second, paid with EU from the suit.
When it reaches 0 the core **decoheres**: for 4 s no action works, a running force field falls, the visor glitches and the sensors refresh at half speed.

## Actions

| Action | Unit | Coherence | Cooldown |
|---|---|---|---|
| Quantum Blink | <ItemLink id="siteration:module/item_module_phase_jump_drive" /> | 25 | 2.5 s per charge |
| Phase Shift | <ItemLink id="siteration:module/item_module_phase_modulator" /> | 35 | 8 s |
| Force Field | <ItemLink id="siteration:module/item_module_deflector_mk2" /> | 15, then 10 per second | 6 s after it falls |
| Time Dilation | <ItemLink id="siteration:module/item_module_behavior_predictor_mk2" /> | 60 | 25 s |
| Entangled Volley | <ItemLink id="siteration:module/item_module_entanglement_relay" /> | 20 | 10 s |

- **Quantum Blink:** you jump to the point you look at, up to 12 blocks (Mk.II: 20 blocks and two charges). It never goes through a wall: your eyes, waist and feet need a clear line to the landing, and your body must fit there. No fall damage right after the jump.
  While a charge is ready and you have the coherence, a faint violet ring on the ground and a small violet diamond at head height mark the landing (you only); nothing shows when there is no landing or no charge. When something is in the way, a violet ripple runs ahead and breaks on it. The Mk.II streak has a gold line above and below and a gold ring around the landing shock ring; a spent charge coming back chimes softly and its pip flashes.
- **Phase Shift:** for 1 s (Mk.II: 1.5 s) creature attacks, projectiles and blasts pass through you. You cannot attack or mine meanwhile. Lava, fire, drowning and the void still hurt. The Mk.II ends with a shock wave.
  Whatever passes through sends a magenta and cyan ripple over your hologram, which splits for a moment; an arrow wriggles through and leaves a warped trail, with a hollow hum. In the last 0.3 s your body flickers back in, a white ring pulls in and (you only) a short rising tone sounds. The Mk.II has a third, gold helix. In first person your arms flicker into the hologram grid too.
- **Force Field:** press once to raise a dome of 4 blocks, press again to drop it. Hostile projectiles stop in the air and fall when the dome falls; fireballs burst on it. Hostile creatures are pushed out.
  Where a creature is pushed out, a small patch of hexagons lights up on the dome with a white flash and sparks. A fireball bursts on it in orange light, with an orange and a white ripple, sparks and smoke. When the coherence will not last 1 more second the dome turns amber and blinks, the coherence bar turns amber too and you hear a beeping; under 0.4 s it blinks and beeps faster. When the dome stops something, that edge of your screen flashes blue and a short arc outside the crosshair points at it.
- **Time Dilation:** for 4 s hostile creatures within 10 blocks move 70 % slower (bosses half as much) and their projectiles fly at a quarter of their speed, while you move 20 % faster. The game has one clock for everybody, so this is a local slow. A server option (single player only, off by default) slows the whole game instead.
  It opens with a gold clock wave running out along the ground while the dial hands spin back and settle, with a bell. Slowed hostile creatures leave faint violet afterimages, and so do you when you run. A projectile crossing in sends a violet ripple over the rim with a sinking hum, then drifts in a violet glow. In the last 3 s you hear a tick each second (faster in the last half second) and the bubble flickers for the last 1.2 s; at the end it snaps inward into violet motes with a white ring, and the projectiles let go leave a white streak.
- **Entangled Volley:** every Wingman in your dimension fires at your Smart Guidance locks, or at the creature you look at. The bolts are timed so that they all strike at the same moment. Since 0.1.11.303 each Wingman's bolts hit as hard as its weapon: an iron sword or a bow deals the configured damage (8 by default), other weapons in proportion, from x0.5 to x2.5.
  The order leaves your chest as a green ring and the threads reach the Wingmen one by one; each blinks and beeps as it links. A Wingman out of range gets a red thread that breaks halfway: it is left out. When the bolts land, links flash between all the targets, each target gets a big cross star and a violet ring, the view shakes and a deep boom sounds; under the crosshair "SYNC HIT ×N" shows, with a chime for a kill. The Frozen Volley has gold bolts and a clock instead of the countdown ring. With no target a pale scan fan sweeps ahead; with no Wingman the thread from your chest falls apart.

A Mk.I deflector and a Mk.I behavior predictor keep their old effect; the Mk.II items add the action. Actions affect other players only with PvP on (server config section QuantumSuit has one switch per action).

## Combos and synergies

Since 0.1.10.1 the actions chain into combos (Quantum Tunnel, Frozen Volley, Static Barrage) and pairs of quantum units can be entangled for synergies. The suit computer also has a compute bandwidth. See Entanglement and synergies.

## Expansion bay

Put a <ItemLink id="siteration:module/item_quantum_bay_expander" /> into the unit slot of the Universal Suit Modification Station together with a quantum piece. The piece gets one more unit slot: helmet 5, chestplate 4, leggings 3, boots 3. The expansion is permanent; pieces without it keep their old slot count.

## Coherence capacitor

The <ItemLink id="siteration:module/item_module_coherence_capacitor" /> (leggings or boots) adds 50 to the coherence maximum and makes it regenerate 25 % faster.

## Recipes

<RecipesFor id="siteration:module/item_module_phase_jump_drive" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_jump_drive_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_modulator_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_coherence_capacitor" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_entanglement_relay" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_deflector_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_behavior_predictor_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_quantum_bay_expander" fallbackText="-" />
