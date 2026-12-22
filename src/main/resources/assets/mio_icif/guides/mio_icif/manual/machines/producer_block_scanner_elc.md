---
navigation:
  title: "Pattern Scanner"
  icon: mio_icif:producer/block_scanner_elc
  parent: machines.md
  position: 51
item_ids:
  - mio_icif:producer/block_scanner_elc
---

# Pattern Scanner

<Row>
  <BlockImage id="mio_icif:producer/block_scanner_elc" scale="3" />
</Row>

## Function

The Pattern Scanner uses EU to scan an item and record its pattern.
The GUI also shows what a copy costs, and why, as soon as an item is in the slot.
A completed scan consumes the scanned item. The machine then saves the pattern to a blank Pattern Storage Crystal in the memory slot. Without a blank crystal, it saves the pattern to an adjacent Pattern Storage.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | HV (512 EU) |
| Priority input per tick | 512 EU/t |
| Energy storage | 512,000 EU |
| Use while working | 256 EU/t |
| Operation time | 3,300 tick (165 s) |
| Energy per operation | 844,800 EU |

The game measured these values from the block entity of this version.

## Procedure

1. Connect an HV cable to the machine.
2. Put the item to scan into the scanner slot.
3. Put a blank Pattern Storage Crystal into the memory slot, or place a Pattern Storage next to the machine.
4. Wait until the scan is complete. The machine saves the pattern automatically.

## The price in the GUI

- The window shows the UU-Matter, the EU and the time of one copy. The time is that of the Replicator: 0.1 mB and 512 EU each tick.
- The scan cost is separate. It is below the window.
- The list shows what the price is made of: the ingredients, the power of the machine and a fixed cost. Click an ingredient to see its own price. Use the arrow at the top left to go back, and the mouse wheel to scroll.
- When a recipe makes more than one item, the list shows the cost of all of them. The last line shows the cost of each one.
- Without a price, the window shows the reason and the ingredients that have no price.
- A scan starts only if there is a blank crystal, or a Pattern Storage with room next to the machine. Without them you can look at the price. This uses no EU and keeps the item.
- If the crystal or the room is gone during a scan, the scan stops and uses no EU. It continues when there is a blank crystal or a Pattern Storage with room.
- If the machine cannot save the pattern, the GUI shows the reason.
- The machine does not scan an item that cannot be copied, and uses no EU.

## Which items have a price

- A raw material (an ore, an ingot, a log, a plant or a drop) has a set price. All other items cost what their cheapest recipe costs.
- Without a recipe, an item costs the lowest price of the same material.
- Without any of these, an item cannot be copied, and the GUI shows the reason. The scanner cannot read smithing table recipes, so netherite equipment cannot be copied.
- The power of a machine recipe counts too: each 1,000,000 EU adds 6 mB. When a recipe has more than one product, each product costs all of the ingredients, divided by its own count.
- Fluids that a recipe uses also count. If a fluid has no price, that recipe cannot give a price.
- A set price does not change, also when a recipe costs more or less.
- A battery or an electric tool is copied without energy.
- Industrial Coins, creative items, dragon eggs and all filled fluid containers of any mod cannot be copied. Empty containers can be copied.
- Items of other mods without a price source cannot be copied by default. The config option `ScannerPricing.estimateOtherMods` lets the scanner estimate them, but the estimate is often too low.
- A data pack can set the price of an item in `uu_replication`, or forbid copies of it. It can set the prices of raw materials in `data/mio_icif/uu/scanner/base_materials.json`, and the cost of power and the prices of fluids in `data/mio_icif/uu/scanner/machine_costs.json` (in mB).
- The game calculates all prices when a world starts and after `/reload`. Patterns in crystals and in a Pattern Storage use the new price.

## Notes

- The machine does not scan an item that the storage already holds.
- A redstone signal stops the machine.

> **WARNING:** The machine explodes on overvoltage above HV.


## Recipe

<RecipesFor id="mio_icif:producer/block_scanner_elc" fallbackText="-" />
