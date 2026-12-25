---
navigation:
  title: "Solar Distiller"
  icon: mio_icif:producer/block_solar_distiller
  parent: machines.md
  position: 60
item_ids:
  - mio_icif:producer/block_solar_distiller
---

# Solar Distiller

<Row>
  <BlockImage id="mio_icif:producer/block_solar_distiller" scale="3" />
</Row>

## Function

The Solar Distiller turns water into Distilled Water with sunlight. The machine uses no EU.
The machine works only in the Overworld, in daytime, in clear weather and with open sky above.

## Technical data

<SiSpecs id="mio_icif:producer/block_solar_distiller" />

This block uses no EU.

## Procedure

1. Place the Solar Distiller under open sky in the Overworld.
2. Put Water Buckets or Water Cells into the water input slot, or connect a water pipe.
3. Put Empty Cells or buckets into the distilled water slot to collect the product.

## Parallel connection

Solar Distillers next to each other (north, south, east or west) join into one group of up to 1024. Stacked ones do not join.

- The group shares its water and Distilled Water. A pipe, a Water Bucket or a Water Cell on any of them fills the whole group; a pipe, an empty bucket or an Empty Cell on any of them takes from the whole group. The group's capacity is the sum of its machines.
- Every second the water and the Distilled Water are levelled out over the group, so each machine has water to work with.
- Fluid Ejector and Fluid Pulling Upgrades on any of them work on the group's tanks.
- No speed change: each machine works by its own sky, and the group makes what its working machines make.
- Linked blocks draw no frame between them, so a group reads as one piece; where they do not link, the frame stays.
- Breaking one takes only what is in its own tanks.

## Recipe

<RecipesFor id="mio_icif:producer/block_solar_distiller" fallbackText="-" />
