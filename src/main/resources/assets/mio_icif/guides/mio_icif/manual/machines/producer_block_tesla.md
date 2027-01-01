---
navigation:
  title: "Tesla Coil"
  icon: mio_icif:producer/block_tesla
  parent: machines.md
  position: 66
item_ids:
  - mio_icif:producer/block_tesla
---

# Tesla Coil

<Row>
  <BlockImage id="mio_icif:producer/block_tesla" scale="3" />
</Row>

## Function

The Tesla Coil uses EU to damage every living entity within 9 blocks of the coil.
The coil attacks every 20 ticks while it receives a redstone signal and holds enough EU.
The thick copper ring carries a large current, and the fine winding turns it into a very high voltage at the top ring. There the charge jumps to the targets.
The first hit on a target does more damage. Each hit also damages armor.

## Technical data

<SiSpecs id="mio_icif:producer/block_tesla" />

## Procedure

1. Place the Tesla Coil in the area to protect.
2. Connect an MV cable to the machine.
3. Let the coil store enough EU.
4. Apply a redstone signal to activate the coil.

## Notes

> **WARNING:** The coil also attacks players and tamed animals in range.

> **WARNING:** The machine explodes on overvoltage above MV.

## Recipe

<RecipesFor id="mio_icif:producer/block_tesla" fallbackText="-" />
