---
navigation:
  title: "Special Maneuver Mode"
  icon: siteration:armor/item_armor_quantum_chestplate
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

## Flight HUD

The pitch ladder turns with the bank angle. The ring shows the flight path.
The left tape shows the speed in km/h. The right tape shows the altitude.
The bottom gauge shows the throttle. The line on the gauge is the shock barrier.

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
