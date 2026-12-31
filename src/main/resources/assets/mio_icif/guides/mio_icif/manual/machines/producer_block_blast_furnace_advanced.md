---
navigation:
  title: "Advanced Titanium Alloy Blast Furnace"
  icon: mio_icif:producer/block_blast_furnace_advanced
  parent: machines.md
  position: 7
item_ids:
  - mio_icif:producer/block_blast_furnace_advanced
---

# Advanced Titanium Alloy Blast Furnace

<Row>
  <BlockImage id="mio_icif:producer/block_blast_furnace_advanced" scale="3" />
</Row>

## Function

The Advanced Titanium Alloy Blast Furnace uses heat (HU) and Compressed Air to process the Blast Furnace recipes.
The furnace works faster than the Blast Furnace. The furnace takes heat only from its front face.

## Technical data

<SiSpecs id="mio_icif:producer/block_blast_furnace_advanced" />

This block uses no EU.

## Procedure

1. Place a heat generator against the front face of the furnace.
2. Put Compressed Air Cells into the air slot.
3. Put the input item into the input slot and wait until the furnace is hot.
4. Take the products and the Empty Cells from the output slots.

## Notes

- A redstone signal keeps the furnace hot and pauses the process.
- The furnace makes a Refined Iron Ingot from an iron ingot in 22.5 seconds, and from iron ore or iron dust in 9.4 seconds. It uses 1 mB of Compressed Air in each tick.
- A furnace that continues to operate becomes up to 25 % faster. Thus each ingot also uses less air.

## Heat source placement

Drag the view to turn it. The list gives the blocks and their rules. JEI shows the same plan in the category "Multiblock Structures".

<GameScene zoom="5" interactive={true}>
  <SiStructure id="mio_icif:blast_furnace" />
</GameScene>

<SiStructureInfo id="mio_icif:blast_furnace" />

## Recipe

<RecipesFor id="mio_icif:producer/block_blast_furnace_advanced" fallbackText="-" />
