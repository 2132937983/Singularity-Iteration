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
One switch starts all parts of the mode: free flight, the throttle, the drift, the flight pose, the light of the flight and the flight HUD.
The sprint key or the boost key opens the throttle. When you release the key, the throttle closes.
The suit flies along the view axis. Speed is throttle x 80 m/s.
At high speed the suit does not turn at once. It drifts wide through the turn and then follows the view axis.
At throttle 60 % (48 m/s) the suit goes through the phase barrier: a boom sounds, and a disc of light folds back into a cone. The cone does not stand in front of the view.
A fan of thin threads of light follows the hands.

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
- **Stage 3 · Phase Breach (230 ~ 324 km/h; up to 396 km/h with Advanced Propulsion Core)**: the wind falls silent for a moment before the breach, and the breach broadcasts a high-altitude spectral flash and speed-of-sound delayed thunder up to 512 blocks away.
- **Stage 4 · Metric Slipstream (up to 634 km/h, Advanced Propulsion Core exclusive)**: **double-tap and hold Boost/Sprint** at speed to ignite Metric Slipstream (draining 10 Coherence/s). Releasing Boost exits cleanly; exhausting Coherence triggers a 4 s Decoherence Collapse back to cruise. Approaching unloaded chunks automatically engages a soft Phase Buffer speed ceiling.
- **Graviton Bulwark Core Archetype (Graviton Anchor)**: capped just below Phase Breach (230 km/h) with razor-sharp vectoring and instant zero-drift hover lock on key release. **Double-tapping Sneak** while hovering at least 6 blocks above ground triggers **Graviton Collapse Slam** — a pure-physics zero-damage launch shockwave that marks launched foes for escorting Wingmen.

## Context Gestures (Zero Extra Keybinds)

- **Palm Electromagnetic Air-Brake**: release Boost and hold `S` in cruise to fire palm reverse-thrust rings and halt into hover in ~1 s.
- **Vector Speed Lock**: single-tap Sneak in cruise to lock current airspeed.
- **Geodesic Autopilot**: double-tap Sneak in cruise to lock heading and altitude with automatic forward terrain-clearance lift and a flight path on the visor; any movement key overrides immediately.

## Flight HUD, Wingman Escort & Flight Combos

- **Flight ring**: one ring round the aim point. Speed is on the left, height is on the right, the heading is on top and the energy is below. The lines of the ring crowd before the barrier. The ring turns blue as you gain speed and red as you lose it. In a hover without input the ring fades out.
- **Flight path and terrain**: a marker shows where the flight goes. A pull-up warning comes up before the ground does.
- **Wingman 3D Slipstream Escort**: airborne Wingmen tilt in 3D pitch and bank roll with their owner, pay 50 % less EU speed upkeep inside the owner's phase wake, and scatter onto forward flanking arcs when the owner air-brakes.
- **Momentum Tunneling**: casting Quantum Blink during Phase Breach or Metric Slipstream extends blink range by 35 %, leaves a phase wave at departure and preserves full flight momentum on arrival.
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

## What the flight looks like

The suit flies on fields and throws out no reaction mass. Each stage has one form, so you can tell it without the HUD. Other players see the same forms.

- **Hover**: a standing wave between the soles and the ground. The number of its discs is the height.
- **Cruise**: two hands, two sources of light: their waves meet, and a fan of thin threads stays in the air.
- **Phase breach**: a disc of light at the barrier folds back into a cone. The faster you fly, the narrower the cone.
- **Metric slipstream**: the cone closes, the threads run together into one, and space bends round you. A scar of bent light stays behind.
- **Air-brake**: the waves in front of you pile up and turn red.
- **Graviton core**: no threads and no cone. Rings of light fall towards you.
- **Launch and landing**: a wave runs out over the ground. A hard landing throws a stronger wave.
- Colour shows the change: blue for more speed, red for less, cold white for steady flight.

The ring over the head and the float on the back rise and sink in a hover. Past the barrier the two pods on the back swing out. A graviton frame has no pods.
In first person the view shows only what helps you to fly: threads at the edge, points that pass, and light that bends at high speed.

## Client options

- field_quality: the quality of the light. AUTO follows the time that your graphics card needs. LOW removes the glow, the bent light and the motion blur.
- motion_blur: the blur at speed. 0 switches it off.
- quantum_fx_intensity: the strength of the light.
- reduced_flashes: dims each flash to about a third.
