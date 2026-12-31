---
navigation:
  title: "Electric Furnace"
  icon: mio_icif:producer/block_furnace_elc
  parent: machines.md
  position: 20
item_ids:
  - mio_icif:producer/block_furnace_elc
---

# Electric Furnace

<Row>
  <BlockImage id="mio_icif:producer/block_furnace_elc" scale="3" />
</Row>

## Function

The Electric Furnace uses EU to smelt items with the furnace recipes.
The machine has one input slot, one output slot, one battery slot and four upgrade slots.

**Principle:** Resistance heating. The heating wire heats the item itself, so a cold furnace smelts from the first tick: 70 tick for each item at 3 EU/t (210 EU). No external heat source is needed.

**Lining:** The same power also heats the lining of the chamber, 10 °C for each working tick, up to 1,100 °C. A hot lining gives back heat: at 1,100 °C the furnace does 35% more work at 3 EU/t, about 52 tick for each item. When the furnace stands still, the lining cools toward 20 °C with a time constant of 60 seconds.

The GUI draws the chamber. The color of the heating wire changes with the temperature of the lining. The GUI shows this temperature and the bonus that it gives.

## Technical data

<SiSpecs id="mio_icif:producer/block_furnace_elc" />

The operation time and energy in the table are the values without overclocking. Each Overclocker Upgrade multiplies the operation time by 0.7 and the energy use by 1.5. The GUI and JEI show the actual values for the current input.

## Procedure

1. Connect an LV cable to the machine.
2. Put the items to smelt into the input slot.
3. Install Overclocker Upgrades to process faster.
4. Take the result from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above LV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_furnace_elc" fallbackText="-" />
