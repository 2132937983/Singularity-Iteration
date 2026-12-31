---
navigation:
  title: "Macerator"
  icon: mio_icif:producer/block_powder_elc
  parent: machines.md
  position: 40
item_ids:
  - mio_icif:producer/block_powder_elc
---

# Macerator

<Row>
  <BlockImage id="mio_icif:producer/block_powder_elc" scale="3" />
</Row>

## Function

The Macerator uses EU to grind ores and other items into crushed ores and dusts.
The machine has one input slot, one output slot, one battery slot and four upgrade slots.

**Principle:** The work needed for grinding depends on the Bond work index of the material. Harder and tougher materials need more work. The Macerator has a fixed power, so hard materials take longer and soft materials are faster. Energy per operation = 31.5 EU × work index (Iron Ore 12.7 → 400 EU).

| Input | Work index | Energy per operation | Operation time |
|---|---|---|---|
| Clay block | 7.1 | 224 EU | 112 tick |
| Coal | 11.4 | 359 EU | 180 tick |
| Iron Ore | 12.7 | 400 EU | 200 tick |
| Cobblestone | 14.4 | 454 EU | 227 tick |
| Gravel | 25.2 | 794 EU | 397 tick |

Items not in the material table count as 12.7. When a recipe sets an operation time, the machine uses the recipe's time. The GUI draws a hammer rotor and shows the energy of the current operation and the work index.

## Technical data

<SiSpecs id="mio_icif:producer/block_powder_elc" />

The operation time and energy in the table are the values without overclocking. Each Overclocker Upgrade multiplies the operation time by 0.7 and the energy use by 1.5. The GUI and JEI show the actual values for the current input.

## Procedure

1. Connect an LV cable to the machine.
2. Put the ore or the item to grind into the input slot.
3. Install Overclocker Upgrades to process faster.
4. Take the result from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above LV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_powder_elc" fallbackText="-" />
