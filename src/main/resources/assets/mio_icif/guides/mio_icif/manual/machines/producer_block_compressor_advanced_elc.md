---
navigation:
  title: "Advanced High-Pressure Compressor"
  icon: mio_icif:producer/block_compressor_advanced_elc
  parent: machines.md
  position: 2
item_ids:
  - mio_icif:producer/block_compressor_advanced_elc
---

# Advanced High-Pressure Compressor

<Row>
  <BlockImage id="mio_icif:producer/block_compressor_advanced_elc" scale="3" />
</Row>

## Function

The Advanced High-Pressure Compressor uses the Compressor recipes at MV.

**Principle:** The machine has a hydraulic accumulator. The oil pump charges the accumulator from the grid. At the full pressure of 32 MPa it stores about 20,000 EU. During a press stroke the accumulator releases its pressure, so the press power can be much higher than the grid input.

**Press stroke:** Each stroke does the same work as the Compressor, but takes only one quarter of the recipe time, at 4 times the recipe power. Examples: dense plates 60 tick × 80 EU/t, Industrial Diamond 90 tick × 120 EU/t. Recipes without values: 50 tick × 8 EU/t.

**Oil pressure:** A stroke starts at once. It does not wait for the accumulator. With a strong enough supply the machine is 4 times as fast as the Compressor. The oil pressure adds to this: a full accumulator makes the rams 50% faster at the same power. With an empty accumulator and a weak supply, the machine works as fast as the supply allows.

The GUI draws four rams in a ring. They press the charge from four sides at the same time. The accumulator oil bottle feeds them. The oil level is the current oil pressure. The red line is the oil pressure that holds the energy of one stroke.

## Technical data

<SiSpecs id="mio_icif:producer/block_compressor_advanced_elc" />

| Item | Value |
|---|---|
| Press power | 4 times the recipe (default 8 EU/t) |

The operation time and energy in the table are the values without overclocking. Each Overclocker Upgrade multiplies the operation time by 0.7 and the energy use by 1.5. The GUI and JEI show the actual values for the current input.

## Procedure

1. Connect an MV cable to the machine.
2. Put the item to compress into the input slot.
3. Install Overclocker Upgrades to process faster.
4. Take the result from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above MV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_compressor_advanced_elc" fallbackText="-" />
