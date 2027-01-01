---
navigation:
  title: "How machines are built"
  icon: mio_icif:producer/block_machine_hull_basic
  parent: index.md
  position: 17
---

# How machines are built

This page is optional. You can play without it. It explains what the outside of a machine shows, and what some numbers mean.

## Hulls

<Row>
  <BlockImage id="mio_icif:producer/block_machine_hull_basic" scale="3" />
  <BlockImage id="mio_icif:producer/block_machine_hull_advanced" scale="3" />
  <BlockImage id="mio_icif:reactor/block_reactor_vessel" scale="3" />
</Row>

A Basic Machine Hull has iron plates with rivets. Four plates close each side.
An Advanced Machine Hull has a steel body with advanced alloy. One cross-shaped cover holds each side.
A reactor vessel has thick lead plates with bolts.
The hull tells you the class of a machine. The front tells you its process.

## What you can see

| On the machine | Meaning |
|---|---|
| Orange or red glow behind bars | Heat |
| Item in a window | The item that the machine works on |
| Liquid in a window | The fluid in the machine, in its own color |
| Copper plate in a black frame | Heat goes in here |
| Black flange | A shaft connects here |
| Blue ring, green ring | Fluid goes in, fluid goes out |
| Red frame, yellow frame | Items go in, items go out |
| Yellow or brass knob in a black ring | EU goes out |
| Black rings on the front of a transformer | One ring more for each voltage tier |
| Cells that light up from below | Stored energy |

Parts turn only while the machine works. A machine with less power turns more slowly.
A closed machine does not blow dust out. Smoke comes only from a machine that burns fuel.

## One rule for all machines

A machine can change matter only as deep as the energy that it gives to one particle.

| Step | Energy for one particle | What changes | Machines |
|---|---|---|---|
| 1 Push and grind | 0.003 eV | The shape | Macerator, Compressor, Metal Former, Lathe |
| 2 Heat and boil | 0.03 to 0.1 eV | Solid, liquid or gas | Electric Furnace, Steam Generator, Oil Refinery |
| 3 Electricity and chemistry | 1 to 10 eV | The bonds between atoms | Electrolyzer, engines, solar panels, batteries |
| 4 Nuclei | 13,000 eV | The element | Fusion reactor, Particle Aggregator, Molecular Transformer |
| 5 Vacuum | more than 1,000,000 eV | Energy becomes matter | Matter Generator, Replicator |

The numbers are real orders of magnitude. They are not EU costs.
A uranium nucleus needs no such energy. It splits after it catches one neutron, and gives about 200 million eV back.

**Real laws:** Steps 1 to 3 follow real laws. The magnetic field of a fusion reactor is also real.

**Coherent confinement:** This is the one law that the mod adds. It puts light in step and holds the energy at one point. A limited amount of EU can thus reach step 5.

**Singularity and iteration:** A singularity is energy at one point. Each iteration of the machines holds the energy more tightly.

**Window and GUI:** A fire shows only where the machine burns something. The heat of a neighbor comes in through a copper plate.

## What some numbers mean

**EU:** EU is the energy unit of this mod. There is no conversion to joules.

**Work index:** The Macerator uses the law of Bond. Each ore goes from the same lump size to the same powder size. The energy thus follows only the work index of the material.

**Oil pressure:** The Compressor shows a mean pressure in MPa. The mod calculates it from the energy of one operation and a fixed stroke volume. It is not the pressure at one moment.

**Critical point:** Water has a critical temperature of 374 °C. Above it, water and steam are one phase. The Steam Generator gives superheated steam from that point.

**Centrifuge:** The rotor has a radius of 10 cm and turns at 12,000 rpm. The force is about 16,000 times gravity.

**No free energy:** A chain that makes EU from EU gives back less than it takes. This is true for all heat and shaft chains.
