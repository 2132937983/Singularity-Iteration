---
navigation:
  title: "Compressor"
  icon: mio_icif:producer/block_compressor_elc
  parent: machines.md
  position: 17
item_ids:
  - mio_icif:producer/block_compressor_elc
  - mio_icif:normal/item_industrial_diamond
---

# Compressor

<Row>
  <BlockImage id="mio_icif:producer/block_compressor_elc" scale="3" />
</Row>

## Function

The Compressor uses EU to compress items. Dusts become plates, ingots become blocks, and Empty Cells become Compressed Air Cells.

**Principle:** The compaction work of a hydraulic press is W = ∫P dV. Each stroke sweeps the same volume V. The mean oil pressure is thus W ÷ V, and a harder material needs a higher pressure. The power of a hydraulic press equals pressure times flow, so each recipe has its own operation time and power. The GUI calculates the pressure in MPa from the energy of the operation.

| Recipe type | Time × power | Energy per operation |
|---|---|---|
| Soft materials (Snow Block etc.) | 65 tick × 5 EU/t | 325 EU |
| Dense plates | 240 tick × 20 EU/t | 4,800 EU |
| Industrial Diamond | 360 tick × 30 EU/t | 10,800 EU |
| Recipes without values | 200 tick × 2 EU/t | 400 EU |

The GUI draws a side view of the hydraulic press. The ram presses down and returns with the progress.

## Technical data

<SiSpecs id="mio_icif:producer/block_compressor_elc" />

The operation time and energy in the table are the values without overclocking. Each Overclocker Upgrade multiplies the operation time by 0.7 and the energy use by 1.5. The GUI and JEI show the actual values for the current input.

## Procedure

1. Connect an LV cable to the machine.
2. Put the item to compress into the input slot.
3. Install Overclocker Upgrades to process faster.
4. Take the result from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above LV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_compressor_elc" fallbackText="-" />
