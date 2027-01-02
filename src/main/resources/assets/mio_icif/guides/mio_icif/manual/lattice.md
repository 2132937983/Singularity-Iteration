---
navigation:
  title: "The lattice view"
  icon: mio_icif:item_tool_od_scanner
  parent: index.md
  position: 19
---

# The lattice view

The coherence constraint can hold a block in place. It can also read one. Each block shifts the phase of the lattice a little, and a receiver tells you what is there. The lattice view draws this. You do not need it: everything also works without it.

Since 0.1.11.482 the base view and the grid view are one view. The cables are a layer of it.

## Open it

- Hold the command wheel key (X) and open the Gear page. Select "Lattice view".
- For the cables, select "Grid view" there. Or hold the [multimeter](tools/scanners.md) with its energy probe and right-click the air.

A front runs out from your eye. Each block face shows its real position for a moment. Then the world becomes a dark drawing. What the lattice knows by name keeps its colours.

The first time is slow, so that you can see what happens. After that it is fast. In a fight it is there at once, without numbers.

The view closes when you are hurt or when you strike. To close it yourself, do the same again.

## Look at a thing

- **A glance:** its name and how it is.
- **Half a second:** its numbers, such as its progress, its input and its tank.
- **Longer, or sneak:** the reasons, where its power comes from, and what you can do.

Four corners stand round each machine. Red corners: it has stopped. Far away, machines become one sign with a number. The edge of the screen shows the way to one that has stopped.

## Why has it stopped?

The view follows the real power line back to the place where it stops. It draws this way in the world and marks the block that is in the way. Each reason says how sure it is:

- **Measured:** the server has counted it.
- **Concluded:** it follows from what was counted.
- **Possible:** it fits, but nobody has counted it.
- **Unknown:** that part is not loaded or cannot be read.

To follow the power line you need the multimeter on you, or a nano or quantum helmet.

## Act on it from here

Some machines offer an action, such as another supply priority. The label shows it.

1. Empty your hands.
2. Right-click. The label tells you what will happen.
3. To choose another action, sneak and right-click.

An action that stops something asks for a second click. The server checks your rights each time, as it does at the machine itself.

With a quantum helmet this works as far as you can read. Without one, the block must be in reach of your hand.

## How far it reads

| You wear or carry | You see |
| --- | --- |
| Nothing | Your own things, and the machines in sight within 24 blocks |
| Multimeter | The same, the cables within 24 blocks, and the reasons behind missing power |
| Nano helmet | All of the above, and the machines within 48 blocks |
| Quantum helmet | All of the above, and you can act from a distance |

Your own suits, gates and Wingmen show behind walls. A machine shows only when nothing is in the way. Things of other players never show.

When the server does not answer for three seconds, the view says so. The old numbers go away.

## The cables

The colours, the width and the marks are explained under [Transmission and storage](power.md).

## Comfort

These are in the mod settings, under the client page:

- **Lattice detail:** how much the view draws. AUTO goes one step down when the picture becomes slow.
- **Reduced flashes:** there is no front and there are no numbers. The view fades in.
