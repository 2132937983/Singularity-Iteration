---
navigation:
  title: "Electric Heat Generator"
  icon: mio_icif:hugenerator/block_heat_generator_elc
  parent: generators.md
  position: 7
item_ids:
  - mio_icif:hugenerator/block_heat_generator_elc
---

# Electric Heat Generator

<Row>
  <BlockImage id="mio_icif:hugenerator/block_heat_generator_elc" scale="3" />
</Row>

## Function

The machine converts EU into heat (HU).
Each coil in the coil slots increases the heat output. 1 EU gives 1 HU. When the front face touches an Advanced Stirling Generator or a Stirling Kinetic Generator, 1 EU gives 0.6 HU. When the front face touches a Steam Generator, 1 EU gives 0.5 HU.
The machine gives heat only through its front face.

## Technical data

<SiSpecs id="mio_icif:hugenerator/block_heat_generator_elc" />

## Procedure

1. Place the machine with its front face against the heat consumer.
2. Put coils into the coil slots.
3. Connect a cable to the machine to supply EU.
4. Put a charged battery into the battery slot as a second power source.

## Notes

- Without coils, the machine makes no heat.

## Recipe

<RecipesFor id="mio_icif:hugenerator/block_heat_generator_elc" fallbackText="-" />
