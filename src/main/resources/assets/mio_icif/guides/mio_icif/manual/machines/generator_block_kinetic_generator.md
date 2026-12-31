---
navigation:
  title: "Kinetic Generator"
  icon: mio_icif:generator/block_kinetic_generator
  parent: generators.md
  position: 18
item_ids:
  - mio_icif:generator/block_kinetic_generator
---

# Kinetic Generator

<Row>
  <BlockImage id="mio_icif:generator/block_kinetic_generator" scale="3" />
</Row>

## Function

The machine converts kinetic energy (KU) into EU.
The machine takes KU from the block at its front face. KU from wind or water kinetic generators gives more EU than KU from other sources. KU from an Electric Kinetic Generator always gives 0.24 EU per KU.
The screen is a plant mimic: the KU source on the front, the shaft turning at its speed, the generator and the EU out, with the input load and the EU per KU.

## Technical data

<SiSpecs id="mio_icif:generator/block_kinetic_generator" />

| Item | Value |
|---|---|
| Output voltage tier | MV (128 EU); HV (512 EU) above 512 KU/t (see Notes) |

With a generator output multiplier other than 1.0 (config GeneratorOutput), the EU values change.

## Procedure

1. Place the generator with its front face against the back face of a Wind Kinetic Generator.
2. Connect an HV cable to the generator (an MV cable is enough up to 512 KU/t).

## Notes

- The packet size follows the KU input: above 512 KU/t from wind, water or an Electric Kinetic Generator, or above 819 KU/t from other sources, the generator sends HV packets, which melt MV cables and blow up MV machines. Below that, it sends more MV packets in a tick.

## Recipe

<RecipesFor id="mio_icif:generator/block_kinetic_generator" fallbackText="-" />
