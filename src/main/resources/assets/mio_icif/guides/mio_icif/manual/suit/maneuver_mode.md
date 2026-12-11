---
navigation:
  title: "Special Maneuver Mode"
  icon: mio_icif:armor/item_armor_quantum_chestplate
  parent: suit/index.md
  position: 3
---

# Special Maneuver Mode

## Function

Special Maneuver Mode is a flight mode of the quantum chestplate and the advanced quantum chestplate.
One switch starts all parts of the mode: free flight, the throttle, the drift, the flight pose, the vapor effects and the flight HUD.
The sprint key or the boost key opens the throttle. When you release the key, the throttle closes.
The suit flies along the view axis. Speed is throttle x 80 m/s.
At high speed the suit does not turn at once. It drifts wide through the turn and then follows the view axis.
At throttle 60 % (48 m/s) the suit breaks the shock barrier: a boom sounds, and a vapor cone and a shock ring flash up for about 0.6 s. The cone does not stay in front of the view while you cruise.
Wake trails come from the hands and the feet at high speed.

## Procedure

1. Open the equipment console.
2. Select the chestplate.
3. Switch on Special Maneuver Mode.
4. Stand on a block. Press jump two times to launch.
5. Hold the sprint key or the boost key to open the throttle.
6. Look in the direction that you want to fly.
7. Tap sneak to lock the throttle. Tap sneak again to unlock it.
8. Release the sprint key to close the throttle and hover.
9. Land on a block to stop the flight.

## Hover

With the throttle closed, the suit hovers. The body leans forward a little.
Use the movement keys to drift slowly. Use jump and sneak to climb and descend.

## Four-Stage Flight Envelope & Frame-Core Archetypes

The quantum suit flies via reactionless electromagnetic and metric-phase fields across four progressive stages:

- **Stage 1 · Lorentz Hover (0 ~ 47 km/h)**: precision attitude hold that eliminates the vanilla 5x airborne mining penalty.
- **Stage 2 · Deflection Cruise (47 ~ 230 km/h)**: the aerodynamic deflection field forms, cutting speed power draw by up to 30 %.
- **Stage 3 · Phase Breach (230 ~ 324 km/h; up to 396 km/h with Advanced Propulsion Core)**: a brief vacuum-hush medium evacuation precedes a dual-ring phase gate breach, broadcasting a high-altitude spectral flash and speed-of-sound delayed thunder up to 512 blocks away.
- **Stage 4 · Metric Slipstream (up to 634 km/h, Advanced Propulsion Core exclusive)**: **double-tap and hold Boost/Sprint** at speed to ignite Metric Slipstream (draining 10 Coherence/s). Releasing Boost exits cleanly; exhausting Coherence triggers a 4 s Decoherence Collapse back to cruise. Approaching unloaded chunks automatically engages a soft Phase Buffer speed ceiling.
- **Graviton Bulwark Core Archetype (Graviton Anchor)**: capped just below Phase Breach (230 km/h) with razor-sharp vectoring and instant zero-drift hover lock on key release. **Double-tapping Sneak** while hovering at least 6 blocks above ground triggers **Graviton Collapse Slam** — a pure-physics zero-damage launch shockwave that marks launched foes for escorting Wingmen.

## Context Gestures (Zero Extra Keybinds)

- **Palm Electromagnetic Air-Brake**: release Boost and hold `S` in cruise to fire palm reverse-thrust rings and halt into hover in ~1 s.
- **Vector Speed Lock**: single-tap Sneak in cruise to lock current airspeed.
- **Geodesic Autopilot**: double-tap Sneak in cruise to lock heading and altitude with automatic forward terrain-clearance lift and a cyan holographic flight path on the visor; any movement key overrides immediately.

## Optical Visor HUD, Wingman Escort & Flight Combos

- **First-Person Optical Visor**: displays the flight path marker, true 3D G-load, barometric and radar altitude (`RALT`), and flashing terrain pull-up warnings.
- **Wingman 3D Slipstream Escort**: airborne Wingmen tilt in 3D pitch and bank roll with their owner, pay 50 % less EU speed upkeep inside the owner's phase wake, and scatter onto forward flanking arcs when the owner air-brakes.
- **Momentum Tunneling**: casting Quantum Blink during Phase Breach or Metric Slipstream extends blink range by 35 %, leaves a phase ring at departure and preserves full flight momentum on arrival.
- **Kinetic Discharge**: triggering Propulsion Core Discharge or Quantum Force Field within 0.8 s of a high-speed Air-Brake channels shed kinetic energy into a boosted forward directional electromagnetic shockcone.

## Power data

The flight uses 6 EU/t plus 30 x speed x speed EU/t. Speed is in blocks per tick.
Slow cruise (22 m/s) uses about 42 EU/t. Full throttle uses about 486 EU/t.
A full quantum chestplate gives about 3 hours of slow cruise or 17 minutes at full throttle.

## Notes

The switch starts off. The jetpack keeps its normal controls while the switch is off.
If you hit a wall, the throttle closes.
While you ride (boat, minecart, horse or a seat), the jetpack and the maneuver thrusters stay off and use no energy.
Set the camera roll and the speed field of view in the mod configuration screen.

## Propulsion

Since 0.1.11.124 the quantum suit flies electromagnetically and throws out no reaction mass: the thruster flames, heat haze, shock diamonds, landing dust and ignition sounds are gone, and the client options thruster_fx and classic_flight_fx were removed. The flight shows by state:

- **Hover** (throttle under 35%): the ring over the head and the float on the back rise and sink every 3.2 seconds, their light swelling with them. A thin ring of light lies under each quantum boot and sends a ripple out on every stroke; within 6 blocks of the ground a wide ripple runs over it too, fainter the higher you are.
- **Maneuvering**: an attitude port that fires shows one electromagnetic pulse at the shoulder, waist or calf (a point of light, a ring snapping out, two jagged micro arcs) for 2 ticks; firing on, it crackles every tick.
- **High speed** (past the sound barrier: in at Mach 1, out below Mach 0.9): the two acceleration pods on the back swing out in half a second and light up; each pod leaves a red light trail (a thin bright red line with a red curtain hanging under it, fading downwards); a net of flickering white, pale yellow and violet arcs covers the body. Slowing down, the pods fold back first. A graviton frame has no pods.
- The light trail grows from Mach 0.3 and is full from Mach 0.9; the arc net from Mach 0.95, full from Mach 1.3. In first person you do not see your own trail or net.
- In normal mode (jetpack flight) the suit hums electromagnetically, with no ignition or shutdown cue; for now the hum is the vanilla beacon's, until the suit has its own sound.
