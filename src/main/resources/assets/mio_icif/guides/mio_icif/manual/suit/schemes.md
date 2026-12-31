---
navigation:
  title: "Schemes and focus"
  icon: mio_icif:module/item_module_compute_core
  parent: suit/index.md
  position: 1
---

# Schemes and focus

## Schemes

A scheme sets which units run, what the two action keys do, and the focus. The four schemes are always there.

| Scheme | For | Focus | Second |
|---|---|---|---|
| Combat | Weapons, protection and what watches your enemies run first. | Bastion | Insight |
| Mobility | Movement first: for travel, climbing and flight. | Vector | Bastion |
| Works | Mining, building and the grid: what finds, breaks and measures runs first. | Works | Insight |
| Stealth | Not to be found: camouflage, jamming and scouting run first. | Veil | Vector |

- Hold **X** to open the command wheel. The page Scheme changes the whole suit at once.
- The next change is possible after 3 s. A unit that starts folds out first: 1 s on nano armor, 0.6 s on quantum armor.
- A scheme only moves switches. Units stay installed.
- The suit fills each scheme by itself. On the Suit page you can start or stow a unit for this scheme. The button Arrange gives the choice back to the suit.

## Focus

A focus is one of six disciplines. Each unit of that discipline works one level higher: Mk.I as Mk.II, Mk.II at resonance.

| Discipline | Units |
|---|---|
| Vector | Nano Myofiber, Adaptive Soles, Phase Jump Drive |
| Bastion | Quantum Deflector, Thermal Control System, Environment Seal, Kinetic Armor Mesh, Self-Repair Coat |
| Insight | Biometric Scanner (ESP), Behavior Predictor, Threat Sensor, Fire-Control Computer |
| Veil | Electronic Warfare Array, Optical Camouflage, Nano Recon Cloud, Phase Modulator |
| Link | Coherence Capacitor, Entanglement Relay, Quantum Compute Core |
| Works | Seismic Ore Scanner, Grid Telemetry Sensor, Tactical 3D Holomap, Resonance Deconstruction Field, Micro-Energy Lattice |

- A running compute core gives a second focus.
- A frame core brings a discipline of its own: Advanced Propulsion gives Vector, the Graviton Bulwark gives Bastion, a solar array in daylight gives Works.

## Action keys

- Press **V** for the main action.
- Press **B** for the second action. Hold **B** for the ring of all actions, move to one and release.
- Press **Shift** as you release to fire an action that costs more than the suit has.
- The suit chooses both keys by the scheme until you set them on the Suit page.

## Overdraw

When an action costs more than the suit has, the first press warns you. A second press within 1 s fires it. A nano suit then overheats, a quantum suit decoheres.

## What the suit does by itself

On the Suit page you choose how far the suit may go by itself. Each level includes the ones before it.

| Level | What the suit does |
|---|---|
| Advise only | It warns you and does nothing. |
| Assist | Save power, Cool in time, Feed the hand, Collision guard. |
| Protect | Also Harden mesh, Phase out, Reserve descent. A new suit starts here. |
| Full autonomy | Also Raise field, Follow me. |

"singly" shows each function with its own switch. After you change one, the level reads "Your own choice".

| Reflex | What it does | At first |
|---|---|---|
| Save power | Below 10 % charge the sensors, links and work units stop until 15 %. Movement and protection go on. | on |
| Harden mesh | A heavy hit that takes you below half health hardens the mesh. Normal heat and EU. | on |
| Phase out | A hit that would kill you goes through a phase shift instead. Needs a rested modulator and enough coherence. | on |
| Cool in time | Ends the optical camouflage just before it overheats the suit. | on |
| Raise field | Three or more hostile shots within 8 blocks raise the force field; it falls when no more come. It pushes hostile creatures away. | off |
| Collision guard | In special maneuver flight, brakes before a wall and climbs over an edge of up to three blocks. It never turns you, and a dive at the ground stays yours. | on |
| Reserve descent | Special maneuver flight never uses the last 1,000 EU. Out of power in the air, they let you down slowly for about 80 blocks. | on |
| Follow me | Switches the scheme by what you do, after 3 s of it; for a fight at once. It leaves your own choice alone for 30 s. | off |
| Feed the hand | Charges the electric tool or weapon you hold from the suit, of any mod, as long as the suit has more than 30 %. Nano 2,000 EU/t, quantum 8,000 EU/t. An item with charging priority "off" gets nothing. | on |

- A reflex pays the same price as the key and never overdraws. The HUD names each reflex that acts.
- The switches are on the Suit page. A reflex that pushes creatures or changes your scheme is off at first.
