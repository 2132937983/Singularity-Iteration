---
navigation:
  title: "Flywheel Storage"
  icon: mio_icif:wiring/block_flywheel
  parent: power.md
  position: 29
item_ids:
  - mio_icif:wiring/block_flywheel
---

# Flywheel Storage

<Row>
  <BlockImage id="mio_icif:wiring/block_flywheel" scale="3" />
</Row>

## Function

The flywheel is a store for short peaks. It holds one fifth of an MFSU, but it sends 16 EV packets a tick.
That is 32,768 EU/t: as much as 16 MFSUs, and enough for one Molecular Transformer at full speed.
The front face outputs EU. The other five faces receive EU.

## Technical data

<SiSpecs id="mio_icif:wiring/block_flywheel" />

## Procedure

1. Place the flywheel with the front face toward the machines.
2. Connect the front face to the machines with an EV line.
3. Connect one of the other faces to the generators or to the MFSU.
4. You can also connect both sides to the same line.

## How the network uses it

- Every other source comes first: generators, then batteries. The flywheel gives only what is still missing.
- It fills before the batteries do. A battery that is more than half full also fills it.
- On the same line the flywheel never charges a battery. So no energy goes round between them.
- You do not have to set anything. This holds for every dispatch order.

## Science

A rim of carbon fibre turns in a vacuum between magnetic bearings. Its energy is E = ½Iω².
So the speed follows the root of the charge, and the window shows it: a full wheel turns fastest.
Real flywheels hold the frequency of a grid for seconds to minutes. The figures here are those of the game.

## Notes

- Flywheels next to each other join into one bank. Capacity and packets add up.
- The flywheel does not lose energy while it stands by.

> **WARNING:** The output is EV. A machine with a lower voltage tier explodes on overvoltage.

## Recipe

<RecipesFor id="mio_icif:wiring/block_flywheel" fallbackText="-" />
