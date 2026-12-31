---
navigation:
  title: "Electric Kinetic Generator"
  icon: mio_icif:kugenerator/block_kinetic_generator_elc
  parent: generators.md
  position: 8
item_ids:
  - mio_icif:kugenerator/block_kinetic_generator_elc
---

# Electric Kinetic Generator

<Row>
  <BlockImage id="mio_icif:kugenerator/block_kinetic_generator_elc" scale="3" />
</Row>

## Function

The machine converts EU into kinetic energy (KU).
Each Electric Motor in the motor slots increases the KU output.
The machine sends KU only through its front face.

## Technical data

<SiSpecs id="mio_icif:kugenerator/block_kinetic_generator_elc" />

## Procedure

1. Place the machine with its front face against the KU consumer.
2. Put Electric Motors into the motor slots.
3. Connect a cable to the machine to supply EU.
4. Put a charged battery into the battery slot as a second power source.

## Notes

- Without Electric Motors, the machine makes no KU.
- Every Kinetic Generator makes only 0.24 EU from 1 KU of this machine, less than the machine uses for it.

## Recipe

<RecipesFor id="mio_icif:kugenerator/block_kinetic_generator_elc" fallbackText="-" />
