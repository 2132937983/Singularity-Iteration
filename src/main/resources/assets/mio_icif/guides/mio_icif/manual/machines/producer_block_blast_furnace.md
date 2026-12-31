---
navigation:
  title: "Blast Furnace"
  icon: mio_icif:producer/block_blast_furnace
  parent: machines.md
  position: 13
item_ids:
  - mio_icif:producer/block_blast_furnace
  - mio_icif:normal/item_slag
  - mio_icif:resource/item_adviron_ingot
  - mio_icif:block_adviron
---

# Blast Furnace

<Row>
  <BlockImage id="mio_icif:producer/block_blast_furnace" scale="3" />
</Row>

## Function

The Blast Furnace uses heat (HU) and Compressed Air to make Refined Iron Ingots from iron ore, iron dust or iron ingots.
Slag is a by-product. The furnace takes heat only from a heat source on its front face.

## Technical data

<SiSpecs id="mio_icif:producer/block_blast_furnace" />

This block uses no EU.

## Procedure

1. Place a heat generator against the front face of the furnace.
2. Make Compressed Air Cells from Empty Cells in a Compressor.
3. Put the Compressed Air Cells into the air slot.
4. Put the iron into the input slot and wait until the furnace is hot.
5. Take the ingots, the Slag and the Empty Cells from the output slots.

## Notes

- The furnace accepts heat only while the input slot holds a valid item.
- A cold furnace makes a Refined Iron Ingot from an iron ingot in 60 seconds, and from iron ore or iron dust in 25 seconds. It uses 1 mB of Compressed Air in each tick.
- A furnace that continues to operate becomes up to 25 % faster. Thus each ingot also uses less air. A stop removes only this bonus, and it goes slowly.
- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.
- One <ItemLink id="mio_icif:normal/item_slag" /> in the <ItemLink id="mio_icif:producer/block_centrifuge_elc" /> (1,500 heat) gives 5 <ItemLink id="mio_icif:resource/item_coal_dust" /> and 1 <ItemLink id="mio_icif:resource/item_golden_dust_small" />.

## Heat source placement

Drag the view to turn it. The list gives the blocks and their rules. JEI shows the same plan in the category "Multiblock Structures".

<GameScene zoom="5" interactive={true}>
  <SiStructure id="mio_icif:blast_furnace" />
</GameScene>

<SiStructureInfo id="mio_icif:blast_furnace" />

## Recipe

<RecipesFor id="mio_icif:producer/block_blast_furnace" fallbackText="-" />
