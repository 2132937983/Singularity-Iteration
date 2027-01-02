---
navigation:
  title: "Substation Cabinet"
  icon: mio_icif:wiring/block_substation
  parent: power.md
  position: 37
item_ids:
  - mio_icif:wiring/block_substation
---

# Substation Cabinet

<Row>
  <BlockImage id="mio_icif:wiring/block_substation" scale="3" />
</Row>

## Function

A substation joins lines of different voltage. Each cabinet takes one line on its front face.
Cabinets next to each other join into one station and share one bus.
Energy goes by itself from the lines with a surplus to the lines that need it. No cabinet has a fixed direction.

## Technical data

<SiSpecs id="mio_icif:wiring/block_substation" />

One cabinet moves as much as eight transformers of the same voltage.

## Procedure

1. Place a cabinet with the front face toward you.
2. Place a second cabinet beside it. The front faces must not look at a cabinet.
3. Connect one line to the front of each cabinet.
4. Open the screen of any cabinet. It shows the bus and all lines.
5. If you want, set how important a line is, or switch it off.

## Voltage

The cabinet finds out what its line bears: every cable, and every machine on it.
It sends the largest packet that is safe for all of them. So it does not melt a cable and does not blow up a machine.
One LV machine holds its whole line at 32 EU for a packet. Give such machines a line of their own.

## How the station decides

The bus works as a signal, as in a real direct-current grid:

- **Above 60 %**: there is energy to spare. It also charges the batteries of other lines.
- **Below 60 %**: generators of every line with a surplus fill the bus.
- **Below 40 %**: batteries help too.
- A battery of one line never charges a battery of another line.
- When energy is short, important lines get it first. Lines that you marked as deferrable wait longest.

## Notes

- A redstone signal at a cabinet cuts off its line alone.
- Do not connect the same two lines with a transformer as well. The energy would go around and lose some on the way.
- When you break a cabinet, it takes only its own part of the bus with it.
- A station has at most 32 cabinets. A longer row works as several stations.
- For two lines with a fixed direction, a transformer is enough and costs less.

## Science

This is a solid-state transformer. Each cabinet rectifies the current of its line to direct current, and capacitors hold it.
Other modules turn it back into the voltage that a line needs. Modules switch on only when the flow needs them.
Railways and data centres have begun to try such transformers. The figures here are those of the game.

## Recipe

<RecipesFor id="mio_icif:wiring/block_substation" fallbackText="-" />
