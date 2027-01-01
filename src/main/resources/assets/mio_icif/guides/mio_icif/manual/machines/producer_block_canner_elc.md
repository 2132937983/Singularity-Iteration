---
navigation:
  title: "Canner"
  icon: mio_icif:producer/block_canner_elc
  parent: machines.md
  position: 15
item_ids:
  - mio_icif:producer/block_canner_elc
  - mio_icif:normal/item_tin_empty_can
  - mio_icif:normal/item_tin_filled_can
---

# Canner

<Row>
  <BlockImage id="mio_icif:producer/block_canner_elc" scale="3" />
</Row>

## Function

The Canner uses EU in four modes. Canning mode puts an item into a container, for example food into a Tin Can.
The other modes empty cells into the tank, fill cells from the tank, or mix a fluid with a solid.
Mix mode makes Coolant from Distilled Water and lapis dust.

The left side of the GUI is the input tank and the right side is the output tank, 8,000 mB each. Between them a turntable carries the cans. The can in the middle slot is the one that the machine fills. Moving dots show on the pipes that the current mode uses. The "Switch mode" and "Swap" buttons are in the GUI. "Swap" exchanges the two tanks. The "Clear Input Tank" and "Clear Output Tank" buttons each discard the fluid in the corresponding tank. Each recipe runs at its own operation time and power.

A food needs one <ItemLink id="mio_icif:normal/item_tin_empty_can" /> for each hunger point that it restores. A <ItemLink id="mio_icif:normal/item_tin_filled_can" /> restores 2 hunger points and gives the empty can back.

## Technical data

<SiSpecs id="mio_icif:producer/block_canner_elc" />

The operation time and energy in the table are the values without overclocking. Each Overclocker Upgrade multiplies the operation time by 0.7 and the energy use by 1.5. The GUI and JEI show the actual values for the current input.

## Procedure

1. Connect an LV cable to the machine.
2. Select the mode in the GUI.
3. Put the container and the material into the input slots, or pump the fluid in.
4. Take the result from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above LV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_canner_elc" fallbackText="-" />
