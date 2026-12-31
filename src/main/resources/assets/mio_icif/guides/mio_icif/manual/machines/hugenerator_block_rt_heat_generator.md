---
navigation:
  title: "Radioisotope Heat Generator"
  icon: mio_icif:hugenerator/block_rt_heat_generator
  parent: generators.md
  position: 25
item_ids:
  - mio_icif:hugenerator/block_rt_heat_generator
---

# Radioisotope Heat Generator

<Row>
  <BlockImage id="mio_icif:hugenerator/block_rt_heat_generator" scale="3" />
</Row>

## Function

The machine makes heat (HU) from Radioisotope Fuel Pellets.
Each added pellet doubles the heat output. The pellets never deplete.
The machine gives heat only through its front face.

## Technical data

<SiSpecs id="mio_icif:hugenerator/block_rt_heat_generator" />

| Item | Value |
|---|---|
| Heat output | 3, 6, 12, 24, 48 or 96 HU/t for 1 to 6 pellets |
| Pellet use | none, the pellets do not wear out |

This block uses no EU.

## Procedure

1. Place the machine with its front face against the heat consumer.
2. Put up to six Radioisotope Fuel Pellets into the pellet slots.

## Recipe

<RecipesFor id="mio_icif:hugenerator/block_rt_heat_generator" fallbackText="-" />
