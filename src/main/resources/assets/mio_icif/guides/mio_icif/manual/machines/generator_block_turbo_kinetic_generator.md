---
navigation:
  title: "Turbocharged Kinetic Generator"
  icon: mio_icif:generator/block_turbo_kinetic_generator
  parent: generators.md
  position: 33
item_ids:
  - mio_icif:generator/block_turbo_kinetic_generator
---

# Turbocharged Kinetic Generator

<Row>
  <BlockImage id="mio_icif:generator/block_turbo_kinetic_generator" scale="3" />
</Row>

## Function

The machine converts kinetic energy (KU) from the block at its front face into EU.
Every KU gives the same, whatever turns the shaft: wind, water, steam, an engine or an electric motor.
The screen is a plant mimic: the KU source on the front, the shaft turning at its speed, the generator and the EU out, with the input load and the EU per KU.

## Technical data

<SiSpecs id="mio_icif:generator/block_turbo_kinetic_generator" />

| Item | Value |
|---|---|
| Output voltage tier | HV (512 EU); EV (2,048 EU) above 1,650 KU/t (see Notes) |

With a generator output multiplier other than 1.0 (config GeneratorOutput), the EU values change.

## Procedure

1. Place the generator with its front face against the back face of a Wind Kinetic Generator.
2. Connect an EV cable to the generator (an HV cable is enough up to 1,650 KU/t, and for every source other than wind and water).

## Notes

- The packet size follows the KU input: above 1,650 KU/t from wind or water the generator sends EV packets, which melt HV cables and blow up HV machines. Other sources always stay at HV. Below that, it sends more HV packets in a tick.

## Recipe

<RecipesFor id="mio_icif:generator/block_turbo_kinetic_generator" fallbackText="-" />
