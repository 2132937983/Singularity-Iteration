---
navigation:
  title: "Kinetic Generator"
  icon: siteration:generator/block_kinetic_generator
  parent: generators.md
  position: 18
item_ids:
  - siteration:generator/block_kinetic_generator
---

# Kinetic Generator

<Row>
  <BlockImage id="siteration:generator/block_kinetic_generator" scale="3" />
</Row>

## Function

The machine converts kinetic energy (KU) into EU.
The machine takes KU from the block at its front face.
The screen is a plant mimic: the KU source on the front, the shaft turning at its speed, the generator and the EU out, with the input load and the EU per KU.

## Power data

| Item | Value |
|---|---|
| Output voltage tier | MV (128 EU); HV (512 EU) above 128 EU/t |
| Production | 1 EU per 4 KU, up to 250 EU/t |
| KU input | up to 1,000 KU/t |
| Energy storage | 100,000 EU |

The game measured these values from the block entity of this version.

With a generator output multiplier other than 1.0 (config GeneratorOutput), the EU values change.

## Procedure

1. Place the generator with its front face against the back face of a Wind Kinetic Generator.
2. Connect an HV cable to the generator (an MV cable is enough while it makes at most 128 EU/t).

## Notes

- The packet size follows the KU input: above 512 KU/t (above 128 EU/t) the generator sends HV packets, which melt MV cables and blow up MV machines.

## Recipe

<RecipesFor id="siteration:generator/block_kinetic_generator" fallbackText="-" />
