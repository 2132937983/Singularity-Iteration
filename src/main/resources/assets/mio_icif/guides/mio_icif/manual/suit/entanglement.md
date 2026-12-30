---
navigation:
  title: "Couplings"
  icon: mio_icif:module/item_module_entanglement_relay
  parent: suit/index.md
  position: 4
---

# Couplings

One unit puts out what another unit takes in. While both units run, they work together. There is nothing to set up.

- The arrow shows the way of the signal.
- The result of a coupling is never the input of another one.
- The units can sit on different pieces, nano or quantum.
- The Suit page and the Armory show the couplings of your suit.

| Coupling | Units | What it does |
|---|---|---|
| Predictive Guidance | <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> → <ItemLink id="mio_icif:module/item_module_smart_guidance" /> | Guided shots fly to where the target will be. They turn 4 degrees more per tick and lock 2 more creatures. |
| Threat Sight | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_entity_esp" /> | Creatures that hunt you glow red through walls, with a ring that counts down to their attack. |
| Blast Forecast | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | A coming blast shows its radius as a sphere, and an arrow points the way out. |
| Ore Hologram | <ItemLink id="mio_icif:module/item_module_ore_scanner" /> → <ItemLink id="mio_icif:module/item_module_holomap" /> | Scanned ores appear in the holomap and the tactical map. |
| Fleet Datalink | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> → <ItemLink id="mio_icif:module/item_module_entity_esp" /> | What your Wingmen see appears on your HUD, and they attack the creature in your sights first. |
| Resonant Deflection | <ItemLink id="mio_icif:module/item_module_deflector" /> → <ItemLink id="mio_icif:module/item_module_resonance_field" /> | Part of the damage that the shield stops charges a resonance. When it is full it bursts at the hostile creatures around you. |
| Phase Counter | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> → <ItemLink id="mio_icif:module/item_module_deflector" /> | Damage that passed through you during a phase shift returns as a shock wave when it ends. |
| Afterimage Decoy | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> → <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | A blink leaves a decoy. The creatures that hunted you walk to it for 2 s. |
| Stored Momentum | <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> → <ItemLink id="mio_icif:module/item_module_myofiber" /> | When the mesh has absorbed 8 damage, the next dash makes no heat and goes 2 blocks farther. |
| Landing Recovery | <ItemLink id="mio_icif:module/item_module_shock_gel" /> → <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | Part of what the boots spend on a landing comes back: 200 EU for each block of the fall, never more than they spent. |
| Cold Radiation | <ItemLink id="mio_icif:module/item_module_thermoregulator" /> → <ItemLink id="mio_icif:module/item_module_optical_camo" /> | The optical camouflage heats the suit 30 % less. |
| Noise Print | <ItemLink id="mio_icif:module/item_module_recon_cloud" /> → <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | The EMP also hits creatures that the recon cloud showed, up to 1.5 times its radius. |
| Ambush | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_optical_camo" /> | The first blow out of the camouflage does 40 % more damage to a creature that is not after you. |

## Figures

- Resonant Deflection stores 0.25 of the stopped damage. At 8 it bursts within 4 blocks.
- Phase Counter returns at most 20 damage.
- The decoy stays for 2 s.

The server config has a switch for each coupling (section QuantumSuit). Bursts hit players only with PvP on.
