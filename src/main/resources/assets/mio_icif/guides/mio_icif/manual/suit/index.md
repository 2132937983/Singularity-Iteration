---
navigation:
  title: "Quantum suit upgrades"
  icon: mio_icif:armor/item_armor_quantum_helmet
  parent: index.md
  position: 5
item_ids:
  - mio_icif:armor/item_armor_quantum_helmet
  - mio_icif:armor/item_armor_quantum_chestplate
  - mio_icif:armor/item_armor_quantum_leggings
  - mio_icif:armor/item_armor_quantum_boots
---

# Quantum suit upgrades

The quantum suit accepts upgrade units. Each unit adds one sensor or one defense function.
The Universal Suit Modification Station installs and removes the units. Since 0.1.8.5 the nano suit takes units too (see Nano suit units).
Each piece has a fixed number of unit slots: helmet 4, chestplate 3, leggings 2, boots 2.
A Quantum Bay Expander adds one more slot to a piece (see Quantum actions).
Two quantum units can be entangled for a synergy; the suit computer has a compute bandwidth (see Entanglement and synergies).
With an Entanglement Relay the suit commands its Wingmen: command wheel, orders, holo table (see [Squad command](wingman_command.md)).
A HUD unit shows its data only when you wear a quantum helmet. The helmet is the visor.
Each installed unit adds a switch to the equipment console. A unit uses power only while its switch is on.
The nano and quantum suits glow: their lights and circuit lines shine in the light colour, amber below half charge and red below a quarter, with a slow breath, a pattern that moves over the plates and a heartbeat when the charge is low. An empty piece is dark. When a charged piece comes on (put on, the Armory suit-up, charged from empty) the light spreads from the chest core. Shader packs treat the light as emissive. Client options suit_glow and suit_glow_strength, or the Look page of the equipment console.
Since 0.1.10.30 the quantum suit takes a palette like the nano suit (equipment console, Look page, Palette): the plate colour and the light colour of each piece. The light colour also colours the glowing parts of a frame core exterior.
In normal mode the suits show their thrust and their weight, and other players see it too. In jetpack flight a narrow standing wave stands under each port of the back unit. With the quantum boots it also stands under the soles. The harder the thrust, the longer the wave. With the graviton core nothing comes out: rings of light run up. An electric jetpack lights square coils one after the other. A boost jump and a hard landing (3.5 blocks and more) send one wave over the ground. While you sprint, the quantum leggings draw threads of light from the calves. Client option motion_fx.
Visor glass (client option visor_glass or the Look page, off by default): in first person with a nano or quantum helmet, a faint rim and colour fringes, a reflection that slides as you turn, raindrops in the rain and cracks when the helmet is almost empty. In Special Maneuver hover your own palm thrusters show in first person; a gauntlet flashes when its hand fires an energy weapon.
Since 0.1.10.32: when the quantum armour absorbs a hit (with or without the deflector), light runs over the suit from the hit, in the pattern of its technology: a wave on quantum plates, cells on nano plates, squares on electric armour. When the Armory locks the last piece of a suit-up, the suit boots: the light spreads from the chest core, a ring runs from the core and the visor lights from its centre outwards (the visor also does so when the helmet comes on and when your HUD boots). In flight the back vents slide open and glow; while sprinting the shoulder plates slide back a little. The Look page of the equipment console shows your suit in 3D beside the window (drag to turn, wheel to zoom); on the Palette page it wears the colours you are setting, and a scan line runs down it when they change. Far away the effects get simpler (client options hit_ripple, suit_gimmicks, fx_lod, fx_budget).

Since 0.1.11.289 you feel the suit go on in first person: each nano or quantum piece that goes on sends a wave in the pattern of the suit from its screen edge and dips the view (boots the bottom, leggings the bottom and the lower sides, the chestplate all round with a short narrowing of the view, the helmet the top). When the set is complete or a suit helmet goes on, the suit boots: a new helmet closes to black from above and below ("SEALED") and opens with the visor boot; the self-check at the left draws the four pieces as a figure of gauges, then energy and shield, then each installed unit comes on one by one, and its HUD lights only at that moment; last "QUANTUM SUIT ONLINE". Within 3 s of a hit only the short version runs: no black, no list, all units at once. The client option visor_boot turns the boot off (the piece impacts stay).

| Unit | Fits | Power |
|---|---|---|
| <ItemLink id="mio_icif:module/item_module_ore_scanner" /> | Boots / Leggings | 24 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_grid_telemetry" /> | Leggings / Helmet | 4 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_entity_esp" /> | Helmet | 12 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_ballistic" /> | Helmet | 4 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_blast_warning" /> | Chestplate / Helmet | 2 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | Helmet | 8 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_holomap" /> | Helmet | 10 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | Chestplate | 6 EU/t while on |
| <ItemLink id="mio_icif:module/item_module_deflector" /> | Chestplate | 20 shield points, 4000 EU per point refilled |
| <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | Leggings / Boots | Action: Quantum Blink (coherence) |
| <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | Chestplate | Action: Phase Shift (coherence) |
| <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | Chestplate / Leggings | Action: Entangled Volley (coherence) |
| <ItemLink id="mio_icif:module/item_module_coherence_capacitor" /> | Leggings / Boots | Passive: coherence maximum +50 |
| <ItemLink id="mio_icif:module/item_module_compute_core" /> | Chestplate / Leggings | 6 EU/t while on; bandwidth +8 QB, links +1 |

<SubPages id="suit/index.md" icons={true} />
