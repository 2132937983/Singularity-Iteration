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
The machine takes KU from the block at its front face. Every KU gives the same, whatever turns the shaft: wind, water, steam, an engine or an electric motor.
The screen is a plant mimic: the KU source on the front, the shaft turning at its speed, the generator and the EU out, with the input load and the EU per KU.

## Technical data

<SiSpecs id="mio_icif:generator/block_kinetic_generator" />

| Item | Value |
|---|---|
| Output voltage tier | MV (128 EU); HV (512 EU) above 1,400 KU/t (see Notes) |

With a generator output multiplier other than 1.0 (config GeneratorOutput), the EU values change.

## Procedure

1. Place the generator with its front face against the back face of a Wind Kinetic Generator.
2. Connect an HV cable to the generator (an MV cable is enough up to 1,400 KU/t from wind or water, and up to 850 KU/t from other sources).

## Notes

- The packet size follows the KU input: above 1,400 KU/t from wind or water, or above 850 KU/t from other sources, the generator sends HV packets, which melt MV cables and blow up MV machines. Below that, it sends more MV packets in a tick.

## Recipe

<RecipesFor id="mio_icif:generator/block_kinetic_generator" fallbackText="-" />
