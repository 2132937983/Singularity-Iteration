---
navigation:
  title: "Pattern Scanner"
  icon: siteration:producer/block_scanner_elc
  parent: machines.md
  position: 51
item_ids:
  - siteration:producer/block_scanner_elc
---

# Pattern Scanner

<Row>
  <BlockImage id="siteration:producer/block_scanner_elc" scale="3" />
</Row>

## Function

The Pattern Scanner uses EU to scan an item and record its pattern.
The GUI also shows what a copy costs, and why, as soon as an item is in the slot.
A completed scan consumes the scanned item. The machine saves the pattern to a Pattern Storage Crystal or to an adjacent Pattern Storage.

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
4. Save the result in the GUI when the scan is complete.

## The price in the GUI

- The window shows the UU-Matter, the EU and the time of one copy. The time is that of the Replicator: 0.1 mB and 512 EU each tick.
- The scan cost is separate. It is below the window.
- The list shows what the price is made of: the ingredients, the power of the machine and a fixed cost. Click an ingredient to see its own price. Use the arrow at the top left to go back, and the mouse wheel to scroll.
- When a recipe makes more than one item, the list shows the cost of all of them. The last line shows the cost of each one.
- When a minimum price applies, the window shows both the recipe cost and the minimum.
- When a saved price differs from the recipes of today, the window shows both. The Replicator uses the saved price.
- Without a price, the window shows the reason and the ingredients that have no price.
- A scan starts only if there is a blank crystal, or a Pattern Storage with room next to the machine. Without them you can look at the price. This uses no EU and keeps the item.
- An item that the price table forbids is not scanned, and uses no EU.

## Which items have a price

- The scanner works out a price from known prices and the recipes it can read. Without a recipe it uses a set material price, or the known price of the same material.
- Without any of these, an item cannot be copied. The GUI shows "No price source". The scanner cannot read smithing table recipes, so netherite equipment cannot be copied.
- The power of a machine recipe counts too: each 1,000,000 EU adds 6 mB. When a recipe has more than one product, each product costs all of the ingredients, divided by its own count.
- Fluids that a recipe uses also count. If a fluid has no price, that recipe cannot give a price.
- A set material price is a minimum. If the recipe costs more, the scanner uses the recipe cost.
- Industrial Coins, creative items and all filled fluid containers of any mod cannot be scanned. The GUI shows "Cannot be copied". This rule does not apply to empty containers. The other rules decide if they can be copied.
- Items of other mods without a price source cannot be copied by default. The config option `ScannerPricing.estimateOtherMods` lets the scanner estimate them, but the estimate is often too low.
- A data pack can set the price of an item in `uu_replication`. It can set minimum material prices in `data/siteration/uu/scanner/base_materials.json`, and the cost of power and the prices of fluids in `data/siteration/uu/scanner/machine_costs.json` (in mB, for the scanner only).
- Scanned prices in old worlds are worked out again. Prices without a source are deleted. Crystals stay, but the item must have a price before it can be copied again.

## Notes

- The machine does not scan an item that the storage already holds.
- A redstone signal stops the machine.

> **WARNING:** The machine explodes on overvoltage above HV.


## Recipe

<RecipesFor id="siteration:producer/block_scanner_elc" fallbackText="-" />
