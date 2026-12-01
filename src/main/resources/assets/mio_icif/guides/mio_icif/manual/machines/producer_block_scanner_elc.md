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

The Pattern Scanner uses EU to scan an item and record its pattern with the UU-Matter cost and the EU cost.
A completed scan consumes the scanned item. The machine saves the pattern to a Pattern Storage Crystal or to an adjacent Pattern Storage.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | HV (512 EU) |
| Maximum input | 512 EU/t |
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

## Which items have a price

- The scanner works out a price from known prices and the recipes it can read. Without a recipe it uses a set material price, or the known price of the same material.
- Without any of these, an item cannot be copied. The GUI shows "No price source". For example, the Fuel Rod (Proton) cannot be copied now, because the scanner cannot read their recipe.
- Industrial Coins, creative items and all filled fluid containers of any mod cannot be scanned. The GUI shows "Excluded". This rule does not apply to empty containers. The other rules decide if they can be copied.
- Items of other mods without a price source cannot be copied by default. The config option `ScannerPricing.estimateOtherMods` lets the scanner estimate them, but the estimate is often too low.
- A data pack can set the price of an item in `uu_replication`. It can also set material prices in `data/mio_icif/uu/scanner/base_materials.json` (in mB, for the scanner only).
- Scanned prices in old worlds are worked out again. Prices without a source are deleted. Crystals stay, but the item must have a price before it can be copied again.

## Notes

- The machine does not scan an item that the storage already holds.
- A redstone signal stops the machine.

> **WARNING:** The machine explodes on overvoltage above HV.


## Recipe

<RecipesFor id="mio_icif:producer/block_scanner_elc" fallbackText="-" />
